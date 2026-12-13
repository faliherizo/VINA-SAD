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

## Avenant (2026-12-13) — conflit sur plusieurs clés : `insert … where not exists`, une recherche par clé

### Constat

CI du 2026-12-13 (run 49092744180, tranche SQL Server) : `UpsertSurSqlServerTest.surChaqueCleSousConcurrence` échoue
par `CannotAcquireLockException` (1205). La mesure de la décision ci-dessus (0 interblocage « sur chaque clé ») avait
été prise sur une table déjà garnie; or **le plan du `merge … on (clé 1) or (clé 2)` dépend du volume de la table**, et
celle de la chaîne est presque vide.

- **Table vide ou de quelques centaines de lignes** (cas de la chaîne) : `Clustered Index Merge` ← `Eager Spool` ←
  `Filter` ← **`Index Scan`** de `uq_essai_upsert_cle` (l'index le plus étroit qui porte `id`, clé de l'index groupé, et
  `cle, rang`). Un `or` entre deux index n'est pas une recherche ponctuelle : l'optimiseur lit tout l'index et filtre.
  Sous `holdlock`, chaque clé lue garde un `RangeS-U`, acquis dans l'ordre de l'index pendant que d'autres écritures y
  insèrent leur clé neuve.
- **Table de quelques milliers de lignes** : union de deux recherches (`Merge Join` de concaténation sur un
  `Clustered Index Seek` et un `Index Seek`), sans interblocage mesuré — d'où la mesure trompeuse.

Graphe relevé (`system_health`, `xml_deadlock_report`) : **trois** sessions `MERGE` en `read committed` (le `holdlock`
porte la sérialisation), toutes sur `uq_essai_upsert_cle`; la session A tient un `RangeS-U` sur la clé X et attend celui
de la clé Y, que tient la session B, qui attend X, où la session C est en file devant elle. Cycle `RangeS-U` croisé sur
deux clés de l'index parcouru, victime l'une des trois.

### Mesure

Harnais JDBC à 8 fils, une connexion par fil, départ par barrière, clé neuve par tour; table recréée et cache des
plans vidé avant chaque mesure; « remise 20 » : table vidée tous les 20 tours, comme la chaîne (`TOURS = 20`) ;
base `French_100_CS_AS_SC_UTF8`, confinement partiel, SQL Server 2022 (`2022-latest`). Textes rédigés par le dialecte
compilé.

| Variante | Mode | Remise | Avant (interblocages / tours non conformes) | Après |
|---|---|---|---:|---:|
| sur chaque clé | validation automatique | aucune | 26 / 9 | 0 / 0 |
| sur chaque clé | validation automatique | 20 | 27 / 7 | 0 / 0 |
| sur chaque clé | transaction englobante | aucune | 25 / 7 | 0 / 0 |
| sur chaque clé | transaction englobante | 20 | 43 / 12 | 0 / 0 |

1000 tours par ligne (8 000 écritures). Les variantes à une clé, inchangées, remesurées dans les quatre mêmes
conditions : **0 interblocage, 0 tour non conforme** pour ignorer, remplacer et incrémenter (12 000 tours).

### Options

1. **`insert … select … where not exists (…) and not exists (…)` (retenue).** Un `not exists` par clé, chacun sous
   `updlock, holdlock`, sur la même source typée (`isnull(gabarit.colonne, valeur)`) que le `merge`. Plan vérifié sur
   table vide comme garnie : deux `Left Anti Semi Join` sur un `Clustered Index Seek` et un `Index Seek` à égalité —
   chaque clé n'est verrouillée qu'en un point. Deux écritures de clés `id` différentes tombant dans le même intervalle
   de l'index groupé se suivent (`RangeS-U` incompatibles entre eux) avant de toucher la seconde clé : aucune ne peut
   tenir ce que l'autre insère. Le compte de lignes reste 1 ou 0, `output inserted.…` se place avant le `select`.
2. **`merge … with (updlock, holdlock, forceseek)`.** Mesurée : plan d'union de deux recherches (`Concatenation` +
   `Stream Aggregate` + `Eager Spool`) dès la table vide, **0 interblocage sur 1000 tours** (remise 20, validation
   automatique comme transaction englobante) — à égalité avec l'option 1. Écartée tout de même : un indice de table
   impose un plan que l'optimiseur doit savoir construire, faute de quoi l'instruction échoue (erreur 8622, déjà
   rencontrée sous classement SQL, option 2 ci-dessus); la garantie tiendrait à l'indice et non à la forme de la
   requête. Le `not exists` est une recherche ponctuelle par construction (égalité sur une clé unique entière), sans
   indice, et son plan est plus court (ni concaténation, ni agrégat, ni spool).
3. **`merge` enchaînés, un par clé.** Écartée : « insérer si aucune clé ne trouve de ligne » n'est pas la composition
   de deux « insérer si cette clé ne trouve rien » — le premier insérerait une ligne que la seconde clé refuse (clé
   heurtée, 2627), et deux instructions ouvrent une fenêtre entre elles.
4. **`sp_getapplock` sur la valeur des clés.** Écartée : lot de plusieurs instructions (comptes de lignes, `set
   nocount`, jeu de résultats de `output` à gérer pour le pilote), une ressource par clé à prendre dans un ordre fixé,
   et le parcours sous verrous de plage demeure — le verrou d'application masque le plan au lieu de le corriger.
5. **Reprise bornée de l'instruction victime (1205).** Écartée pour la raison déjà donnée (option 4 ci-dessus) : la
   victime perd toute sa transaction englobante, la reprise de l'instruction seule serait fausse.

### Décision

Option 1, dans `DialecteSqlServer.upsert`, pour toute description à **plusieurs clés** (seul `surChaqueCle` en
produit, et seulement pour ignorer). Une seule clé garde le `merge` de la décision ci-dessus : sa recherche est déjà
ponctuelle. PostgreSQL inchangé (`on conflict do nothing`). Aucune migration.

Appelants à plusieurs clés : `DepotCyclesDeVieJdbc.PUBLIER` (`cycle_de_vie_version`), `DepotEchangesJdbc.CREER`
(`fil_d_echange`), `RegistreDesIncidentsJdbc.CONSIGNER` (`signal_d_alerte`, table en ajout seul : un `insert` y passe
par le déclencheur comme le `merge`). Chacune de ces tables n'a qu'une description : l'ordre des clés, donc des verrous,
y est fixe.

### Rejouer la mesure

Hors de la chaîne, sur demande (`InterblocagesDeLUpsertSurSqlServerTest`, mêmes conditions que ci-dessus, chaque
variante en validation automatique et sous transaction englobante; échoue au premier interblocage compté) :

```
mvn -o -pl telesoin-bootstrap -am -P essais-integration verify -Dtest=InterblocagesDeLUpsertSurSqlServerTest \
    -Dsurefire.failIfNoSpecifiedTests=false -Dtelesoin.mesure-interblocages=true -Dtelesoin.mesure-interblocages.tours=1000
```

### Conséquences

- Positives : le plan ne dépend plus du volume de la table; une écriture sur plusieurs clés ne verrouille qu'un point
  par clé.
- Négatives : deux textes SQL Server selon le nombre de clés; `UpsertTest` fixe les deux.
- Leçon de mesure : un plan sous verrous de plage se mesure sur une table **neuve et vidée** comme celle de la chaîne,
  pas seulement sur une table garnie par les tours précédents.
