# ADR-0226 — Upserts rédigés par le dialecte : une description, deux langues

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-e (base de données multi-SGBD, lot e)
- **S'appuie sur** : ADR-0213 (multi-SGBD, `DialecteSql`, `SqlParSgbd`), ADR-0224 (`merge … with (holdlock)` des
  sessions, collisions constatées sans le verrou), ADR-0225 (lectures portables, garde d'architecture)
- **Plateforme** : `~/project/vhp-socle`, `vhp-persistance` (`DialecteSql`), lu; il n'a pas d'upsert, rien à aligner
- **Migrations** : aucune
- **Attente externe** : aucune

## Contexte et problème

L'inventaire 19 relevait **32 `on conflict`** dans 22 classes : 30 à porter dans 20 classes (les deux autres,
`CompteurParFenetreJdbc` et `RegistreDePresenceEnBase`, l'avaient été aux lots a et c en deux textes `SqlParSgbd`).
SQL Server n'a pas d'`on conflict` : l'équivalent est un `merge`, qui n'est sûr sous concurrence qu'avec
`with (holdlock)` (ADR-0224). Les formes à couvrir :

| Forme PostgreSQL | Occurrences | Exemple |
|---|---:|---|
| `on conflict (clé) do nothing` | 7 | `DepotEvaluationsRsipaJdbc`, `BoiteDEnvoiJdbc` |
| `on conflict do nothing` (sans cible : n'importe quelle clé unique) | 16 | `DepotEchangesJdbc` ×5, `DepotFinsDeContratJdbc` ×3 |
| `on conflict on constraint … do nothing` | 1 | `DepotMessagesDInterfaceJdbc` |
| `on conflict (clé) do update set c = excluded.c` | 4 | `DepotJetonsDAppareilJdbc`, `AnomaliesReleveesJdbc` |
| `on conflict (clé) do update set n = t.n + 1 returning n` | 1 (+1 au lot a) | `BilletterieJdbc` |
| `on conflict do nothing` en requête native Spring Data | 1 | `Repositories.TeteDeChaineRepository.amorcer` |

Les appelants comptent sur le résultat : `update(…) == 1` (« inséré, donc premier »), la somme des lignes ajoutées,
les comptes d'un lot (`batchUpdate`), la valeur renvoyée par l'incrément.

## Options considérées

### Q1. Où vit la différence

1. **Deux textes par instruction** (`SqlParSgbd.selon`), comme aux lots a et c : 30 `merge` écrits à la main, chacun
   à relire contre son `insert`.
2. **Une description de l'upsert** (`Upsert` : table, colonnes et paramètres liés, clé du conflit, geste sur conflit,
   colonne renvoyée) que chaque dialecte rédige (`DialecteSql.upsert`), comme il rédige déjà les bornes (ADR-0225).

### Q2. `on conflict do nothing` sans cible

1. **Nommer la clé primaire** sur les deux SGBD : PostgreSQL changerait de sens (un conflit sur une autre clé unique
   lèverait une erreur au lieu d'être ignoré).
2. **Énumérer chaque clé unique de la table** : PostgreSQL garde `on conflict do nothing` sans cible, à l'octet près
   du geste; SQL Server compare chaque clé, en `or`.

### Q3. La requête native de `Repositories`

1. **La garder** et laisser `Repositories` dans la liste des exceptions : une annotation ne porte qu'un texte.
2. **La sortir dans un adaptateur JDBC** (`AmorceDeLaTeteDeChaineJdbc`) qui rédige l'upsert par le dialecte, appelé
   par `DepotJournalJpa` dans sa transaction.

## Décision

**Q1 : option 2.** `Upsert` (paquet `infrastructure.sgbd`) se décrit par étapes, et la signature rend l'invalide
impossible :

```java
Upsert.dans("jeton_d_appareil").colonne("etablissement", ":etab").colonne("jeton", ":jeton")
        .colonne("utilisateur", ":utilisateur").surLaCle("etablissement", "jeton").remplacer("utilisateur");
```

- les noms (table, colonnes, contrainte) sont des identifiants SQL, les valeurs des paramètres liés (`?`, `:nom`) ou un
  entier écrit dans le code : aucune valeur reçue ne peut entrer dans le texte par ce chemin;
- chaque colonne d'une clé doit être insérée, sans quoi SQL Server n'aurait rien à comparer;
- un conflit « sur n'importe quelle clé » (`surChaqueCle`) ne peut que s'ignorer, comme PostgreSQL l'impose;
- `remplacer` n'accepte que des colonnes insérées hors de la clé; `incrementer` et `renvoyer` couvrent le compteur.

`DialectePostgres` rédige `insert into t as cible (…) values (…) on conflict … do nothing | do update set c =
excluded.c | n = cible.n + 1 [returning n]`; `DialecteSqlServer` rédige `merge t with (holdlock) as cible using
(select … as c, …) as source on (cible.k = source.k …) [or (…)] [when matched then update set …] when not matched then
insert (…) values (source.…) [output inserted.n];`. Le compte de lignes est le même sur les deux : 1 pour une ligne
insérée ou mise à jour, 0 pour une ligne ignorée; la colonne renvoyée ne l'est que d'une ligne écrite. Les deux upserts
des lots a et c passent par la même description : `CompteurParFenetreJdbc` et `RegistreDePresenceEnBase` ne portent
plus de `merge`. `EcritureDesAttributsDeSession` garde ses deux textes : la bibliothèque y remplace `%TABLE_NAME%`,
qui n'est pas un identifiant SQL.

**Q2 : option 2**, clés relevées dans les migrations (`fil_d_echange` : clé primaire et `(etablissement, equipe_id)`;
`signal_d_alerte` : `id` et `(empreinte, debut_a, etat)`; `cycle_de_vie_version` : `id` et `(etablissement, objet,
version)`; une seule clé pour les quatorze autres).

**Q3 : option 2.** `Repositories` n'a plus de requête native; ses booléens sont du JPQL, qu'Hibernate traduit dans la
langue du SGBD : il sort de la garde d'architecture, qui ne lit que les classes à accès JDBC.

**Lectures des mêmes classes.** Les UUID lus par le pilote, les bornes écrites et l'ordre par une comparaison
(`order by d.fait_id is not null` → `case`) de ces classes passent au dialecte comme au lot d; `distinct on` des
réactions (`DepotEchangesJdbc`) devient un `row_number()`, commun aux deux SGBD, et la colonne booléenne en prédicat
nu une comparaison à un paramètre lié. `ProducteurDePaquetZip` lit ses UUID par le dialecte (au lieu d'un
`(UUID) map.get(…)` que le pilote Microsoft n'honorerait pas). La garde `LecturesPortablesArchitectureTest` refuse
désormais aussi un upsert écrit (`on conflict`, `merge … with`), et sa liste d'exceptions tombe de 19 classes à 2
(`EpurateurDuJournalJdbc`, `SchemaDeLaBase`, lot f).

**Restent propres à PostgreSQL dans ces classes, pour le lot g** : le bilan des flux d'interface
(`DepotMessagesDInterfaceJdbc` : `count(*) filter (…)`, `extract(epoch …)`), à porter avec le module quand ses tables
existeront sur SQL Server.

## Vérification

Voir le tableau de la story (05_stories_restantes.md, ligne « 8 e ») pour les chiffres de la passe.

- **Contrat de l'upsert** (`ContratDeLUpsert`, 9 essais, sur PostgreSQL et SQL Server réels, tables d'essai dans un
  schéma à part) : ignorer sur une clé, sur une contrainte, sur chaque clé; remplacer (colonnes remplacées seules,
  valeur nulle comprise); incrémenter et renvoyer; comptes d'un lot; et, sous concurrence — 20 tours, chacun sur une clé
  neuve, 8 connexions lâchées ensemble —, aucune clé heurtée, une seule écriture comptée pour « ignorer », 8 pour
  « remplacer », rangs 1 à 8 sans doublon pour « incrémenter ».
- **Texte exact** de chaque dialecte et refus de toute valeur ou de tout nom mal formé (`UpsertTest`).
- **Bout en bout sur SQL Server** : `CompteurParFenetreSurSqlServerTest` et `RegistreDePresenceEnBaseSurSqlServerTest`,
  dont l'upsert passe désormais par la description. Les 20 autres classes n'ont pas encore leurs tables sur SQL Server
  (lot g) : elles n'y sont vérifiées que par le contrat du dialecte.
- **PostgreSQL inchangé** : les essais d'intégration de chaque module touché, verts.

Limite constatée : retiré à titre d'essai, `with (holdlock)` n'a pas fait échouer le contrat sur SQL Server 2022 (150
tours × 8 connexions) — la fenêtre entre la lecture et l'insertion d'un même `merge` est trop courte pour que la course
se produise à coup sûr. Le verrou reste : sans lui, la course est possible (documentation de Microsoft), et elle a été
constatée sur la table des sessions (ADR-0224). L'essai prouve l'état final et l'absence de collision, non la nécessité
du verrou.

## Conséquences

**Positives**

- Plus aucun upsert écrit dans un adaptateur : 32 `on conflict` → 0 hors du dialecte (et des deux textes de Spring
  Session); un nouvel upsert se décrit une fois, et la garde refuse l'écriture directe.
- PostgreSQL reçoit le même geste sur conflit qu'avant (même cible, même mise à jour); seul le texte change d'alias.
- Oracle (US-609-i) n'aura qu'un rédacteur de plus à écrire (`merge` aussi), sans toucher aux adaptateurs.

**Négatives et dettes**

- `DepotJournalJpa` et `ProducteurDePaquetZip` prennent un cinquième paramètre de constructeur (seuil de quatre) :
  injections Spring, laissées telles plutôt que d'inventer un regroupement sans sens métier.
- Sur SQL Server, une colonne d'unicité nulle ne se comporte pas comme sur PostgreSQL (une seule valeur nulle admise
  par une contrainte unique) : affaire du schéma SQL Server (index filtré), au lot g.
