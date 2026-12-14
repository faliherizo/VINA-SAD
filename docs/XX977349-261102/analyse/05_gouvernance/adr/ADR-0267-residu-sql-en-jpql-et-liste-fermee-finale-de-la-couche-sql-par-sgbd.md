# ADR-0267 — Résidu SQL en JPQL, et liste fermée finale de la couche SQL par SGBD

- **Statut** : Accepté
- **Date** : 2026-12-14
- **Story** : US-609-h13 (lot h-13, « résidu SQL → JPA / HQL »), exigence de l'utilisateur du 2026-12-14 : « Les
  requêtes devraient être en JPA et HQL sur Spring Data, comme cela compatibles avec n'importe quelle base de
  données. »
- **Amende** : ADR-0229 (liste fermée des motifs de la couche SQL par SGBD : le motif « verrouillage, compteurs
  atomiques » en sort), ADR-0258 (le compteur des billets quitte la couche SQL par SGBD), ADR-0226 (les upserts du
  compteur de quotas et du compteur des billets ne passent plus par `DialecteSql.upsert`; l'amorce du journal y reste)
- **S'appuie sur** : ADR-0013 (journal inaltérable), ADR-0036 (épuration du journal), ADR-0049 (haute disponibilité),
  ADR-0090 et ADR-0223 (cloisonnement), ADR-0105 (billetterie), ADR-0227 (gardes en ajout seul par SGBD), ADR-0230
  (codes des autres établissements), ADR-0259 (HQL 6), ADR-0260 (Oracle)
- **Inventaire** : [20_inventaire_jdbc_vers_jpa.md](../../02_architecture/20_inventaire_jdbc_vers_jpa.md), § 2.1 et lot h-13
- **Migrations** : aucune
- **Numéro** : 0263 (US-646) et 0265 (US-644) pris; 0264 et 0266 réservés à US-649 en cours; 0267 pris ici
- **Attente externe** : aucune

## Contexte et problème

Après les lots h-1 à h-12, aucune requête native ne reste sous JPA, mais quinze classes de production emploient encore
le JDBC de Spring, admises par `securite-sgbd.txt`. L'utilisateur demande que les requêtes soient en JPA / HQL sur
Spring Data, donc portables sur tout SGBD. Chaque classe a été relue pour séparer ce que JPQL dit **sans affaiblir**
la sécurité, l'atomicité ou la concurrence, de ce qui dépend vraiment d'un mécanisme propre au SGBD.

Le point dur est l'écriture sous concurrence : « incrémenter et renvoyer » (compteur de quotas, numéros des demandes
de soutien) et « créer si absente » (tête de chaîne du journal), écrits jusqu'ici en upsert par SGBD (`on conflict …
returning`, `merge … with (holdlock) … output`). JPQL n'a ni `returning` ni `merge` verrouillé, et une erreur de clé
dans une transaction JPA est d'ordinaire sans remède (PostgreSQL refuse toute instruction après elle; JPA marque la
transaction pour annulation).

## Options considérées

### Compteurs (quotas, numéros des demandes de soutien)

1. **Laisser les upserts par SGBD** (statu quo, ADR-0258). Contraire à l'exigence; à réécrire pour chaque SGBD ajouté.
2. **Verrou pessimiste puis `save`**. Rejeté par l'ADR-0258 : la première valeur d'une ligne n'a rien à verrouiller.
3. **Créer la ligne dans une transaction à elle (`REQUIRES_NEW`) et rejouer sur refus de clé**. Essayée puis écartée :
   sous une transaction appelante, chaque création emprunte une seconde connexion; des créations simultanées aussi
   nombreuses que le pool s'attendent les unes les autres jusqu'au délai du pool.
4. **`update … set n = n + 1`, lecture, sinon `insert … on conflict do nothing`, dans une seule transaction**
   (retenue). L'`update` pose le verrou de la ligne jusqu'à la fin de la transaction : la lecture qui suit rend la
   valeur que cet incrément a écrite, et deux appels simultanés obtiennent 1 et 2. Une ligne absente se crée à 1 :
   PostgreSQL fait attendre la seconde création puis ne l'insère pas; sur SQL Server et Oracle, Hibernate 6.6
   (`StandardJdbcMutationExecutor`) compte le refus de la clé pour zéro ligne **sans annuler la transaction** — le
   patron que les lots h-5 et h-9 éprouvent déjà. La création perdue, l'incrément se rejoue sur la ligne gagnante.

### Amorce de la tête de chaîne du journal

1. **Laisser l'upsert par SGBD**. Contraire à l'exigence.
2. **Transaction à elle**. Même défaut que l'option 3 des compteurs, aggravé : l'amorce s'exécute dans la transaction
   de l'acte journalisé, qui tient déjà une connexion.
3. **Verrouiller une ligne parente** (`etablissement`). Écarté : le journal n'a pas de clé étrangère vers
   l'établissement, rien ne garantit la ligne parente.
4. **Lire la tête, puis `insert … on conflict do nothing`** dans la transaction de l'acte. Essayée puis **écartée** :
   l'essai de huit premiers actes simultanés d'un établissement neuf (`ContratDuJournalEnJpql.premiersActesSimultanes`)
   passe sur PostgreSQL mais **s'interbloque sur SQL Server** (erreur 1205, victime choisie dans `existsBy…`) : la
   lecture attend la tête qu'insère un acte voisin pendant que celui-ci, sous le verrou de la tête, attend à son tour;
   l'acte victime perd son entrée de journal. Seul `merge … with (updlock, holdlock)` sérialise ces premiers actes sur
   SQL Server (verrou de plage sur la clé absente), et JPQL ne porte pas d'indication de verrou.
5. **Garder `AmorceDeLaTeteDeChaineJdbc`** (upsert rédigé par le dialecte, ADR-0226 : `on conflict do nothing` sur
   PostgreSQL, `merge … with (updlock, holdlock)` sur SQL Server) **(retenue)** : la seule écriture native du journal,
   dans sa transaction et sur sa connexion. Une garantie de concurrence de la preuve d'intégrité ne s'affaiblit pas
   pour un gain de portabilité.
   Le même essai, joué sur Oracle, révèle un défaut antérieur à ce lot : le `merge` d'Oracle ne sérialise pas deux
   insertions simultanées de la même clé, et le second premier acte échouait sur ORA-00001, perdant son entrée de
   journal. Oracle n'annulant que l'instruction fautive et la tête existant alors, `AmorceDeLaTeteDeChaineJdbc` tient
   désormais ce refus de clé (`DuplicateKeyException`) pour une amorce faite; toute autre violation remonte.

### Épuration du journal

1. **Tout laisser en SQL par SGBD**. Seule l'annonce l'exige.
2. **JPQL pour les lectures, l'ancre et la suppression; l'annonce seule en SQL par SGBD** (retenue). L'ancre est une
   entité `@Immutable` (sa colonne `transaction_de_pose` reste remplie par la base), écrite aussitôt (`saveAndFlush`);
   l'annonce (`set_config` / `sp_set_session_context`) passe par `AnnonceDeLEpurationJdbc` sur la connexion de la même
   transaction; la suppression est un `delete` JPQL que la garde de la base (Liquibase 082, 305) contrôle ligne à ligne,
   comme avant. Le port `ContexteSession` n'a pas été étendu : il pose la portée du cloisonnement à chaque emprunt de
   connexion, l'annonce ne vaut que pour une transaction.

### Codes des autres établissements

Simple lecture de codes (`<>` l'établissement, sous le contournement `VERIFICATION_D_UNICITE`) : JPQL avec `union`
(HQL 6), dépôt `CodesDesAutresEtablissementsRepository`, composant `CodesDesAutresEtablissements` injecté dans l'export
et la destruction. Rien ne s'y oppose.

### Vues du schéma analytique (ADR-0259 relue)

1. **Une entité en lecture seule par vue**, agrégations en HQL 6. Les vues sont découvertes à l'exécution dans le
   catalogue (`dialecte.vuesDuSchema`), et la requête — colonnes, filtres, regroupements — vient de la définition que
   l'utilisateur construit : il faudrait une entité par vue, tenue au fil des migrations, et du HQL généré depuis des
   noms de colonnes; une vue sans entité disparaîtrait des rapports sans erreur. HQL 6 couvre les agrégations
   (ADR-0259), pas la découverte.
2. **Garder `LecteurAnalytiqueJdbc` et `AgregateurAnalytiqueJdbc` en SQL par SGBD** (retenue), comme les comptes de
   lecture (`RegistreDesComptesDeLectureJdbc` : rôles et logins de la base).

## Décision

**Portées en JPQL / Spring Data** (adaptateurs JDBC supprimés, ports du domaine inchangés) :

| Classe supprimée | Remplacée par |
|---|---|
| `CompteurParFenetreJdbc` | `CompteurParFenetreJpa`, entité `CompteurDeDebitJpa`, `CompteurDeDebitRepository` |
| `CompteurDeBilletsJdbc` | `ReservationDesNumerosDeBillets`, entité `CompteurDeBilletsJpa`, `CompteurDeBilletsRepository` |
| `EpurateurDuJournalJdbc` (et `RetenueDuJournal`, `Horodatages`) | `EpurateurDuJournalJpa`, entité `AncreDuJournalJpa`, `AncresDuJournalRepository`, `EpurationDuJournalRepository`; l'annonce seule dans `AnnonceDeLEpurationJdbc` |
| `CodesDesAutresEtablissements` (statique, JDBC) | `CodesDesAutresEtablissements` (composant), `CodesDesAutresEtablissementsRepository` |

Le patron des compteurs est `IncrementSousConcurrence` (une transaction, trois essais au plus, erreur si la ligne n'est
ni incrémentée ni créée). `ConfigurationHauteDisponibilite` câble `CompteurParFenetreJpa`; elle reste admise pour le
seul `JdbcTemplateLockProvider` de ShedLock.

**Liste fermée finale de la couche SQL par SGBD** (`securite-sgbd.txt`, douze classes, bornée à douze par
`AccesJdbcReserveArchitectureTest`) :

| Motif | Classes |
|---|---|
| Variables de session lues par les gardes en ajout seul | `AnnonceDeLEpurationJdbc`; destruction : `EffaceurDeDonneesJdbc`, `EffacementParSgbd`, `EffacementSurPostgres`, `EffacementSurSqlServer` (catalogue des clés étrangères, `delete … returning` et empreinte par lot) |
| Catalogue de la base | `SchemaDeLaBase`, `ProducteurDePaquetZip` (export de toutes les tables, mappées ou non, ADR-0258) |
| Rôles et vues analytiques découvertes à l'exécution | `RegistreDesComptesDeLectureJdbc`, `LecteurAnalytiqueJdbc`, `AgregateurAnalytiqueJdbc` |
| Création sous concurrence que seul un verrou de plage propre au SGBD sérialise | `AmorceDeLaTeteDeChaineJdbc` (tête de chaîne du journal, `merge … with (updlock, holdlock)` sur SQL Server) |
| Schéma d'une bibliothèque tierce | `ConfigurationHauteDisponibilite` (ShedLock) |

Hors du JDBC de Spring, et donc hors de cette liste, restent au niveau de la connexion : `ContexteSessionPostgres`,
`ContexteSessionSqlServer`, `SourceDeDonneesCloisonnee`, `CloisonnementDeLaBase`, les gardes de démarrage et
`DialecteSql` (RLS, Security Policy, VPD). Le motif « verrouillage, compteurs atomiques » de l'ADR-0229 se réduit à la seule amorce de la chaîne du journal.

**Règle pour la suite** (documentée dans le `README` du socle) : toute nouvelle requête est en JPQL / HQL par Spring
Data; une classe de plus dans la couche SQL par SGBD exige sa propre décision.

## Conséquences

**Positives**

- Les compteurs, l'épuration (hors annonce) et les codes des autres établissements ne s'écrivent plus qu'une fois
  pour tous les SGBD; Oracle les reçoit sans code propre (le compteur de quotas et la réservation des numéros y sont
  essayés sous concurrence).
- L'épuration du journal est désormais essayée sur SQL Server (`JournalEnJpqlSurSqlServerTest`), ce qu'aucune classe
  ne faisait; l'amorce de la tête (restée par SGBD) y est désormais essayée sous huit premiers actes simultanés, sur
  PostgreSQL et SQL Server.
- Couche SQL par SGBD : de quinze à douze classes.

**Négatives et risques**

- Un incrément coûte deux instructions (`update`, `select`) au lieu d'une; la première requête d'une fenêtre, trois.
  Négligeable devant l'aller-retour HTTP qu'il freine.
- Sur SQL Server et Oracle, une vraie course à la création d'une ligne laisse une ligne `ERROR` au journal technique
  (refus de clé compté zéro), comme aux lots h-5 et h-9; aucune hors d'une vraie course.
- Le comportement repose sur `StandardJdbcMutationExecutor` d'Hibernate 6.6 (refus de clé d'un `on conflict do
  nothing` émulé compté zéro) : une montée d'Hibernate doit garder les essais de concurrence verts sur chaque SGBD,
  ce que la chaîne vérifie.
- Une transaction appelante en lecture répétable (photographie de l'export) ne verrait pas une ligne créée par une
  autre transaction après son début : aucune n'appelle les compteurs (inchangé).
- Les compteurs suivent un patron que l'amorce n'a pas pu suivre : leur création ne précède aucune lecture
  verrouillante d'une autre ligne dans la transaction, et leurs essais simultanés passent sur PostgreSQL, SQL Server
  et Oracle. Un nouveau « créer si absente » sous concurrence doit être essayé sur SQL Server avant d'être admis en
  JPQL.
