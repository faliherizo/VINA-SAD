# ADR-0246 — Upsert SQL Server : clés converties au type de leur colonne, contre l'interblocage 1205

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : correctif de la chaîne (CI SQL Server, `ignorerSousConcurrence` en échec intermittent)
- **S'appuie sur** : ADR-0224 (`merge … with (holdlock)` des sessions), ADR-0226 (upserts rédigés par le dialecte),
  ADR-0228 (tranche d'essais SQL Server)
- **Migrations** : aucune
- **Attente externe** : aucune

## Contexte et problème

Le contrat `ContratDeLUpsert`, exécuté sur SQL Server 2022 réel (`UpsertSurSqlServerTest`), échouait par intermittence
en CI : `CannotAcquireLockException`, « Transaction … was deadlocked on lock resources … chosen as the deadlock
victim » (erreur 1205), sur `merge essai_upsert.ligne with (updlock, holdlock) as cible using (select ? as id, ? as
cle, …) as source on (cible.cle = source.cle and cible.rang = source.rang) when not matched then insert …`. Huit fils
écrivent la même clé neuve au même instant. Un premier correctif (`holdlock` → `updlock, holdlock`) avait calmé
`surChaqueCleSousConcurrence` sans éteindre les autres variantes.

**Cause, mesurée et non supposée.** Le pilote Microsoft envoie toute chaîne Java en `nvarchar(4000)`
(`sendStringParametersAsUnicode=true`, valeur par défaut). La colonne `cle` est `varchar(40)`. Par préséance des types,
SQL Server convertit la **colonne** (`CONVERT_IMPLICIT(nvarchar, cible.cle)`), et non le paramètre : la recherche
ponctuelle dans l'index unique devient un parcours (base au classement SQL : `Clustered Index Scan`) ou une recherche de
plage dynamique (`GetRangeThroughConvert`, classement Windows `French_100_CS_AS_SC_UTF8` de la base `telesoin`).
Sous `holdlock` (sérialisable), chaque clé lue garde un verrou de plage `RangeS-U`; les écritures concurrentes
acquièrent ces verrous dans l'ordre de l'index pendant que l'une d'elles y insère la clé neuve. Le graphe
d'interblocage relevé (`system_health`, `xml_deadlock_report`) montre exactement ce croisement : deux sessions, deux
clés voisines de `uq_essai_upsert_cle`, chacune tenant un `RangeS-U` et attendant celui de l'autre.

Preuve par l'expérience : le même `merge`, paramètres envoyés en `varchar` (`sendStringParametersAsUnicode=false`),
ne s'interbloque plus (0 sur 300 tours, ignorer et incrémenter).

Mesures d'un harnais JDBC à 8 fils (même table, même texte que le contrat), avant correctif :

| Base | Variante | Tours | Interblocages | Tours non conformes |
|---|---|---:|---:|---:|
| classement SQL (défaut du serveur) | ignorer, validation automatique | 300 | 14 | 3 |
| classement SQL | ignorer, transaction englobante | 300 | 5 | 1 |
| classement SQL | incrémenter, validation automatique | 300 | 21 | 5 |
| classement SQL | incrémenter, transaction englobante | 300 | 5 | 1 |
| `French_100_CS_AS_SC_UTF8`, base partielle (comme `telesoin`) | ignorer | 1000 | 757 | 253 |
| `French_100_CS_AS_SC_UTF8` | sur chaque clé | 1000 | 1811 | 539 |
| `French_100_CS_AS_SC_UTF8` | remplacer | 1000 | 1972 | 570 |
| `French_100_CS_AS_SC_UTF8` | incrémenter | 1000 | 618 | 223 |

La suite Maven passait parfois 300 tours sans échec : l'emprunt au pool Hikari désynchronise les fils, ce qui rend la
course plus rare, pas impossible.

## Options considérées

1. **`sendStringParametersAsUnicode=false` dans l'adresse JDBC.** Écartée : c'est une configuration, pas le dialecte;
   1 090 colonnes du schéma SQL Server sont en `nvarchar`, et un paramètre envoyé en `varchar` y perdrait les
   caractères hors de la page de code; le correctif ne vivrait plus avec l'instruction qu'il protège.
2. **Indice d'index ou `forceseek` sur la contrainte de conflit.** Écartée : l'index était déjà le bon; c'est la
   conversion de la colonne qui interdit la recherche ponctuelle. `forceseek` donne au mieux une recherche de plage
   (`GetRangeThroughConvert`), qui verrouille encore deux clés, ou l'erreur 8622 sous classement SQL.
3. **`sp_getapplock` par table, propriétaire « transaction ».** Écartée : sérialise toutes les écritures d'une table,
   quelle que soit la clé; le parcours sous verrous de plage demeure (toute la table verrouillée jusqu'à la fin d'une
   transaction englobante), et le lot multi-instructions oblige à gérer `set nocount`, les comptes de lignes et le
   jeu de résultats de `output` pour le pilote.
4. **Reprise sur 1205.** Écartée : SQL Server annule toute la transaction de la victime; une reprise de l'instruction
   seule sous transaction englobante serait fausse. En validation automatique elle masquerait le défaut sans le
   corriger.
5. **Types des clés déclarés dans `Upsert`.** Écartée : chaque description (22 classes) devrait connaître les types
   SQL Server de ses clés; un oubli rouvrirait le défaut sans bruit.
6. **Le dialecte fait dire le type par la table (retenue).** La source du `merge` ajoute, pour chaque colonne de clé,
   `isnull(gabarit.colonne, recue.colonne)`, d'une jointure `left join <table> as gabarit on 1 = 0`. `isnull` prend le
   type de son premier argument : la **valeur** est convertie au type exact de la colonne, et la comparaison redevient
   une recherche ponctuelle (`Clustered Index Seek`, plan vérifié); la jointure contradictoire est retirée par
   l'optimiseur sans lire la table.

## Décision

Option 6, dans `DialecteSqlServer.upsert` seul :

```sql
merge t with (updlock, holdlock) as cible
using (select recue.a, recue.k, isnull(gabarit.k, recue.k) as [typee.k]
       from (select ? as a, ? as k) as recue left join t as gabarit on 1 = 0) as source
on (cible.k = source.[typee.k] and source.[typee.k] = source.k)
when … when not matched then insert (a, k) values (source.a, source.k) [output inserted.n];
```

- **Chaque paramètre reste écrit une seule fois** : les appelants (`jdbc.update`, `jdbc.sql(…).param`,
  `queryForObject(…, Integer.class, cle)`) lient comme avant.
- **L'insertion et le remplacement lisent la valeur reçue**, non la valeur typée.
- **Troncature** : `isnull` tronquerait sans bruit une valeur trop longue. La garde `source.[typee.k] = source.k` fait
  passer une telle valeur à l'insertion, qui refuse la troncature comme avant, au lieu de la confondre avec la ligne de
  même préfixe. Le contrat le vérifie (`cleTropLongue`, sur PostgreSQL comme sur SQL Server).
- Les noms `[typee.k]` contiennent un point : aucune colonne validée par `Upsert` ne peut les porter.
- `updlock, holdlock` restent : ils sérialisent les écritures d'une même clé sur l'unique verrou de plage que pose
  désormais la recherche ponctuelle.
- PostgreSQL inchangé (`insert … on conflict`). Le projet n'a pas de dialecte Oracle; le jour où il en aura un, son
  `merge` devra suivre la même règle : la valeur se convertit, jamais la colonne.

## Vérification

- Harnais à 8 fils, texte corrigé : **0 interblocage, 0 tour non conforme** sur chacune des quatre variantes (ignorer,
  sur chaque clé, remplacer, incrémenter), en validation automatique comme sous transaction englobante (300 tours,
  classement SQL), et sur 1000 tours sous `French_100_CS_AS_SC_UTF8`, validation automatique comme transaction
  englobante (8 000 tours au total sur ce classement, 0 interblocage).
- `UpsertSurSqlServerTest` à 300 tours : trois passes vertes consécutives, puis `TOURS` ramené à 20.
- `UpsertTest` : textes attendus mis à jour, et un essai qui vérifie qu'aucun paramètre n'est dupliqué.

## Conséquences

- Positives : les upserts SQL Server cherchent leur clé par l'index, quel que soit le type de chaîne envoyé par le
  pilote — moins de verrous tenus sous transaction englobante, et un plan stable.
- Négatives : le texte du `merge` est plus long, moins lisible au journal; l'optimiseur doit retirer la jointure
  contradictoire (vérifié sur SQL Server 2022).
- Hors de cette décision : `EcritureDesAttributsDeSession` garde le `merge` écrit de la bibliothèque des sessions
  (ADR-0224); les autres requêtes qui comparent une colonne `varchar` à un paramètre chaîne subissent la même
  conversion (parcours au lieu de recherche) sans risque d'interblocage, faute de verrous de plage.
