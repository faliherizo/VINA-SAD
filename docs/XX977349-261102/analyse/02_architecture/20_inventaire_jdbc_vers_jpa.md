# 20. Inventaire des accès JDBC à porter en Spring Data JPA

> US-609-h, décision [ADR-0229](../05_gouvernance/adr/ADR-0229-acces-ordinaires-par-spring-data-jpa.md) du 2026-12-11.
> Relevé du 2026-12-11 sur `develop` (c05605cd, après le lot g) : toutes les classes de production qui emploient
> `JdbcTemplate`, `NamedParameterJdbcTemplate` ou `JdbcClient` (`grep -rlE "JdbcTemplate|JdbcClient"` sur
> `*/src/main/java`). Chaque classe a été lue; la classification repose sur le SQL qu'elle contient. Fait suite à
> l'[inventaire 19](19_inventaire_sql_propre_a_postgresql.md) (SQL propre à PostgreSQL).

## 1. En bref

| | Classes | Lignes |
|---|---:|---:|
| **JPA** | 137 | 15 618 |
| **SÉCURITÉ-SGBD** | 8 | 834 |
| **À ARBITRER** | 6 | 1 132 |
| **Total** | 151 | 17 584 |

- 148 classes dans `telesoin-infrastructure` (121 dans `infrastructure.persistance`, 27 ailleurs : `analytique`,
  `conservation`, `donnees`, `journal`, `plateforme`, `signature`, `soutien`, `tempsreel`, `travaux`), et 3 classes de
  configuration de `telesoin-bootstrap` qui ne font que câbler des adaptateurs JDBC.
- **JPA** : accès ordinaires (CRUD, listes filtrées et paginées, comptes, agrégats par projection, tables en ajout
  seul en entités `@Immutable`). Un upsert « ne rien faire » ou un `update` puis `insert` d'une ligne ordinaire est
  du JPA (`save`), tant que l'atomicité sous concurrence n'est pas le contrat.
- **SÉCURITÉ-SGBD** : reste en SQL par SGBD, pour un motif de la liste fermée de l'ADR-0229.
- **À ARBITRER** : JPQL n'exprime pas la requête telle quelle, ou le SQL est construit depuis le catalogue; l'arbitrage
  choisit entre une réécriture HQL 6, une vue créée par migration et lue par une entité `@Immutable`, ou la couche
  sécurité.
- Trois classes en `*Jpa` sont à moitié portées : `DepotRolesDEtablissementJpa` (complète depuis h-7 : son historique
  passe par `HistoriqueDesRolesJpa`), `DepotConfigurationsDesModulesJpa` (reste `HistoriqueDesReglagesJdbc`), `DepotInterventionsJpa` (addenda des notes,
  `note_intervention_addenda`, en JDBC direct).

## 2. Couche de sécurité de la base et classes à arbitrer

### 2.1 SÉCURITÉ-SGBD — restent en SQL par SGBD

| Classe | Contexte | Motif |
|---|---|---|
| `AgregateurAnalytiqueJdbc` | Rapports et indicateurs | Agrégats sur les vues du schéma analytique (filtrage par établissement de session), SQL généré depuis la définition de graphique de l'utilisateur. |
| `AmorceDeLaTeteDeChaineJdbc` | Identité / sécurité | Tête de la chaîne d'empreintes du journal d'utilisation (preuve d'intégrité) amorcée par upsert ne-rien-faire sur la connexion et sous la restriction d'établissement de DepotJournalJpa. |
| `CompteurParFenetreJdbc` | Haute disponibilité | Compteur atomique sous concurrence : upsert incrémenter-et-renvoyer (on conflict … returning / merge with holdlock … output), l'incrément atomique est le contrat. |
| `ConfigurationHauteDisponibilite` | Haute disponibilité | Câble CompteurParFenetreJdbc et EchecsDuFluxJdbc, mais déclare aussi le JdbcTemplateLockProvider de ShedLock (schéma tiers d'une bibliothèque) qui reste en JDBC. |
| `EffaceurDeDonneesJdbc` | Réversibilité, transmission et destruction | Destruction sur instruction : set_config('telesoin.destruction_en_cours') pour franchir les déclencheurs d'ajout seul, parcours des clés étrangères dans pg_*, delete … returning avec empreinte sha256 des lignes effacées. |
| `EpurateurDuJournalJdbc` | Conservation et épuration | Purge du journal d'utilisation : set_config / sp_set_session_context pour franchir l'ajout seul, delete et pose de l'ancre (empreinte de chaîne) dans la même transaction. |
| `LecteurAnalytiqueJdbc` | Rapports et indicateurs | Lit le catalogue du schéma analytique par SGBD (dialecte.vuesDuSchema) et ses vues, qui filtrent elles-mêmes sur l'établissement du contexte de session; SQL dynamique construit depuis la requête de l'utilisateur. |
| `RegistreDesComptesDeLectureJdbc` | Rapports et indicateurs | Comptes de lecture analytique : routines analytique.ouvrir_compte / revoquer_compte (rôles/logins) et vérification dans pg_roles / sys.database_principals. |

S'y ajoutent, hors du relevé parce qu'ils n'emploient pas le JDBC de Spring : `ContexteSessionPostgres`,
`ContexteSessionSqlServer`, `SourceDeDonneesCloisonnee`, `CloisonnementDeLaBase` (contexte de session), les gardes de
démarrage `GardeDuCloisonnement` et `GardeDuCompteDExecution`, `GardeDuTransportVersLaBase`, et tout le procédural des
migrations (politiques, déclencheurs `mettre_en_ajout_seul`, vues et comptes analytiques).

### 2.2 À ARBITRER — lot h-12

| Classe | Contexte | Ce qu'il faut décider |
|---|---|---|
| `BilletterieJdbc` | Soutien | Mêle des écritures ordinaires (billets, historique) et un compteur atomique de numéros (compteur_de_billets, increment-and-return) : décider de sortir le compteur dans une classe SÉCURITÉ-SGBD, sur le patron de CompteurParFenetreJdbc, et de passer le reste en JPA. |
| `DepotMessagesDInterfaceJdbc` | Interfaces HL7 / ICLSC / DCI | Journal en ajout seul (JPA), mais tableau de bord des flux par CTE + count(*) filter (where) + extract(epoch) : décider HQL 6, vue en base ou SQL natif par SGBD. |
| `FaitsDeFacturationJdbc` | Facturation des partenaires | Rapprochement des factures en distinct on (propre à PostgreSQL) avec exists imbriqués : décider réécriture row_number en HQL 6, vue en base ou SQL natif par SGBD. |
| `ProducteurDePaquetZip` | Réversibilité, transmission et destruction | Export de réversibilité de tout un établissement, table par table, piloté par le catalogue, en flux et en lecture répétable : décider s'il reste en JDBC générique (hors couche sécurité) ou s'il passe par le métamodèle Hibernate. |
| `SchemaDeLaBase` | Réversibilité, transmission et destruction | Introspection générique du catalogue par SGBD (dialecte.tablesDuSchemaCourant) : décider si elle rejoint la couche SQL par SGBD ou le métamodèle JPA (qui ne voit pas les tables non mappées). |
| `SourcesICLSCJdbc` | Interfaces HL7 / ICLSC / DCI | Extraction statistique par CTE multiples (with iclsc, effectives, presents, premiers…) : décider HQL 6 (CTE), vue en base ou SQL natif. |

## 3. Lots proposés

Chaque lot porte 8 à 14 classes d'un même contexte métier, avec leurs suites de contrat sur les deux SGBD, supprime
ses adaptateurs JDBC et son fichier de liste blanche, et s'arrête vert.

| Lot | Contexte | Classes | Lignes | Dépendance ou précaution |
|---|---|---:|---:|---|
| h-0 | Pilote (fait) | 3 | 344 | — |
| h-1 | Demandes, services rendus et médication, travaux planifiés (fait) | 10 | 1315 | fait : `DepotDemandesJdbc.ouAucune` déplacée dans l'aide neutre `ClauseInJamaisVide` (h-6 débloqué) |
| h-2 | Documentation clinique (notes, plans, gabarits, saisies) (fait) | 11 | 1503 | fait : les vues étroites des plans de h-1 réconciliées avec les entités complètes |
| h-3 | Dossier usager, fiche et signature électronique (fait) | 13 | 1508 | fait : `DepotFichesUsagerJpa` tient `DepotHistoriqueDeLaFicheJpa`, portés ensemble; les dépôts de signature passent de `infrastructure.signature` à `infrastructure.persistance` (seul paquet balayé par JPA) |
| h-4 | Horaires, compétences, affectations et continuité (fait, 10 sur 11) | 11 | 1300 | fait : les aides statiques des absences, exceptions et horaires types deviennent l'aide neutre `IdentifiantsDerives`; `AnomaliesReleveesJdbc` reste en JDBC (upsert à plusieurs clés gardé tel quel le temps du correctif de l'upsert SQL Server, ADR-0246) et reste seul dans `h-4.txt` |
| h-5 | Planification des interventions, routes et terrain (fait, avec `AnomaliesReleveesJdbc` de h-4) | 9 | 1328 | fait : les insertions idempotentes (lieux, liens, positions, tracés reconstitués, anomalies) passent en HQL `insert … on conflict do nothing`, sans requête native; `distinct on` des verrous remplacé par un tri et le premier par occurrence; `h-4.txt` et `h-5.txt` supprimés |
| h-6 | Partenaires et facturation | 14 | 1834 | emploie `DepotDemandesJdbc.ouAucune` : après h-1, ou h-1 déplace l'aide d'abord |
| h-7 | Identité, accès et sécurité applicative (fait) | 13 | 1096 | fait : l'aide statique de `HistoriqueDesRolesJdbc` employée par `HistoriqueDesReglagesJdbc` (h-8) devient l'aide neutre `SignaturesDeVersionEnBase` (lecture d'une signature) et `InstantsEnBase.versBase` (écriture de l'instant) : h-8 débloqué |
| h-8 | Paramétrage de l'établissement et plateforme | 13 | 996 | ~~après h-7~~ levée : h-7 a déplacé l'aide de `HistoriqueDesRolesJdbc` dans `SignaturesDeVersionEnBase` |
| h-9 | Interfaces RSIPA, ICLSC, DCI, et échanges (fait) | 13 | 1644 | fait : l'aide de `BoiteDEnvoiJdbc` (troncature du détail) employée par `RecusDeLivraisonJdbc` vit désormais dans `LivraisonDeNotificationJpa` |
| h-10 | Rapports, indicateurs, détail et soutien | 14 | 1383 | `LectureDuDetail` (aide commune des `Detail*`) : dans le lot |
| h-11 | Conservation, réversibilité, destruction (registres), haute disponibilité | 14 | 1453 | `RetenueDuJournal` après la fin du lot g-bis (autre agent) |
| h-12 | Classes à arbitrer (§ 2.2), une fois l'arbitrage rendu | 6 | 1132 | décision de l'utilisateur par classe |

### 3.1 Parallélisme

Les lots ne partagent aucun fichier de production : chacun touche ses adaptateurs, ses entités et ses dépôts Spring
Data (un fichier chacun), et ses propres classes de configuration de `telesoin-bootstrap` quand un adaptateur y est
construit à la main. Deux lots peuvent donc courir en même temps (deux agents au plus, un worktree chacun), sous
trois contraintes d'ordre :

- ~~**h-6 après h-1**~~ levée : h-1 a déplacé `DepotDemandesJdbc.ouAucune` dans l'aide neutre `ClauseInJamaisVide`
  (paquet `infrastructure.persistance`), que `DepotMandatsJdbc` et `DepotPartenairesJdbc` emploient déjà;
- ~~**h-8 après h-7**~~ levée : h-7 a déplacé l'aide statique de `HistoriqueDesRolesJdbc` dans l'aide neutre
  `SignaturesDeVersionEnBase` (paquet `infrastructure.persistance`), qu'emploie `HistoriqueDesReglagesJdbc`;
- **h-11** n'emporte `RetenueDuJournal` qu'une fois le lot g-bis fusionné.

Paires indépendantes, par exemple : h-1 ∥ h-2, h-3 ∥ h-4, h-5 ∥ h-7, h-6 ∥ h-9, h-8 ∥ h-10, h-11 ∥ h-12.

### 3.2 Fichiers partagés et comment éviter les conflits

| Fichier | Risque | Règle |
|---|---|---|
| `infrastructure/persistance/Repositories.java` (1 228 lignes, toutes les interfaces Spring Data) | chaque lot y ajouterait ses dépôts | **ne plus y ajouter** : un dépôt Spring Data par fichier, à côté de son entité (`CiblesDIndicateursRepository`…); les dépôts existants y restent |
| `ApplicationTelesoin` (`@EnableJpaRepositories`, `@EntityScan`) | enregistrement des entités | **aucune modification** : le balayage du paquet `infrastructure.persistance` trouve entités et dépôts, imbriqués ou non |
| `AccesJdbcReserveArchitectureTest` (liste blanche) | chaque lot raccourcit la liste | **un fichier par lot** dans `telesoin-bootstrap/src/test/resources/architecture/acces-jdbc-admis/` (`h-1.txt`…); le lot supprime le sien, sans toucher aux autres |
| `AucuneSuppressionPhysiqueArchitectureTest` | un `delete from` écrit devient un `deleteById` : l'entrée passe d'une liste à l'autre | une ligne `Map.entry` par adaptateur, ajoutée en fin de `SUPPRESSIONS_ADMISES` (passée en `Map.ofEntries` au lot h-0, sans plafond de dix); un conflit d'ajout en fin de liste se résout en gardant les deux lignes |
| `application.yml`, `ConfigurationDuSgbd`, `ConfigurationDuCloisonnement` | réglages JPA communs | **aucune modification attendue**; un réglage Hibernate nouveau passe par un ADR |
| Classes de configuration de `telesoin-bootstrap` qui construisent un adaptateur JDBC à la main (`ConfigurationJoursFeries`, `ConfigurationDuCourtierTempsReel`…) | deux lots dans la même configuration | chaque configuration concernée est rattachée au lot de son adaptateur (§ 4) |
| Journaux Liquibase `db.changelog-master.yaml` et `db/sqlserver/db.changelog-sqlserver.yaml` | ajout d'un changeset | aucune migration attendue (les tables existent); si un lot en a besoin : changement générique, numéro réservé dans `05_stories_restantes.md` avant de commencer — h-1 : 311 (SQL Server seul, index uniques filtrés du suivi de la médication) |

### 3.3 Le patron du pilote (h-0)

- **Simple** : `DepotCiblesDIndicateursJpa` + `CibleDIndicateurJpa` (`@Immutable`, `EntiteAIdentifiantAttribue`) +
  `CiblesDIndicateursRepository` (requête dérivée). Contrat commun au double en mémoire (`ContratDuDepotDesCiblesDIndicateurs`).
- **Liste paginée** : `DepotListesDAttenteJpa` + `InscriptionEnListeDAttenteJpa`, `ChangementDePrioriteJpa` +
  `ListesDAttenteRepository` (JPQL : jointure sur l'attribut `rang` de la valeur de priorité, `coalesce(cast(…))`,
  tri total, `Page` Spring Data et requête de compte explicite).
- **Agrégat** : `DepotPortsDAttacheJpa` + `PortDAttacheJpa` (clé composite) + `PortsDAttacheRepository` (projection
  `select new …EffectifDUnite(…, count(p)) … group by`).
- **Contrats** : `ContratDuDepotDesPortsDAttache`, `ContratDuDepotDesListesDAttente` (interfaces étendant
  `BaseDuContratJpa`), chacune jouée par `…JpaSurPostgresTest` et `…JpaSurSqlServerTest`.

## 4. Inventaire complet

Classification : **JPA**, **SÉC.** (SÉCURITÉ-SGBD), **ARB.** (À ARBITRER). Lot : h-0 fait, h-1 à h-11 portage,
h-12 après arbitrage, « reste SQL » pour la couche sécurité.

| Classe | Paquet | Lignes | Classe. | Contexte métier | Lot | Tables principales | Motif |
|---|---|---:|---|---|---|---|---|
| `DepotArchivesJdbc` | conservation | 127 | JPA | Conservation et épuration | h-11 | `element_archive` | Ajout seul + listes et comptages. |
| `DepotCalendrierDeConservationJdbc` | conservation | 82 | JPA | Conservation et épuration | h-11 | `regle_de_conservation` | Versions en ajout seul + liste. |
| `DepotEpurationsJdbc` | conservation | 194 | JPA | Conservation et épuration | h-11 | `proposition_d_epuration` `element_d_epuration` `decision_d_epuration` `rapport_d_epuration` | Registre en ajout seul (proposition, décision, rapport) : entités immuables. |
| `DepotGelsDeConservationJdbc` | conservation | 94 | JPA | Conservation et épuration | h-11 | `gel_de_conservation` `levee_de_gel` | Ajout seul (gel + levée) avec jointure externe. |
| `EpurateurDuJournalJdbc` | conservation | 136 | SÉC. | Conservation et épuration | reste SQL | `journal_utilisation` `ancre_du_journal` | Purge du journal d'utilisation : set_config / sp_set_session_context pour franchir l'ajout seul, delete et pose de l'ancre (empreinte de chaîne) dans la même transaction. |
| `FaitsDeConservationJdbc` | conservation | 95 | JPA | Conservation et épuration | h-11 | `usager` `journal_utilisation` `episode_suivi` `piece_jointe` | Projection de dates (greatest, max/count corrélés) exprimable en JPQL/HQL 6. |
| `RetenueDuJournal` | conservation | 29 | JPA | Conservation et épuration | h-11 | `journal_utilisation` | Une seule lecture min(rang) filtrée : requête JPQL. |
| `AutorisationsDesServicesJdbc` | persistance | 71 | JPA | Demandes et listes d'attente | h-1 ✅ | `demande_service` `plan_intervention` `plan_intervention_version` | Lecture étroite (projection, count corrélé). |
| `DepotDemandesJdbc` | persistance | 247 | JPA | Demandes et listes d'attente | h-1 ✅ | `demande_service` `demande_evenement` `attribut_referentiel` | CRUD + historique en ajout seul (rang max+1) + file paginée triée par attribut de référentiel. |
| `DepotListesDAttenteJdbc` | persistance | 175 | JPA | Demandes et listes d'attente | h-0 | `liste_attente_inscription` `liste_attente_priorite` `attribut_referentiel` | CRUD + historique des priorités en ajout seul + liste paginée triée. |
| `DepotOrientationsJdbc` | persistance | 172 | JPA | Demandes et listes d'attente | h-1 ✅ | `demande_orientation` `demande_orientation_commentaire` | CRUD avec réponse par update conditionnel + commentaires en ajout seul. |
| `BrouillonsATerminerJdbc` | persistance | 100 | JPA | Documentation clinique | h-2 ✅ | `note_brouillon` `formulaire_saisie` `usager` `gabarit_de_note` | Liste projetée « mes brouillons » (deux requêtes, sous-requêtes corrélées) : projections JPQL. |
| `DepotCiblagesDesTypesDePlanJdbc` | persistance | 100 | JPA | Documentation clinique | h-2 ✅ | `type_de_plan_ciblage` `type_de_plan_ciblage_code` | Ajout seul; le plus récent par not exists. |
| `DepotCorrectionsDeFichesJdbc` | persistance | 59 | JPA | Documentation clinique | h-2 ✅ | `fiche_correction` | Ajout seul + liste. |
| `DepotGabaritsDePlanJdbc` | persistance | 188 | JPA | Documentation clinique | h-2 ✅ | `gabarit_de_plan` `gabarit_de_plan_activation` | Ajout seul, structure en JSON, activation en vigueur par max(numero). |
| `DepotInterventionsJpa` | persistance | 135 | JPA | Documentation clinique | h-2 ✅ | `note_intervention` `(JPA)` `note_intervention_addenda` `(JDBC)` | Déjà en JPA pour les notes; reste le JDBC des addenda en ajout seul (insert + liste). |
| `DepotNotesProgressivesJdbc` | persistance | 227 | JPA | Documentation clinique | h-2 ✅ | `note_brouillon` `gabarit_de_note` | CRUD brouillons + versions de gabarits (max(version) corrélé). |
| `DepotPlansDInterventionJdbc` | persistance | 306 | JPA | Documentation clinique | h-2 ✅ | `plan_intervention` `plan_intervention_version` `plan_intervention_inscription` `plan_intervention_element` | Versions en ajout seul avec filles + dernière version par max(numero). |
| `DepotReglesDeConsignationJdbc` | persistance | 112 | JPA | Documentation clinique | h-2 ✅ | `regle_de_consignation` `regle_de_consignation_champ` | Ajout seul; la plus récente par not exists. |
| `DepotRetraitsDeGabaritsJdbc` | persistance | 69 | JPA | Documentation clinique | h-2 ✅ | `gabarit_de_note_retrait` | Ajout seul + listes. |
| `DepotRetraitsDeVersionsJdbc` | persistance | 68 | JPA | Documentation clinique | h-2 ✅ | `questionnaire_retrait` | Ajout seul + liste et comptage. |
| `DepotSaisiesEnCoursJdbc` | persistance | 139 | JPA | Documentation clinique | h-2 ✅ | `formulaire_saisie` | CRUD (update tant que non close) + listes, JSON en colonne. |
| `DepotConsignesDeSecuriteJdbc` | persistance | 127 | JPA | Dossier usager / fiche | h-3 ✅ | `consigne_securite` | Ajout + retrait par update conditionnel. |
| `DepotDeclarationsDeConsentementJdbc` | persistance | 80 | JPA | Dossier usager / fiche | h-3 ✅ | `consentement_finalite` | Ajout seul + liste ordonnée. |
| `DepotFichesUsagerJdbc` | persistance | 313 | JPA | Dossier usager / fiche | h-3 ✅ | `fiche_usager` `fiche_usager_adresse` `fiche_usager_personne_ressource` `fiche_usager_identifiant_source` | Agrégat avec verrou optimiste (version) et listes filles remplacées, liste paginée : entité @Version + collections. |
| `DepotHistoriqueDeLaFicheJdbc` | persistance | 86 | JPA | Dossier usager / fiche | h-3 ✅ | `fiche_usager_version` `fiche_usager_changement` | Ajout seul avec numéro max+1 (unicité tenue par contrainte). |
| `DepotMilieuxDeVieJdbc` | persistance | 75 | JPA | Dossier usager / fiche | h-3 ✅ | `milieu_de_vie` | Ajout seul + liste. |
| `DepotPiecesJointesJdbc` | persistance | 118 | JPA | Dossier usager / fiche | h-3 ✅ | `piece_jointe` `piece_jointe_retrait` | Ajout seul + liste avec jointure externe. |
| `DepotRapportsDeDemarrageJdbc` | persistance | 108 | JPA | Dossier usager / fiche | h-3 ✅ | `import_de_demarrage` `ligne_d_import_de_demarrage` | Ajout seul + lectures ordonnées. |
| `DepotFacturationJdbc` | persistance | 195 | JPA | Facturation des partenaires | h-6 | `tarif_d_entente` `facture_de_prestataire` `ligne_de_facture` `decision_sur_facture` | Ajout seul (tarifs, factures, lignes, décisions) + listes. |
| `DepotFormatsDeFactureJdbc` | persistance | 124 | JPA | Facturation des partenaires | h-6 | `format_de_facture` `essai_de_format_de_facture` `mise_en_vigueur_de_format` | Ajout seul (versions, essais, mises en vigueur), JSON en colonne. |
| `DepotGrillesTarifairesJdbc` | persistance | 65 | JPA | Facturation des partenaires | h-6 | `grille_tarifaire` `tarif_de_grille` | Versions en ajout seul + liste. |
| `FaitsDeFacturationJdbc` | persistance | 165 | ARB. | Facturation des partenaires | h-12 (après arbitrage) | `service_rendu_version` `service_rendu` `service_declare_rattache` `service_declare_partenaire` | Rapprochement des factures en distinct on (propre à PostgreSQL) avec exists imbriqués : décider réécriture row_number en HQL 6, vue en base ou SQL natif par SGBD. |
| `ServicesDeclaresReconnusJdbc` | persistance | 52 | JPA | Facturation des partenaires | h-6 | `service_declare_partenaire` `decision_service_declare` `mandat_partenaire` `service_declare_rattache` | Projection jointe avec not exists : JPQL. |
| `ServicesFacturesJdbc` | persistance | 70 | JPA | Facturation des partenaires | h-6 | `ligne_de_facture` `facture_de_prestataire` `usager` `valeur_referentiel` | Projection avec sous-requêtes limitées à 1 (dialecte.limiter) : JPQL/HQL 6. |
| `CompteurParFenetreJdbc` | persistance | 55 | SÉC. | Haute disponibilité | reste SQL | `compteur_de_debit` | Compteur atomique sous concurrence : upsert incrémenter-et-renvoyer (on conflict … returning / merge with holdlock … output), l'incrément atomique est le contrat. |
| `ConfigurationDuCourtierTempsReel` | telesoin | 85 | JPA | Haute disponibilité | h-11 | `-` | Configuration de démarrage qui ne fait que câbler RegistreDePresenceEnBase (JdbcTemplate + DialecteSql); suivra cet adaptateur. |
| `ConfigurationHauteDisponibilite` | telesoin | 143 | SÉC. | Haute disponibilité | reste SQL | `verrou_ordonnanceur` | Câble CompteurParFenetreJdbc et EchecsDuFluxJdbc, mais déclare aussi le JdbcTemplateLockProvider de ShedLock (schéma tiers d'une bibliothèque) qui reste en JDBC. |
| `EchecsDuFluxJdbc` | persistance | 46 | JPA | Haute disponibilité | h-11 | `echec_du_flux_analytique` | Insertion, lecture par clé et purge de lignes ordinaires (aucune atomicité exigée). |
| `RegistreDePresenceEnBase` | tempsreel | 142 | JPA | Haute disponibilité | h-11 | `presence_temps_reel` | Présence par battement : upsert, update de renouvellement et purges de lignes ordinaires. |
| `AmorceDeLaTeteDeChaineJdbc` | persistance | 39 | SÉC. | Identité / sécurité | reste SQL | `journal_tete_de_chaine` | Tête de la chaîne d'empreintes du journal d'utilisation (preuve d'intégrité) amorcée par upsert ne-rien-faire sur la connexion et sous la restriction d'établissement de DepotJournalJpa. |
| `ComptesEnVigueurJdbc` | persistance | 70 | JPA | Identité / sécurité | h-7 ✅ | `compte_utilisateur` `etablissement` | Trois comptages (dont un joint) : requêtes count JPQL. |
| `DepotAccesLocauxJdbc` | persistance | 85 | JPA | Identité / sécurité | h-7 ✅ | `acces_local_autorise` | Update-puis-insert et retrait daté : merge JPA. |
| `DepotChampsDExerciceJdbc` | persistance | 59 | JPA | Identité / sécurité | h-7 ✅ | `champ_d_exercice_mouvement` | Ajout seul avec rang max+1 (unicité tenue par contrainte) + liste. |
| `DepotClientsExternesJdbc` | persistance | 139 | JPA | Identité / sécurité | h-7 ✅ | `client_externe` `revocation_client_externe` | Ajout seul + insert-si-absent; deux lectures sous cloisonnement.contourner (service séparé qui reste SQL) : la requête elle-même est ordinaire. |
| `DepotConfigurationsDeFederationJdbc` | persistance | 88 | JPA | Identité / sécurité | h-7 ✅ | `federation_etablissement` | Update-puis-insert d'une ligne par établissement : merge JPA. |
| `DepotIncompatibilitesDePermissionsJdbc` | persistance | 75 | JPA | Identité / sécurité | h-7 ✅ | `incompatibilite_permissions` | CRUD avec levée par update. |
| `DepotLiaisonsInstitutionnellesJdbc` | persistance | 65 | JPA | Identité / sécurité | h-7 ✅ | `liaison_institutionnelle` | Ajout + lecture filtrée; lu sous le contournement « authentification » posé ailleurs (@HorsCloisonnement). |
| `DepotRolesDEtablissementJpa` | persistance | 130 | JPA | Identité / sécurité | h-7 ✅ | `role_etablissement` `attribution_role` `(JPA)` `role_version` | Déjà en JPA; reste le JDBC de l'historique en ajout seul via HistoriqueDesRolesJdbc. |
| `DepotSelsEnveloppesJdbc` | persistance | 60 | JPA | Identité / sécurité | h-7 ✅ | `sel_de_pseudonymisation` | Versions en ajout seul (upsert ne-rien-faire) + liste. |
| `HistoriqueDesRolesJdbc` | persistance | 111 | JPA | Identité / sécurité | h-7 ✅ | `role_version` `attribution_role_mouvement` | Historique en ajout seul (insert + listes), appelé par DepotRolesDEtablissementJpa. |
| `PreferencesDeLangueJdbc` | persistance | 52 | JPA | Identité / sécurité | h-7 ✅ | `compte_utilisateur` | Lecture et update d'une colonne du compte. |
| `RegistreDesClesJdbc` | persistance | 53 | JPA | Identité / sécurité | h-7 ✅ | `registre_des_cles` | Registre en ajout seul + liste. |
| `RegistreDesTentativesInconnues` | journal | 109 | JPA | Identité / sécurité | h-7 ✅ | `tentative_sur_compte_inconnu` `cle_des_tentatives` | Ajout seul + liste paginée avec count(*) over (partition by) (fenêtre exprimable en HQL 6); le HMAC-SHA256 est calculé en Java, pas en base. |
| `DepotChangementsDeSituationJdbc` | persistance | 172 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `changement_de_situation` `decision_sur_changement` `annulation_de_changement` `prise_en_acte_d_annulation` | Ajout seul + liste multi-jointures externes. |
| `DepotDoublonsDUsagersJdbc` | persistance | 118 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `doublon_d_usagers` `decision_sur_doublon` | Ajout seul (doublon, décisions au rang) + liste. |
| `DepotEvaluationsRsipaJdbc` | persistance | 139 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `evaluation_rsipa` | Ajout seul idempotent par empreinte (upsert ne-rien-faire d'une ligne ordinaire) + listes. |
| `DepotFaitsICLSCJdbc` | persistance | 113 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `fait_recu_d_iclsc` `decision_sur_fait_iclsc` | Ajout seul (fait idempotent, décision) + liste avec jointure externe. |
| `DepotFormatsRsipaJdbc` | persistance | 102 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `format_import_rsipa` | Versions en ajout seul + liste. |
| `DepotMessagesDInterfaceJdbc` | persistance | 240 | ARB. | Interfaces HL7 / ICLSC / DCI | h-12 (après arbitrage) | `message_d_interface` `traitement_de_message` | Journal en ajout seul (JPA), mais tableau de bord des flux par CTE + count(*) filter (where) + extract(epoch) : décider HQL 6, vue en base ou SQL natif par SGBD. |
| `RepertoireRsipaDesUsagersJdbc` | persistance | 94 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `usager` `fiche_usager_identifiant_source` `valeur_referentiel` | Deux projections filtrées (in) : JPQL. |
| `SourcesDCIJdbc` | persistance | 67 | JPA | Interfaces HL7 / ICLSC / DCI | h-9 ✅ | `note_intervention` `usager` `valeur_referentiel` `note_versee_au_dci` | Projection jointe avec not exists + marquage en ajout seul. |
| `SourcesICLSCJdbc` | persistance | 120 | ARB. | Interfaces HL7 / ICLSC / DCI | h-12 (après arbitrage) | `service_rendu_version` `fiche_usager_identifiant_source` `participant_occurrence` `decision_correction_service` | Extraction statistique par CTE multiples (with iclsc, effectives, presents, premiers…) : décider HQL 6 (CTE), vue en base ou SQL natif. |
| `DepotChoixDesMoteursIaJdbc` | persistance | 55 | JPA | Paramétrage de l'établissement | h-8 | `choix_moteur_ia` | Historique en ajout seul + liste. |
| `DepotConfigurationsDesModulesJpa` | persistance | 61 | JPA | Paramétrage de l'établissement | h-8 | `reglage_module` `(JPA)` `reglage_module_version` `(JDBC)` | Déjà en JPA; reste le JDBC des versions publiées via HistoriqueDesReglagesJdbc. |
| `DepotContactsJdbc` | persistance | 56 | JPA | Paramétrage de l'établissement | h-8 | `contact_etablissement` | Liste remplacée en bloc (delete + insert) : collection d'éléments. |
| `DepotCyclesDeVieJdbc` | persistance | 103 | JPA | Paramétrage de l'établissement | h-8 | `cycle_de_vie_version` `cycle_de_vie_etat` `cycle_de_vie_transition` | Versions en ajout seul avec états et transitions. |
| `DepotSurchargesDeLibellesJdbc` | persistance | 60 | JPA | Paramétrage de l'établissement | h-8 | `surcharge_de_libelle` | Historique en ajout seul + liste. |
| `DepotSurchargesDeParametresJdbc` | persistance | 62 | JPA | Paramétrage de l'établissement | h-8 | `parametre_localise` | Historique en ajout seul + liste. |
| `HistoriqueDesReglagesJdbc` | persistance | 57 | JPA | Paramétrage de l'établissement | h-8 | `reglage_module_version` | Versions en ajout seul (insert + liste) : entité immuable. |
| `DepotDisponibilitesDesPartenairesJdbc` | persistance | 57 | JPA | Partenaires | h-6 | `disponibilite_partenaire` | Ajout seul + liste. |
| `DepotInvitationsAuPortailJdbc` | persistance | 64 | JPA | Partenaires | h-6 | `invitation_au_portail` `invitation_au_portail_avis` | Ajout seul + lecture jointe. |
| `DepotMandatsJdbc` | persistance | 183 | JPA | Partenaires | h-6 | `mandat_partenaire` `mandat_message` `mandat_signalement` | CRUD avec fin par update conditionnel + messages en ajout seul. |
| `DepotPartagesDePiecesJdbc` | persistance | 102 | JPA | Partenaires | h-6 | `partage_piece_partenaire` `retrait_partage_piece` | Ajout seul + liste avec jointure externe. |
| `DepotPartenairesJdbc` | persistance | 285 | JPA | Partenaires | h-6 | `partenaire` `partenaire_version` `partenaire_version_territoire` `partenaire_version_service` | Versions en ajout seul (insert-si-absent) + rattachements avec retrait. |
| `DepotPiecesDeposeesJdbc` | persistance | 122 | JPA | Partenaires | h-6 | `piece_deposee_partenaire` `decision_piece_deposee` | Ajout seul + liste avec jointure externe. |
| `DepotPlansPartagesJdbc` | persistance | 233 | JPA | Partenaires | h-6 | `partenaire_au_plan` `retrait_partenaire_au_plan` `acces_partenaire_au_plan` `retrait_acces_partenaire_au_plan` | Ajout seul (nominations, accès, retraits, consultations) + listes. |
| `DepotReglesDesTypesJdbc` | persistance | 158 | JPA | Partenaires | h-6 | `regles_type_partenaire` | Versions en ajout seul (JSON) + dernière par max(version). |
| `DepotServicesDeclaresJdbc` | persistance | 124 | JPA | Partenaires | h-6 | `service_declare_partenaire` `decision_service_declare` `service_declare_rattache` | Ajout seul + liste avec jointure externe. |
| `AnomaliesReleveesJdbc` | persistance | 86 | JPA | Planification et tournées | h-5 ✅ | `anomalie_relevee` | Upsert d'une ligne ordinaire sous ShedLock, liste, suppression. |
| `DepotAbsencesJdbc` | persistance | 93 | JPA | Planification et tournées | h-4 ✅ | `absence_intervenant` | Ajout + annulation par update. |
| `DepotAttributionsDeCasJdbc` | persistance | 107 | JPA | Planification et tournées | h-4 ✅ | `attribution_de_cas` `fin_attribution_de_cas` `attribut_referentiel` | Ajout seul (attribution et fin) + liste avec jointure externe. |
| `DepotAutorisationsDHeuresJdbc` | persistance | 99 | JPA | Planification et tournées | h-4 ✅ | `heures_autorisees` | Ajout seul + liste par usager. |
| `DepotAvisDAffectationJdbc` | persistance | 92 | JPA | Planification et tournées | h-4 ✅ | `avis_d_affectation` `prise_de_connaissance_d_avis` | Ajout seul + insert-si-absent de la prise de connaissance. |
| `DepotCompetencesDesIntervenantsJdbc` | persistance | 120 | JPA | Planification et tournées | h-4 ✅ | `competence_intervenant` | CRUD (insert, update de validité, delete de ligne ordinaire). |
| `DepotConflitsDeTerrainJdbc` | persistance | 91 | JPA | Planification et tournées | h-5 ✅ | `operation_de_terrain` `reconciliation_de_terrain` | Ajout seul de la décision + liste avec jointure externe. |
| `DepotContinuiteJdbc` | persistance | 252 | JPA | Planification et tournées | h-4 ✅ | `suspension_de_services` `reprise_de_services` `occurrence_suspendue` `transfert_de_charge` | Ajout seul (suspensions, reprises, transferts) + listes. |
| `DepotExceptionsDHoraireJdbc` | persistance | 128 | JPA | Planification et tournées | h-4 ✅ | `horaire_exception` `horaire_exception_plage` | Ajout avec plages filles + annulation par update. |
| `DepotHorairesTypesJdbc` | persistance | 140 | JPA | Planification et tournées | h-4 ✅ | `horaire_type` `horaire_type_quart` `horaire_type_pause` `horaire_type_secteur` | Versions immuables avec filles imbriquées : agrégat d'entités immuables. |
| `DepotInterventionsPlanifieesJdbc` | persistance | 540 | JPA | Planification et tournées | h-5 ✅ | `intervention_planifiee` `intervention_competence_requise` `occurrence_intervention` `deplacement_occurrence` | CRUD volumineux (occurrence mise à jour, participants et retraits en ajout seul); à découper en entités. |
| `DepotJustificationsDEcartJdbc` | persistance | 71 | JPA | Planification et tournées | h-4 ✅ | `justification_d_ecart_de_route` | Ajout seul + liste. |
| `DepotLieuxJdbc` | persistance | 57 | JPA | Planification et tournées | h-5 ✅ | `lieu_localise` | Cache de géocodage : lecture + upsert ne-rien-faire. |
| `DepotOperationsDeTerrainJdbc` | persistance | 96 | JPA | Planification et tournées | h-5 ✅ | `operation_de_terrain` | Journal en ajout seul (unicité intervenant/identifiant client) + liste. |
| `DepotPortsDAttacheJdbc` | persistance | 85 | JPA | Planification et tournées | h-0 | `port_d_attache` | CRUD + agrégat group by (count) : projection JPQL. |
| `DepotRattachementsDesUsagersJdbc` | persistance | 112 | JPA | Planification et tournées | h-4 ✅ | `rattachement_usager` `usager_programme` | Update-puis-insert, liste remplacée, décomptes group by : projections JPQL. |
| `DepotRoutesJdbc` | persistance | 206 | JPA | Planification et tournées | h-5 ✅ | `version_de_plan_de_routes` `etape_de_route` `retour_de_route` `intervention_non_affectee` | Versions en ajout seul + dernière version par max(numero). |
| `DepotTracesExecuteesJdbc` | persistance | 77 | JPA | Planification et tournées | h-5 ✅ | `position_de_route_executee` | Insertion idempotente (upsert ne-rien-faire), liste, purge des jours échus. |
| `DepotTracesReconstitueesJdbc` | persistance | 120 | JPA | Planification et tournées | h-5 ✅ | `retour_de_route` `etape_de_route` `version_de_plan_de_routes` `trace_reconstituee` | Ajout seul + lectures filtrées (not exists). |
| `LiensDeConsultationJdbc` | persistance | 55 | JPA | Planification et tournées | h-5 ✅ | `lien_consultation_occurrence` | Ajout seul idempotent (upsert ne-rien-faire) + liste. |
| `RattachementsDeLUsagerJdbc` | persistance | 45 | JPA | Planification et tournées | h-1 ✅ | `demande_service` `plan_intervention` | Deux comptages d'existence : existsBy. |
| `ConfigurationJoursFeries` | telesoin | 33 | JPA | Plateforme / exploitation | h-8 | `-` | Configuration de démarrage qui ne fait que câbler JoursFeriesJdbc; suivra la migration JPA de cet adaptateur. |
| `DepotEmpreinteDEnvironnementJdbc` | plateforme | 68 | JPA | Plateforme / exploitation | h-8 | `empreinte_d_environnement` | Ligne unique lue puis estampillée par update conditionnel (where nature is null) : update JPQL conditionnel. |
| `DepotNotesDeVersionJdbc` | plateforme | 154 | JPA | Plateforme / exploitation | h-8 | `note_de_version` `note_de_version_element` | CRUD agrégat (brouillon mis à jour, éléments réécrits en bloc); le gel après publication est un déclencheur de la base, pas du code. |
| `JournalDeLExploitationJdbc` | persistance | 99 | JPA | Plateforme / exploitation | h-8 | `journal_utilisation` | Liste paginée + count filtrés (lecture sous la portée d'exploitation de la RLS, sans contournement propre). |
| `JoursFeriesJdbc` | plateforme | 99 | JPA | Plateforme / exploitation | h-8 | `jour_ferie` | CRUD simple (liste, insertion, suppression d'une ligne ordinaire). |
| `RegistreDesIncidentsJdbc` | persistance | 89 | JPA | Plateforme / exploitation | h-8 | `signal_d_alerte` | Ajout seul idempotent (upsert ne-rien-faire) + lecture par période. |
| `AgregateurAnalytiqueJdbc` | analytique | 71 | SÉC. | Rapports et indicateurs | reste SQL | `analytique.*` `(vues)` | Agrégats sur les vues du schéma analytique (filtrage par établissement de session), SQL généré depuis la définition de graphique de l'utilisateur. |
| `DelaisDesDemandesJdbc` | persistance | 84 | JPA | Rapports et indicateurs | h-10 | `demande_service` `demande_evenement` `valeur_referentiel` `libelle_referentiel` | Projection (min corrélés par jalon); moyenne, médiane et percentiles calculés en Java. |
| `DepotCiblesDIndicateursJdbc` | persistance | 84 | JPA | Rapports et indicateurs | h-0 | `cible_indicateur` | Versions en ajout seul + liste. |
| `DepotDictionnaireJdbc` | persistance | 160 | JPA | Rapports et indicateurs | h-10 | `dictionnaire_entree` `dictionnaire_correspondance` | CRUD (update de définition, fermeture de validité). |
| `DepotRapportsAnalytiquesJdbc` | persistance | 131 | JPA | Rapports et indicateurs | h-10 | `rapport_analytique` | CRUD de définitions (colonnes, filtres en JSON), comptage, suppression. |
| `DepotTableauxDeBordJdbc` | persistance | 155 | JPA | Rapports et indicateurs | h-10 | `tableau_de_bord` | CRUD avec tuiles en JSON, comptage, suppression (le « analytique » n'est que le paquet du domaine). |
| `DepotVuesEnregistreesJdbc` | persistance | 171 | JPA | Rapports et indicateurs | h-10 | `vue_de_rapport` `vue_de_rapport_filtre` | CRUD avec filtres réécrits en bloc, comptage, suppression. |
| `DetailDeLActiviteCliniqueJdbc` | persistance | 62 | JPA | Rapports et indicateurs | h-10 | `note_intervention` `episode_suivi` `valeur_referentiel` | Projection de détail filtrée par période : JPQL. |
| `DetailDeLAdhesionJdbc` | persistance | 57 | JPA | Rapports et indicateurs | h-10 | `mesure_attendue` `episode_suivi` | Projection de détail filtrée par période. |
| `DetailDeLUtilisationJdbc` | persistance | 58 | JPA | Rapports et indicateurs | h-10 | `journal_utilisation` | Projection de détail filtrée par période. |
| `DetailDesAlertesJdbc` | persistance | 64 | JPA | Rapports et indicateurs | h-10 | `alerte` | Projection de détail filtrée par période. |
| `DetailDesDelaisDesDemandesJdbc` | persistance | 94 | JPA | Rapports et indicateurs | h-10 | `demande_service` `demande_evenement` `valeur_referentiel` `libelle_referentiel` | Projection en sous-requête (min corrélés) paginée. |
| `DetailDuParcJdbc` | persistance | 59 | JPA | Rapports et indicateurs | h-10 | `appareil` | Projection filtrée. |
| `FaitsDesDemandesEnAttenteJdbc` | persistance | 97 | JPA | Rapports et indicateurs | h-10 | `demande_service` `demande_evenement` `liste_attente_inscription` `valeur_referentiel` | Projection en sous-requête (min corrélés, cast) : JPQL/HQL 6 ou vue. |
| `LecteurAnalytiqueJdbc` | analytique | 103 | SÉC. | Rapports et indicateurs | reste SQL | `analytique.*` `(vues)` `catalogue` `information_schema` | Lit le catalogue du schéma analytique par SGBD (dialecte.vuesDuSchema) et ses vues, qui filtrent elles-mêmes sur l'établissement du contexte de session; SQL dynamique construit depuis la requête de l'utilisateur. |
| `RegistreDesComptesDeLectureJdbc` | analytique | 123 | SÉC. | Rapports et indicateurs | reste SQL | `acces_analytique` `pg_roles` `sys.database_principals` | Comptes de lecture analytique : routines analytique.ouvrir_compte / revoquer_compte (rôles/logins) et vérification dans pg_roles / sys.database_principals. |
| `DepotClesDuDestinataireJdbc` | persistance | 65 | JPA | Réversibilité, transmission et destruction | h-11 | `cle_du_destinataire` | Registre en ajout seul + liste. |
| `DepotDemandesDeTransmissionJdbc` | persistance | 106 | JPA | Réversibilité, transmission et destruction | h-11 | `demande_de_transmission` | Insertion + remise par update conditionnel unique. |
| `DepotDestructionsJdbc` | persistance | 171 | JPA | Réversibilité, transmission et destruction | h-11 | `instruction_destruction` `piece_visee_par_destruction` `journal_effacement` `journal_effacement_table` | Registre en ajout seul (instructions et journaux d'effacement); l'effacement lui-même est dans EffaceurDeDonneesJdbc. |
| `DepotFinsDeContratJdbc` | persistance | 115 | JPA | Réversibilité, transmission et destruction | h-11 | `fin_de_contrat` `remise_de_fin_de_contrat` `accuse_de_fin_de_contrat` | Faits en ajout seul insérés s'ils manquent (upsert ne-rien-faire de lignes ordinaires) + lecture jointe. |
| `DepotPaquetsDeDonneesJdbc` | persistance | 102 | JPA | Réversibilité, transmission et destruction | h-11 | `paquet_de_donnees` `paquet_de_donnees_fichier` | Preuves en ajout seul + listes. |
| `EffaceurDeDonneesJdbc` | donnees | 164 | SÉC. | Réversibilité, transmission et destruction | reste SQL | `pg_constraint` `pg_class` `pg_attribute` `toutes` | Destruction sur instruction : set_config('telesoin.destruction_en_cours') pour franchir les déclencheurs d'ajout seul, parcours des clés étrangères dans pg_*, delete … returning avec empreinte sha256 des lignes effacées. |
| `ProducteurDePaquetZip` | donnees | 308 | ARB. | Réversibilité, transmission et destruction | h-12 (après arbitrage) | `toutes` `les` `tables` `du` | Export de réversibilité de tout un établissement, table par table, piloté par le catalogue, en flux et en lecture répétable : décider s'il reste en JDBC générique (hors couche sécurité) ou s'il passe par le métamodèle Hibernate. |
| `SchemaDeLaBase` | donnees | 56 | ARB. | Réversibilité, transmission et destruction | h-12 (après arbitrage) | `information_schema` `pg_class` `DATABASECHANGELOG` | Introspection générique du catalogue par SGBD (dialecte.tablesDuSchemaCourant) : décider si elle rejoint la couche SQL par SGBD ou le métamodèle JPA (qui ne voit pas les tables non mappées). |
| `DepotAdministrationsDeMedicamentJdbc` | persistance | 117 | JPA | Services rendus et médication | h-1 ✅ | `administration_de_medicament` | Ajout seul + liste. |
| `DepotObservationsDeLaMedicationJdbc` | persistance | 103 | JPA | Services rendus et médication | h-1 ✅ | `observation_de_la_medication` | Ajout seul + liste. |
| `DepotServicesRendusJdbc` | persistance | 243 | JPA | Services rendus et médication | h-1 ✅ | `service_rendu` `service_rendu_version` `service_rendu_tache` `decision_correction_service` | Ajout seul (versions, tâches, décisions) + listes filtrées. |
| `PreuvesDeConfirmationJdbc` | persistance | 113 | JPA | Services rendus et médication | h-1 ✅ | `preuve_de_confirmation` `service_rendu_version` | Ajout seul + lecture jointe, dans la transaction de DepotServicesRendusJdbc. |
| `DepotAttestationsDeSignatureHorsLigneJdbc` | persistance | 86 | JPA | Signature électronique | h-3 ✅ | `signature_de_note_hors_ligne` | Ajout seul (unicité par note) + liste. |
| `DepotDossiersDeSignatureJdbc` | signature | 160 | JPA | Signature électronique | h-3 ✅ | `document_signe` `etape_de_document_signe` `acte_de_signature` | Ajout seul + requête de documents en attente (sous-requêtes count/sum corrélées) exprimable en JPQL. |
| `DepotEvenementsDeSignatureJdbc` | signature | 42 | JPA | Signature électronique | h-3 ✅ | `evenement_de_signature_recu` | Journal en ajout seul idempotent (existence puis insertion). |
| `DepotReglesDeSignatureJdbc` | signature | 105 | JPA | Signature électronique | h-3 ✅ | `regle_de_signature` `etape_de_regle_de_signature` | Versions en ajout seul avec étapes filles; unicité de rang tenue par la clé. |
| `DepotSceauxDeSignatureJdbc` | signature | 60 | JPA | Signature électronique | h-3 ✅ | `sceau_de_signature` `acte_de_signature` | Ajout seul + lecture par jointure : entité immuable. |
| `DepotSignaturesPersonnellesJdbc` | signature | 148 | JPA | Signature électronique | h-3 ✅ | `signature_personnelle` `preuve_de_signature_personnelle` `acte_de_signature` | CRUD (changement d'état) + preuves en ajout seul. |
| `BilletterieJdbc` | persistance | 243 | ARB. | Soutien | h-12 (après arbitrage) | `compteur_de_billets` `billet_de_soutien` `evenement_de_billet` | Mêle des écritures ordinaires (billets, historique) et un compteur atomique de numéros (compteur_de_billets, increment-and-return) : décider de sortir le compteur dans une classe SÉCURITÉ-SGBD, sur le patron de CompteurParFenetreJdbc, et de passer le reste en JPA. |
| `DepotAccesDeSoutienJdbc` | soutien | 141 | JPA | Soutien | h-10 | `acces_de_soutien` `acces_de_soutien_portee` `decision_sur_acces_de_soutien` | Ajout seul (accès, portées, décisions au rang). |
| `RegistreDesActesDeSoutienJdbc` | soutien | 50 | JPA | Soutien | h-10 | `acte_sous_acces_de_soutien` | Ajout seul + liste filtrée. |
| `DepotFenetresDeTravauxJdbc` | travaux | 147 | JPA | Travaux planifiés | h-1 ✅ | `fenetre_de_travaux` `fenetre_de_travaux_portee` | CRUD avec annulation par update conditionnel; portée en table fille. |
| `RegistreDesAvisDeTravauxJdbc` | travaux | 57 | JPA | Travaux planifiés | h-1 ✅ | `avis_de_travaux` | Ajout seul avec rang max+1 et liste. |
| `AppelsDesOccurrencesJdbc` | persistance | 86 | JPA | Échanges et communication | h-9 ✅ | `session_appel` `lien_appel_occurrence` | Lecture filtrée + lien en ajout seul idempotent (upsert ne-rien-faire). |
| `BoiteDEnvoiJdbc` | persistance | 136 | JPA | Échanges et communication | h-9 ✅ | `envoi_de_notification` `livraison_de_notification` `recu_a_relire` | Boîte d'envoi relayée sous ShedLock (aucun skip locked ni for update) : dépôt idempotent par upsert ne-rien-faire, update d'état, journal en ajout seul. |
| `DepotAppelsDeFilJdbc` | persistance | 133 | JPA | Échanges et communication | h-9 ✅ | `appel_de_fil` `invite_a_un_appel_de_fil` | Session d'appel rangée en entier (upsert d'une ligne ordinaire) : save/merge. |
| `DepotEchangesJdbc` | persistance | 352 | JPA | Échanges et communication | h-9 ✅ | `fil_d_echange` `message_d_echange` `participation_a_un_fil` `fin_de_participation_a_un_fil` | Ajout seul (upserts ne-rien-faire de lignes ordinaires) + listes; réaction en vigueur par row_number (fenêtre HQL 6). |
| `DepotJetonsDAppareilJdbc` | persistance | 60 | JPA | Échanges et communication | h-9 ✅ | `jeton_d_appareil` | Upsert d'une ligne ordinaire, liste, suppression. |
| `RecusDeLivraisonJdbc` | persistance | 72 | JPA | Échanges et communication | h-9 ✅ | `recu_a_relire` `livraison_de_notification` | Liste + update de marquage + ajout au journal (numéro max+1). |

## 5. Suivi

| Lot | État |
|---|---|
| h-0 | ✅ 2026-12-11, branche `us-609-h0-cadre-jpa` : ADR-0229, cet inventaire, cadre de contrat, 3 dépôts pilotes, garde d'architecture |
| h-1 | ✅ 2026-12-11, branche `us-609-h1-jpa-demandes` : les 10 classes portées (demandes et événements, orientations et commentaires, lectures étroites des demandes et des plans, administrations et observations de la médication, services rendus avec versions, tâches, preuves et décisions, fenêtres et avis de travaux), adaptateurs JDBC et `h-1.txt` supprimés; six suites de contrat sur PostgreSQL et SQL Server; aide neutre `ClauseInJamaisVide`; `ViolationDUnicite` traduit un refus d'index unique sur les deux SGBD; changeset SQL Server `311` : index uniques filtrés du suivi de la médication (la 303 refusait la deuxième valeur nulle). Les adaptateurs de travaux passent du paquet `infrastructure.travaux` à `infrastructure.persistance` (balayage JPA inchangé). Les plans ne sont lus que par deux vues étroites (`PlanDInterventionCiteJpa`, `EntreeEnVigueurDePlanJpa`), sans empiéter sur h-2 |
| h-2 | ✅ 2026-12-11, branche `us-609-h2-jpa-documentation-clinique` : les 11 classes portées (mes brouillons, ciblages des types de plan, corrections de fiches, gabarits de plan et leurs activations, addenda des notes, brouillons et gabarits de notes, plans d'intervention avec versions, éléments, responsables et inscriptions, règles de consignation, retraits de gabarits et de versions, saisies en cours), adaptateurs JDBC et `h-2.txt` supprimés, aucune requête native; quatre suites de contrat (notes progressives, formulaires en cours, plans et ciblages, règles de consignation) et le contrat commun des gabarits de plan joués sur PostgreSQL et SQL Server. Les vues étroites de h-1 (`PlanDInterventionCiteJpa`, `EntreeEnVigueurDePlanJpa`) cèdent la place aux entités complètes `PlanDInterventionJpa` et `VersionDuPlanJpa` (une entité par table); `PlansCitesRepository` les lit. Aucun changeset : le schéma existant se valide tel quel sur les deux SGBD (312–319 restent libres) |
| h-3 | ✅ 2026-12-13, branche `us-609-h3-jpa-dossier-usager` : les 13 classes portées (fiche usager avec son historique, consignes de sécurité, déclarations de consentement, milieux de vie, pièces jointes et retraits, rapports de démarrage, attestations de signature hors ligne, règles, dossiers, sceaux, signatures personnelles et événements reçus de la signature électronique), adaptateurs JDBC, l'aide `EtapesDuCircuitJdbc` et `h-3.txt` supprimés, aucune requête native. La fiche garde sa version en colonne simple, écrite par une mise à jour conditionnelle (`@DynamicUpdate` + `@OptimisticLocking(DIRTY)`), comme le retrait d'une consigne; ses listes sont remplacées en bloc (`DepotFichesUsagerJpa.remplacerLesListes`, admise dans `AucuneSuppressionPhysiqueArchitectureTest`); la recherche des usagers passe en Criteria (pliage des accents, jokers échappés). Les dépôts de signature passent de `infrastructure.signature` à `infrastructure.persistance`. Trois suites de contrat (fiche usager, dossier de l'usager avec les contrats communs des milieux de vie et des attestations, signature électronique) jouées sur PostgreSQL et SQL Server. Aucun changeset (388 et 389 restent libres) : `piece_jointe.empreinte` (`char(64)` / `nchar(64)`) se valide sur les deux SGBD par `@JdbcTypeCode(CHAR)` et une définition `nchar(64)` réservée à la validation |
| h-4 | ✅ 2026-12-13, branche `us-609-h4-jpa-horaires-et-affectations` : 10 des 11 classes portées (absences, exceptions d'horaire, horaires types, compétences, avis d'affectation et prises de connaissance, justifications d'écart, attributions de cas, heures autorisées, continuité — suspensions, reprises, transferts de charge —, rattachements des usagers et programmes), adaptateurs JDBC supprimés, aucune requête native. Les annulations passent par des mises à jour conditionnelles JPQL (`annuleeA is null`), la prise de connaissance d'un avis par une insertion HQL idempotente (`not exists`), les rôles exclusifs par une jointure sur les attributs du référentiel; le remplacement d'une autorisation d'heures déjà remplacée reste refusé par `ViolationDUnicite`. `AnomaliesReleveesJdbc` reste en JDBC : son upsert à plusieurs clés est gardé tel quel le temps du correctif de l'upsert SQL Server (ADR-0246), seul dans `h-4.txt`. **Migration SQL Server 393** : `ux_heures_autorisees_remplace` refait filtré `remplace_id is not null` (l'index non filtré refusait la deuxième autorisation initiale); PostgreSQL inchangé, 392 reste libre. Deux suites de contrat (horaires et compétences; charge et continuité, avec le contrat commun des heures autorisées) 17/17 sur PostgreSQL et 17/17 sur SQL Server — complété au lot h-5 (✅ 2026-12-13) : `AnomaliesReleveesJdbc` porté en JPA, `h-4.txt` supprimé |
| h-5 | ✅ 2026-12-13, branche `us-609-h5-jpa-planification-et-terrain` : les 8 classes du lot portées (interventions planifiées avec compétences requises, occurrences, participants, avertissements acceptés, retraits et déplacements avec leurs conflits; versions de plans de routes, étapes, retours, interventions non affectées et verrous; tracés reconstitués et journal de leur reprise; positions des routes exécutées; lieux localisés; liens de consultation; saisies de terrain et réconciliation), plus `AnomaliesReleveesJdbc` laissée par h-4; adaptateurs JDBC, `h-4.txt` et `h-5.txt` supprimés, aucune requête native. Les insertions idempotentes (lieux, liens, positions, tracés reconstitués) passent en HQL `insert … values … on conflict do nothing` : PostgreSQL le rend tel quel; sur SQL Server, Hibernate émet un `insert` simple et rend 0 sur un refus d'unicité, sans marquer la transaction (le refus est seulement journalisé en `ERROR` par `SqlExceptionHelper`). L'upsert « remplacer » des anomalies devient « inscrire si absente, sinon mettre à jour » (JPQL), sûr sous concurrence sur les deux SGBD; sa clé est unique (la clé primaire), pas multiple. Le `distinct on` des verrous de route (propre à PostgreSQL) devient un tri suivi du premier verrou par occurrence. Une seconde décision de réconciliation reste refusée par `ViolationDUnicite`. `AucuneSuppressionPhysiqueArchitectureTest` suit les deux purges (anomalies, positions) dans leurs repositories; le plancher fixe de `AccesJdbcReserveArchitectureTest` (> 100 entrées) devient « liste non vide ». Aucun changeset (394 et 395 restent libres). Deux suites de contrat (planification, avec le contrat commun des anomalies; routes et terrain, avec cinq essais de concurrence) 17/17 sur PostgreSQL et 17/17 sur SQL Server. **Insertions idempotentes sans bruit SQL Server, 2026-12-13** (branche `correctif-journal-insertions-idempotentes`) : chaque doublon ignoré sur SQL Server écrivait une ligne `ERROR` de `SqlExceptionHelper` (« Violation of PRIMARY KEY », lue comme une panne par l'exploitation) — 28 sur une passe des deux contrats SQL Server, 5 en séquentiel et 23 sous concurrence; le refus n'arrête que l'instruction, la transaction englobante continue (l'anomalie refusée est ensuite remplacée et validée). **Motif retenu pour les lots suivants** : une méthode par défaut du repository lit la clé (`existsById`) et n'insère que si elle est absente; l'insertion HQL `values … on conflict do nothing` reste le repli des écritures simultanées (1 si inscrit, 0 sinon, aucune exception, une seule ligne). Après : 0 ligne `ERROR` en séquentiel; sous concurrence, seuls les fils lâchés ensemble par la barrière des contrats entre la lecture et l'insertion heurtent encore la clé, comptés zéro (10 et 11 lignes sur deux passes, aucune sur PostgreSQL); en service, la course exige deux écritures de la même clé dans la même milliseconde (lot de positions renvoyé pendant son premier envoi, deux reprises simultanées). Écartés : `insert … select … where not exists … on conflict do nothing` (Hibernate 6.6.53 le refuse sur SQL Server : « Can't emulate conflict clause with constraint name for more than one row to insert »); le même sans `on conflict` (la course deviendrait une exception qui annule la transaction); une option d'Hibernate traduisant `do nothing` en `merge` (aucune en 6.6.53 : `SQLServerSqlAstTranslator` émet un `insert` simple, et l'émulation `merge` de `do update` est sans `holdlock`); la lecture verrouillante (`updlock, holdlock`), dont les verrous de plage exposent à l'interblocage 1205 (ADR-0246), pire qu'une ligne de journal; baisser le niveau de `SqlExceptionHelper`, qui masquerait les vraies pannes. Une position à l'instant plus fin que la microseconde de la colonne passe la lecture et retombe sur le repli |
| h-6 | à faire |
| h-7 | ✅ 2026-12-13, branche `us-609-h7-jpa-identite-et-acces` : les 13 classes portées (comptes en vigueur et subsistants, langue retenue au profil, accès locaux autorisés, champs d'exercice, clients de l'API externe et leurs révocations, configurations de fédération, incompatibilités de permissions, liaisons institutionnelles, historique des rôles — versions et mouvements d'attribution — qui complète `DepotRolesDEtablissementJpa`, sels de pseudonymisation enveloppés, registre des clés, registre des tentatives sur compte inconnu), adaptateurs JDBC et `h-7.txt` supprimés, aucune requête native. **Aide déplacée pour h-8** : la lecture de signature que `HistoriqueDesReglagesJdbc` empruntait à `HistoriqueDesRolesJdbc` devient l'aide neutre `SignaturesDeVersionEnBase`, l'écriture de l'instant passe par `InstantsEnBase.versBase` : h-8 n'attend plus h-7. Aucun `on conflict` HQL (le journal SQL Server reste sans `ERROR` sur un doublon ignoré) : la création d'un sel prend d'abord un verrou pessimiste sur la ligne de l'établissement, puis inscrit la version si elle manque (une seule création l'emporte entre quatre fils, sans erreur); la révocation d'un client externe est une insertion HQL `insert … select … where not exists`; la clé HMAC des tentatives est tirée dans sa propre transaction si elle manque (seule une collision exacte au tout premier tirage entre deux instances journaliserait encore un refus). La fonction de fenêtre des répétitions de tentatives devient une sous-requête corrélée dans un `select new`. Le rang d'un champ d'exercice reste max + 1, l'index unique tranchant toujours une course. `CompteJpa` gagne la colonne `langue_preferee` en lecture seule, écrite par une mise à jour JPQL. Les entités ne montrent ni secret, ni enveloppe, ni empreinte dans leur `toString()`. Écart connu : l'ancien registre des tentatives écrivait `survenue_a` à l'heure locale de la JVM; JPA l'écrit en UTC, comme la colonne le documente, sans reprise des lignes existantes. Aucun changeset (398 et 399 restent libres). Deux suites de contrat (comptes, accès et fédération; rôles, permissions et clés, avec un essai de concurrence sur les sels) 13/13 sur PostgreSQL et 13/13 sur SQL Server |
| h-8 | à faire |
| h-9 | ✅ 2026-12-13, branche `us-609-h9-jpa-interfaces-et-echanges` : les 13 classes portées (boîte d'envoi et journal des livraisons, reçus de livraison, jetons d'appareil, appels tenus et liens aux occurrences, appels de fil et invités, fils, participations, messages, versions, pièces, suppressions, accusés et réactions des échanges, changements de situation HL7 avec décisions, annulations et prises en acte, doublons d'usagers et décisions, faits reçus de l'I-CLSC et décisions, évaluations, formats et répertoire du RSIPA, notes à verser au DCI), adaptateurs JDBC et `h-9.txt` supprimés, aucune requête native. Écritures idempotentes à la manière de h-5 : lecture de la clé (`existsById`) puis insertion HQL `on conflict do nothing` (dépôt dans la boîte d'envoi, reçus à relire, liens d'appel, évaluations par empreinte, faits I-CLSC par clé, fil d'équipe tenu par ses deux clés sans `merge … on k1 or k2`); rangement d'un appel de fil, de ses invités et d'un jeton d'appareil par insertion si absent puis mise à jour JPQL. Sur SQL Server, seule une course réelle laisse un `ERROR` au journal (refus de clé compté zéro). Réclamation d'un reçu : verrou pessimiste sur l'envoi puis mise à jour conditionnelle `… and reluLe is null` (compte retourné) : un reçu relu une seconde fois n'ajoute plus de ligne au journal, et des relectures simultanées des reçus d'un même envoi prennent des numéros distincts (écart voulu : l'ancien code ajoutait une ligne à chaque relecture et deux relectures simultanées se disputaient max + 1). Réaction en vigueur : la fenêtre `row_number` devient un `not exists` corrélé départagé par l'identifiant (l'ancien ordre était indéterminé entre gestes simultanés). `message_d_interface` reste à h-12 : vue étroite en lecture seule `MessageDInterfaceCiteJpa`. Les refus de doublon remontent en `DataIntegrityViolationException` (409), non plus en `DuplicateKeyException` (aucun appelant ne distinguait la sous-classe; `DepotsDInterfaceSurPostgresTest` ajusté). Retrait d'un jeton périmé admis dans `AucuneSuppressionPhysiqueArchitectureTest`. Aucun changeset (398 et 399 restent libres), aucun ADR. Deux suites de contrat (notifications et appels; interfaces et échanges, avec essais de concurrence) et les contrats communs aux doubles (échanges, appels de fil, évaluations, formats, répertoire) 25/25 sur PostgreSQL et 25/25 sur SQL Server; couverture (unitaires + BDD + PostgreSQL + SQL Server) des 73 classes et classes internes touchées : 100 % de lignes et de branches chacune |
| h-10 | à faire |
| h-11 | à faire |
| h-12 | à faire |
