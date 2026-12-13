# ADR-0258 — Compteur des billets et export de réversibilité dans la couche SQL par SGBD

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Story** : US-609-h12a (lot h-12, première moitié : classes « à arbitrer » de la billetterie et de la
  réversibilité), décisions de l'utilisateur du 2026-12-13
- **S'appuie sur** : ADR-0014 (paquet de réversibilité au format ouvert), ADR-0105 (billetterie du soutien),
  ADR-0226 (upserts rédigés par le dialecte), ADR-0229 (accès ordinaires par Spring Data JPA, SQL par SGBD réservé à
  la couche sécurité), ADR-0230 (destruction et codes des autres établissements sur SQL Server), ADR-0246 (upsert SQL
  Server)
- **Complète** : ADR-0229, liste fermée des motifs de la couche SQL par SGBD (un motif ajouté)
- **Inventaire** : [20_inventaire_jdbc_vers_jpa.md](../../02_architecture/20_inventaire_jdbc_vers_jpa.md), § 2.2
- **Migrations** : aucune
- **Attente externe** : aucune

## Contexte et problème

L'ADR-0229 réserve le SQL écrit à la main à une couche de sécurité de la base, liste fermée, et fait passer tout autre
accès par Spring Data JPA. Six classes n'entraient dans aucun des deux cas : l'inventaire les a classées « à arbitrer »
(lot h-12). Trois concernent ce lot :

- **`BilletterieJdbc`** (billetterie du soutien) mêle des écritures ordinaires — les demandes (`billet_de_soutien`) et
  leur historique en ajout seul (`evenement_de_billet`) — et un compteur de numéros de référence
  (`compteur_de_billets`) dont l'incrément atomique est le contrat : deux ouvertures simultanées n'obtiennent jamais le
  même numéro, et les numéros d'une année se suivent depuis 1.
- **`ProducteurDePaquetZip`** produit le paquet de réversibilité d'un établissement (FONC-S03, FONC-T07) : chaque table
  du schéma, lue en flux, colonne par colonne, dans une transaction en lecture répétable, en CSV et en JSON Lines.
- **`SchemaDeLaBase`** lit le catalogue de la base par SGBD (`dialecte.tablesDuSchemaCourant` : `information_schema` et
  `pg_class` sur PostgreSQL, `INFORMATION_SCHEMA` et `MS_Description` sur SQL Server), source du périmètre de l'export
  (`PerimetreDeLExport`) et du dictionnaire des données.

Les trois classes restantes du lot (`DepotMessagesDInterfaceJdbc`, `FaitsDeFacturationJdbc`, `SourcesICLSCJdbc`,
requêtes analytiques) relèvent du lot h-12b et d'une décision distincte.

## Options considérées

### Billetterie

1. **Laisser `BilletterieJdbc` tel quel**, en JDBC. Rien à porter, mais une classe d'accès ordinaire (insérer, relire,
   lister) reste en SQL écrit à la main, à revoir pour chaque SGBD ajouté (Oracle, lot i), à l'encontre de l'ADR-0229.
2. **Tout en JPA, compteur compris, sous verrou pessimiste** : lire la ligne de l'année `PESSIMISTIC_WRITE`,
   l'incrémenter, la réécrire. Portable, mais deux allers-retours là où une instruction suffit; et la première
   ouverture d'une année ne trouve aucune ligne à verrouiller : deux premières ouvertures simultanées inséreraient
   chacune la ligne, et la seconde heurterait la clé (erreur au journal de SQL Server, numéro perdu ou ouverture
   refusée), sauf à amorcer les années à l'avance ou à verrouiller une ligne parente qui n'existe pas (le compteur est
   commun à la plateforme).
3. **Scinder** (retenue) : le compteur rejoint la couche SQL par SGBD, sur le patron de `CompteurParFenetreJdbc`
   (« verrouillage, compteurs atomiques », motif déjà admis par l'ADR-0229); les demandes et leur historique passent en
   Spring Data JPA.

### Export de réversibilité

1. **Exporter par le métamodèle JPA** (`Metamodel`, une entité par table). Le métamodèle ne connaît que les tables
   mappées : une table sans entité — tables de bibliothèques, tables écrites par la seule couche de sécurité (journal
   d'effacement, ancres du journal, sels), table qu'une migration ajoute avant son entité — serait **omise en silence**
   du paquet. C'est précisément la défaillance que la réversibilité interdit : l'organisme doit recevoir toutes ses
   données. JPA lirait aussi par entités gérées, sans flux, et les colonnes non mappées d'une table mappée
   disparaîtraient de même.
2. **Des vues en base par table exportée**, lues par des entités `@Immutable`. Une vue par table (plus de 300) à tenir
   au fil des migrations, sur deux SGBD : la même omission silencieuse dès qu'une table n'a pas sa vue, et aucun gain,
   puisque le filtre par établissement est déjà généré depuis le catalogue.
3. **Laisser les deux classes « hors couche » en JDBC générique**, sans motif. Contraire à l'ADR-0229 : une classe JDBC
   n'est admise qu'avec un motif de la liste fermée; « à arbitrer » n'est pas un état permanent.
4. **Les faire entrer dans la couche SQL par SGBD**, comme JDBC générique délibéré (retenue), sous un motif ajouté à la
   liste fermée : « export de réversibilité générique piloté par le catalogue de la base ».

## Décision

### Billetterie : scindée

- **`CompteurDeBilletsJdbc`** (couche SQL par SGBD, `securite-sgbd.txt`) réserve un numéro par une seule instruction,
  un `Upsert` que le dialecte rédige (ADR-0226) : `insert … on conflict (annee) do update set dernier =
  compteur_de_billets.dernier + 1 returning dernier` sur PostgreSQL; `merge compteur_de_billets with (updlock, holdlock)
  … output inserted.dernier` sur SQL Server, sur la seule clé `annee` (jamais `merge … on k1 or k2`, ADR-0246). La
  ligne de l'année est créée à la première ouverture et incrémentée, sous son verrou de ligne (PostgreSQL) ou de plage
  de clé (SQL Server, `holdlock`), aux suivantes : les réservations concurrentes d'une année se suivent.
- **`BilletterieJpa`** (remplace `BilletterieJdbc`, ports `Billetterie` et `SuiviDesBillets` inchangés) : entités
  `BilletDeSoutienJpa` et `EvenementDeBilletJpa` (`@Immutable`, `EntiteAIdentifiantAttribue`), dépôts
  `BilletsDeSoutienRepository` et `EvenementsDeBilletRepository`, aucune requête native. « Non fermée » devient une
  requête JPQL à sous-requêtes corrélées (`coalesce(max(rang))`); l'historique se lit par lots de 1 000 identifiants
  (loin de la limite de 2 100 paramètres de SQL Server). `reserverUnNumero` délègue au compteur dans la transaction de
  l'adaptateur (même connexion, ADR-0229).
- Un fait déjà consigné (même identifiant) n'est pas réécrit (`existsById`); un geste sur un état périmé trouve son
  rang pris (`existsByBilletAndRang`) et est refusé par une `RegleMetierViolee` (422,
  `refus.infrastructure.billetterie.demande-changee-depuis-sa-lecture`); une demande ou un numéro déjà consigné aussi
  (`…demande-ou-numero-deja-consigne`). Aucune clé n'est heurtée hors d'une vraie course, que l'unicité
  (demande, rang) tranche alors (409), comme avant.

### Export de réversibilité : couche SQL par SGBD

- **`ProducteurDePaquetZip`** et **`SchemaDeLaBase`** rejoignent `securite-sgbd.txt`, chacun avec son motif, sans
  changer de nom ni de paquet (`infrastructure.donnees`, celui de `EffaceurDeDonneesJdbc` et de
  `CodesDesAutresEtablissements`, déjà de la couche) : la couche est définie par sa liste blanche, non par un paquet,
  et renommer deux classes citées par les essais, la configuration et la documentation n'apporterait rien.
- La liste fermée de l'ADR-0229 reçoit un motif : **export de réversibilité générique, piloté par le catalogue de la
  base**. `AccesJdbcReserveArchitectureTest` borne la couche à quinze classes (les douze de l'ADR-0229, le compteur des
  billets et les deux classes de l'export) : une classe de plus exige sa propre décision.
- L'exhaustivité est prouvée sur chaque SGBD par `ExportExhaustifSurPostgresTest` et `ExportExhaustifSurSqlServerTest`
  (`PreuveDeLExportExhaustif`) : sur l'établissement de démonstration, chaque table du catalogue est exportée ou exclue
  avec son motif; chaque table exportée a son CSV et son JSON Lines aux mêmes nombres de lignes; aucune table portant
  la colonne `etablissement` n'est exclue, et chacune emporte exactement les lignes de l'établissement comptées
  avant l'export, hors cloisonnement, sans passer par lui.

## Conséquences

**Positives**

- La billetterie suit les conventions du lot h : un SGBD de plus ne touche plus qu'au compteur, une instruction rédigée
  par le dialecte. Le contrat commun (double en mémoire, PostgreSQL, SQL Server) prouve, en plus de l'existant, que
  seize ouvertures simultanées dans un même établissement prennent les numéros 1 à 16 de l'année, sans doublon ni
  trou, sur les deux SGBD.
- L'export ne peut pas omettre une table sans le dire : une table que rien ne classe fait refuser l'export
  (`PerimetreDeLExport`), et la preuve d'exhaustivité tourne désormais aussi sur SQL Server, où l'export n'était
  jusqu'ici essayé par aucune classe.
- La liste « à arbitrer » ne garde que les trois requêtes analytiques du lot h-12b.

**Négatives et risques**

- La couche SQL par SGBD grandit de trois classes (douze à quinze), dont une de plus de 300 lignes : l'export reste du
  SQL généré (noms cités depuis le catalogue, filtres de `PerimetreDeLExport`), à essayer sur chaque SGBD ajouté
  (Oracle, lot i : `tablesDuSchemaCourant`, lecture répétable, citation des identifiants).
- Comportement : un geste sur une demande périmée, ou une demande déjà consignée, répond désormais 422 (refus métier
  rédigé) au lieu de 409 (refus de clé); seule une vraie course répond encore 409. Aucun appelant ne distinguait les
  deux.
- Sur SQL Server, les identifiants `uniqueidentifier` sortent de l'export en majuscules (forme textuelle du pilote),
  en minuscules sur PostgreSQL : écart de présentation connu, sans perte, hors du périmètre de cette décision.
- Le paquet est une photographie prise à son début : la consultation de chaque dossier, que l'export inscrit au journal
  d'utilisation en produisant les Bundles FHIR, n'y figure pas (inchangé; la preuve compte les lignes avant l'export).
