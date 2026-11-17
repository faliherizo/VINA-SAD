# Journal de réalisation des stories

> Tenu au fil de l'implémentation, story par story, dans l'ordre de la [roadmap](01_roadmap.md).
> Chaque entrée dit ce qui est fait, ce qui a été trouvé en chemin, et ce qui reste.

## Validation des exigences fonctionnelles, e2e et essais de charge (2026-11-17)

| Élément | Détail |
|---|---|
| Traçabilité | [09_tracabilite_exigences_fonctionnelles.md](../01_analyse/09_tracabilite_exigences_fonctionnelles.md) : 46 exigences confrontées au code — **8 implémentées, 20 partielles, 16 manquantes, 2 hors logiciel**; chaque statut cite sa preuve et son test |
| Ajout (FONC-S02) | Journal détaillé consultable par l'établissement : `ConsulterLeJournal` (administration, pilotage; ≤ 400 jours; la consultation est elle-même journalisée — `CONSULTER_LE_JOURNAL`), `GET /api/utilisation/journal?du&au&page` (jours du calendrier inclus), écran `/journal`. Tests : application (4), PostgreSQL par HTTP (3), e2e |
| e2e par exigence | Projet Playwright `exigences` (`npm run e2e:exigences`), données `e2e/exigences/donnees/exigences-fonctionnelles.json` et `journal.json` : 48 tests (écran, contenu, langue, refus d'accès, axe-core) et 16 `fixme` portant le critère des exigences manquantes; `coherence.spec.ts` échoue si la matrice et les données divergent |
| Charge | `telesoin/performance/` : plan JMeter, données CSV, SLA/SLO en CSV, `analyser-sli.py` (verdict, code de sortie); [10_sla_sli_slo_essais_de_charge.md](../02_architecture/10_sla_sli_slo_essais_de_charge.md). Essai de fumée local : 365 requêtes, 0 erreur, p95 lecture 68 ms, p95 écriture 89 ms |

### Constats

| Constat | Suite |
|---|---|
| Le plan JMeter visait `GET /api/usagers/{id}` (404) : le dossier est sous `/api/usagers/{id}/dossier`, et l'usager `2222…` n'appartient pas à `SQ-CN` — trouvés par la sonde manuelle avant l'essai | Corrigé dans le plan et les données |
| La capacité n'est pas mesurée : l'essai de référence exige la pré-production sur PostgreSQL | Avant la première mise en service |

## US-104 — Modules activables par établissement (incrément 1 fait, 2026-11-17)

### Fait

| Élément | Détail |
|---|---|
| Domaine | `ActivationDeModule` (période `[du, au)`), `ModulesDuTenant` (immuable : activer — dépendances actives à la date d'effet, RG-104-1; désactiver — refusé si un module actif ensuite le requiert, RG-104-2; socle intouchable, RG-104-8; désactivation antérieure au début = annulation), exceptions `DependanceInactive`, `ModuleRequisParUnAutre`, `ModuleSocle`, `ModuleInactif` (404, code stable `erreur.module-indisponible`) |
| Garde unique | `GardeDesModules` (application) déduit le module du **paquet** du cas d'utilisation à partir des contextes déclarés (US-103); `AspectGardeDesModules` l'applique à toute méthode publique de la couche application dont le premier argument est un `ContexteAutorisation` — aucun cas d'utilisation modifié, tout nouveau cas d'utilisation gardé d'office. Le contexte `plateforme` (socle, porteur de la garde) est exclu |
| Dates | Dates d'effet au **calendrier des établissements** (`telesoin.fuseau-horaire`, défaut `America/Toronto`) : l'horloge de la plateforme est en UTC, « aujourd'hui » aurait basculé à 19 h ou 20 h |
| Gestion | `GererLesModulesDuTenant` (super-administrateur; acte journalisé `ADMINISTRER_LES_MODULES`), `GET /api/exploitation/etablissements/{code}/modules`, `POST …/{cle}/activation` et `…/{cle}/desactivation` (date d'effet facultative) |
| Données | Liquibase `035` : `tenant_module` (clé établissement + module, contrainte de période); **continuité** : chaque établissement déjà inscrit reçoit les 11 modules non socles — avant US-104, toutes les fonctions étaient offertes à tous. Aucune donnée métier n'est touchée par une désactivation (RG-104-4) |
| Écran SA-02 | Bouton « Modules » par établissement; panneau listant chaque module (socle, état daté, dépendances sous leur libellé), date d'effet facultative, activation directe, désactivation **confirmée** par le dialogue natif partagé (focus enfermé puis rendu); refus du serveur affichés tels quels. Intercepteur : titre « Fonction non offerte à votre établissement » pour le code `erreur.module-indisponible` |
| Tests | Domaine 13; application 5 (dont date locale vs UTC); `ModulesDesEtablissementsSurPostgresTest` (garde réelle par HTTP : fonction disparue pour l'établissement concerné seul, **données restituées à l'identique** à la réactivation, dépendance, module requis, rétroactivité refusée, socle, 403); interface : intercepteur (Karma) et e2e (bascules, confirmation, retour du focus, axe-core panneau et dialogue, 8 largeurs) |

### Constats en chemin

| # | Constat | Suite |
|---|---|---|
| — | `CloisonnementParLocataireTest` agissait au nom de `SQ-EST`, établissement **absent du registre**, accepté jusque-là sur la seule foi d'un en-tête. Depuis US-104, un établissement inconnu n'a aucun module : l'essai utilise désormais `SQ-AT`, inscrit | Corrigé |
| — | La garde ne s'applique qu'aux appels au nom d'une personne : l'ingestion des mesures (`EnregistrerMesureRecue`, contexte système interne) et les traitements planifiés (rappels de `NotifierLesMesuresManquees`) ignorent encore l'activation — un établissement sans « communication » recevrait des rappels | US-104 incrément 2 |
| — | Configuration par module (JSON Schema, RG-104-6), autorisation IA préalable (RG-104-7), historique des changements avec motif | US-104 incrément 2, US-310, US-301 |
| — | Masquage des écrans d'un module inactif (le serveur refuse déjà; l'interface affiche encore l'entrée de menu) | US-105 (navigation calculée par le serveur) |
| — | Lecture de l'activation à chaque appel : une requête indexée par cas d'utilisation; un cache invalidé à la bascule sera nécessaire sous charge | US-104 incrément 2, budget de performance |

## US-103 — Catalogue des modules déclaré par le code (incrément 1 fait, 2026-11-17)

### Fait

| Élément | Détail |
|---|---|
| Domaine `plateforme` | `CleDeModule`, `DescripteurDeModule` (clé, version, clé de libellé dérivée, dépendances, **contextes métier possédés**, socle), `CatalogueDesModules` (refuse au démarrage : clé ou contexte en double — `DeclarationEnDouble`; dépendance inconnue ou cycle — `DependanceInvalide`, en nommant les modules; calcule la fermeture des dépendances; rapproche le catalogue persisté : mise à jour, retrait daté une seule fois, retour), `ModuleAuCatalogue`, port `DepotCatalogueDesModules` (aucune suppression offerte) |
| Application | `SynchroniserLeCatalogue` (au démarrage; refuse un module sans libellé traduit — `LibelleManquant` — avant toute écriture; rend les retraits), `ConsulterLeCatalogue` (super-administrateur; un module retiré sans traduction s'affiche sous sa clé), port `TraductionDesLibelles` |
| Infrastructure | Liquibase `034-catalogue-des-modules.sql` (schéma seul, **aucune insertion**), `DepotCatalogueDesModulesJpa`, `TraductionParRessources` (`i18n/libelles.properties`, fr-CA), `GET /api/exploitation/modules` |
| Déclarations | `ConfigurationModules` : 13 modules (`plateforme` et `identite` socles; `organisation`, `usager`, `questionnaires`, `telesurveillance`, `dossier-sante`, `education`, `espace-usager`, `objets-connectes`, `communication`, `rapports`, `ia-assistance`), graphe **dérivé des imports réels** du code |
| Écran SA-03 | `/exploitation/modules`, entrée de navigation « Catalogue des modules » (super-administrateur); tableau à en-têtes de ligne, dépendances affichées sous leur libellé, retraits datés, lecture seule, état « indisponible » explicite |
| Tests | Domaine 14; application 5; `ModulesDeclaresArchitectureTest` (5 : catalogue valide, **aucun contexte orphelin**, **aucune dépendance vers un module non requis** — éprouvé par mutation : retirer `questionnaires` des dépendances de `telesurveillance` fait échouer le test en nommant 18 classes —, aucune migration n'écrit dans le catalogue, chaque libellé traduit); `CatalogueDesModulesSurPostgresTest` (4 : écrit au démarrage, idempotent, retrait daté sans effacement, HTTP 200/403); e2e `catalogue-modules.spec.ts` (16 : contenu, lecture seule, navigation, refus à 3 rôles, état d'erreur, axe-core, 8 largeurs) |

### Défaut d'architecture trouvé et corrigé

| # | Constat | Correction |
|---|---|---|
| D-6 | `domain.questionnaire.ReponseQuestionnaire` importait `domain.mesure.ModeCollecte` : les questionnaires dépendaient de la télésurveillance, qui dépend elle-même des questionnaires (règles d'alerte sur réponse). Aucun découpage en modules n'était possible sans cycle | `ModeCollecte` déplacé dans le noyau partagé (`domain.partage`), 29 imports ajustés; aucun effet en base (valeur d'énumération inchangée) |

### Écarts constatés, reportés

| Constat | Story |
|---|---|
| `sante` (dossier de santé) et `interpretation` (aide à l'interprétation par IA) se référencent mutuellement : l'aide ne peut pas encore être désactivée sans le dossier — elles forment un seul module `dossier-sante` | US-310 |
| `espaceusager` emprunte directement les cas d'utilisation de la télésurveillance et des questionnaires (`application.mesure`) | à examiner en US-104 (activation : l'espace usager exigera les deux) |
| Permissions, types de référentiels et types de paramètres par module (`permission_catalogue`, `type_referentiel`, `type_parametre`) non encore déclarés : ils n'ont pas encore de consommateur | US-105, US-203, US-204 |
| Alerte d'exploitation quand un module retiré est **activé par un tenant** (RG-103-5) : seul un avertissement au journal technique est émis | US-104 |
| Version des modules fixée à `1.0` dans `ConfigurationModules` : à rattacher à la version de livraison | US-308 |

## US-102 — Premier compte d'administration d'un tenant (incrément 1 fait, 2026-11-16)

### Constat de départ

Un établissement inscrit au registre **ne pouvait recevoir aucun compte** : `GererLesComptes.creer`
exige le rôle d'administration et crée dans l'établissement *de l'appelant*. L'exploitant n'avait
donc aucune porte, et l'écran du registre annonçait pourtant « peut désormais recevoir son premier
compte d'administration ». Il fallait une insertion en base pour démarrer un établissement.

### Fait

| Élément | Détail |
|---|---|
| Cas d'utilisation | `OuvrirUnAdministrateurDEtablissement` (rôle accordé **fixé** à l'administration, non paramétrable — RG-102-1; établissement actif exigé — RG-102-4; mot de passe provisoire, à changer à la première connexion; identifiant unique sur la plateforme; journalisé) et `ListerLesAdministrateursDUnEtablissement` (identité, état, mot de passe provisoire — aucune donnée d'activité) |
| Port | `AnnuaireDesAdministrateurs` (lecture étroite : seuls les comptes d'administration), implémenté par `DepotComptesJpa` et par le double `DepotsEnMemoire.Comptes` |
| API | `GET` / `POST /api/exploitation/etablissements/{code}/administrateurs` (réservé au super-administrateur par la configuration de sécurité, puis par le cas d'utilisation) |
| Écran | Registre des établissements : bouton « Administrateurs » par ligne (`aria-expanded`), panneau avec liste et formulaire; focus porté sur le titre du panneau puis rendu au bouton à la fermeture; formulaire absent pour un établissement suspendu, avec l'explication |
| Tests | `AdministrateursDesEtablissementsTest` (8, application); `AdministrateursDesEtablissementsSurPostgresTest` (parcours complet sur PostgreSQL : inscription → ouverture HTTP → connexion de l'administration au mot de passe à changer → création d'un compte soignant par elle; refus 403/400/404/422); e2e `tenants-et-roles.spec.ts` (ouverture, suspendu, retour du focus, axe-core sur les deux états du panneau, débordement / recouvrement / cibles aux 8 largeurs); `verifier-adresses` : aucune adresse orpheline |

### Reste à faire (incrément 2)

1. Invitation par lien à usage unique, expirant après `plateforme.duree-invitation`, avec enrôlement MFA imposé (RG-102-3) — dépend des gabarits de notification (US-209).
2. Rôle d'administration **dynamique** (`est_administration`) au lieu de `ROLE_TS_ADMINISTRATION` codé (RG-102-1, ADR-0007) — dépend de US-105 / US-106.
3. Refus de désactiver le **dernier** administrateur actif (RG-102-5) : aujourd'hui, seule l'auto-désactivation est refusée.
4. Journal plateforme visible par le tenant (RG-102-6) : l'acte est aujourd'hui journalisé sous l'établissement de l'exploitant — dépend de US-301.

### Écarts constatés en chemin

| Constat | Story |
|---|---|
| Aucune infrastructure de **tests de contrat** de port (une même suite exécutée contre le double et l'adaptateur JPA) : `AnnuaireDesAdministrateurs` est vérifié séparément des deux côtés | US-312 (suite) |
| `verifierLAccessibilite` n'active pas l'étiquette axe `wcag22aa` : les critères propres à WCAG 2.2 (ex. 2.5.8 taille des cibles) ne sont contrôlés que par `verifierLesCibles` | US-312 (suite) |

## US-101 — Registre et cycle de vie des tenants (en cours, démarrée le 2026-11-16)

### Incrément 1 — registre unique (fait)

| Élément | Détail |
|---|---|
| Agrégat unique | `domain/tenant/Etablissement` est le seul registre; `Locataire`, `DepotLocataires`, `LocataireJpa`, `DepotLocatairesJpa` supprimés (ADR-0002, amendement) |
| Connexion | `OuvrirUneSession` et `SeConnecterParFederation` lisent `DepotEtablissements` (`actif()`, `nom()`) |
| Migration | `033-registre-unique-des-etablissements.sql` : `region` ajoutée à `etablissement`, lignes manquantes recopiées depuis `locataire`, suspension reportée, `locataire` supprimée (retour arrière fourni) |
| Tests | `RegistreUniqueSurPostgresTest` (PostgreSQL réel, vrais cas d'utilisation); tests d'application convertis sur un double `DepotEtablissements`; tests de domaine propres à `Locataire` retirés, le comportement équivalent étant couvert par `EtablissementTest` |
| Couverture | Exclusion nominative `LocataireJpa` retirée de `telesoin-couverture/pom.xml` |

### Défauts réels trouvés et corrigés

| # | Défaut | Conséquence | Correction |
|---|---|---|---|
| D-5a | La suspension par le super-administrateur écrivait dans `etablissement`; la connexion lisait `locataire` | **Un établissement suspendu continuait d'ouvrir des sessions** (fin de contrat, incident de sécurité : la suspension ne protégeait rien) | Registre unique lu par la connexion. Test : `RegistreUniqueSurPostgresTest.suspenduPuisReactive` |
| D-5b | L'inscription écrivait dans `etablissement` seulement | Un établissement nouvellement inscrit **ne pouvait ouvrir aucune session** (« établissement inconnu ») | Idem. Test : `RegistreUniqueSurPostgresTest.inscritPuisConnecte` |
| D-5c | Le changelog 028 avait rempli `etablissement.nom` avec le **code** (`SQ-CN`); la première version de la fusion ne recopiait le nom que pour les établissements absents du registre | Après fusion, l'écran de connexion et le registre auraient affiché « SQ-CN » au lieu de « Santé Québec Capitale-Nationale » ; trouvé par `AuthentificationHttpTest` | La migration 033 rétablit le nom du locataire lorsque le nom du registre vaut le code, et élargit `nom` à 180 caractères (longueur du locataire). Test : `RegistreUniqueSurPostgresTest.migrationSansPerte` |

### Reste à faire (incrément 2)

1. Renommage `Etablissement` → `Tenant` (contexte `plateforme`), état par référentiel `etat-tenant`.
2. `ContratTenant` et préavis d'option; région par référentiel `region-hebergement`.
3. API `/api/plateforme/tenants` et retrait de `/api/exploitation/etablissements`; écrans SA-01/SA-02.
4. RLS PostgreSQL (ADR-0003).

## US-312 — Porte qualité à 96 % par classe (en cours, démarrée le 2026-11-16)

### Fait

| Élément | Détail |
|---|---|
| Règle par classe | `telesoin-couverture/pom.xml` : règle JaCoCo `CLASS` / `LINE` / `COVEREDRATIO` ≥ 0,96 (le rapport nomme chaque classe fautive) |
| Exclusions nominatives | Le motif `**/infrastructure/persistance/*Jpa*.class` est remplacé par la liste des **54 entités `@Entity`** nommées une à une. Le motif excluait aussi les ~30 adaptateurs `Depot*Jpa`, qui contiennent mappage et requêtes |
| Mesure honnête | Avec les adaptateurs mesurés, l'agrégé réel de départ était **94,76 %** (et non 96,55 %), avec **83 classes** sous 96 % (590 lignes) |
| Socle d'intégration | `telesoin-bootstrap/src/test/java/…/persistance/SurPostgresReel` : un conteneur PostgreSQL 16 unique pour la JVM, contexte Spring réutilisé entre classes, établissement neuf par essai (clé étrangère vers le registre) |
| Persistance rattrapée | Tests sur PostgreSQL réel : établissements (ex-locataires, US-101), provenance des questionnaires, messagerie et envois, journal, questionnaires (rédaction, publication, réponses), protocoles (tous types de règles), synthèses cliniques, rapports (scénario complet : alertes, prises en charge, notes, parc), lectures cloisonnées et retraits; clés composites (`ClesCompositesTest`) |
| Contrôleurs rattrapés | Registre des établissements (suspendre, réactiver, renommer), administration des comptes (désactiver, réactiver, réinitialiser), éditeur de protocoles (chaque type de règle par HTTP), objets connectés (contrat d'intégration, fiche de modèle, banc et simulateur en échec) |
| Adaptateurs IA rattrapés | `AssistantClaude`, `InterpreteCliniqueClaude` éprouvés contre un serveur HTTP **local** imitant l'API Messages (`ServeurAnthropicLocal`, sans réseau ni clef); `ConfigurationAideALInterpretation` |
| État au dernier passage | Agrégé **98,45 %**, **45 classes** sous 96 % (163 lignes), tous les tests verts |

### Défauts réels trouvés et corrigés par la porte

| # | Défaut | Conséquence | Correction |
|---|---|---|---|
| D-1 | `DepotCommunicationJpa.consignerEnvoi` n'écrivait jamais `occurrence_id`; `NotifierLesMesuresManquees` ne consultait jamais `occurrencesDejaRappelees`; le double en mémoire renvoyait toujours une liste vide (violation du contrat du port) | La fenêtre d'un rappel dure jusqu'à 24 h et l'ordonnanceur repasse toutes les 15 min : **le même courriel de rappel pouvait partir à chaque passage** | `EnvoiNotification` porte l'occurrence; l'adaptateur l'écrit; la requête ne retient que les envois **remis**; le cas d'utilisation saute une occurrence déjà rappelée depuis « échéance − avance »; un échec de transport reste retentable. Tests : `NotifierLesMesuresManqueesTest` (pas de doublon, nouvel essai après échec), `DepotCommunicationSurPostgresTest` |
| D-2 | `DepotRedactionQuestionnairesJpa.publier` ne recopiait pas la **condition d'affichage** des questions | Une fois publié, un questionnaire adaptatif posait toutes ses questions conditionnelles et en exigeait certaines qui ne s'appliquaient pas | La condition est recopiée à la publication. Test : `QuestionnairesSurPostgresTest.publicationAvecRegles` |
| D-3 | `NormalisateurDePhoto` vérifiait la limite de 50 millions de pixels **après** `ImageIO.read` | Une photo de profil de quelques kilo-octets déclarant des dimensions énormes (bombe de décompression) faisait allouer la mémoire avant le contrôle : déni de service possible par simple téléversement | Dimensions lues dans l'en-tête par un `ImageReader`, refus avant décodage. Tests : `NormalisateurDePhotoTest.refuseUneBombeDeDecompression`, `refuseUneImageTronquee` |

| D-4 | Aucune limite de téléversement configurée : nginx et Spring appliquaient leur défaut de **1 Mo** | Les photos de profil prises au téléphone (2 à 5 Mo, plafond applicatif 8 Mo) et les imports du registre de 1 à 4 Mo échouaient avec une erreur générique; le message applicatif n'était jamais atteint | `client_max_body_size 9m` (nginx), `spring.servlet.multipart` à 9 Mo, 413 explicite (`GestionnaireErreurs.fichierTropGros`). Tests : `PointsDEntreeSurPostgresTest.Televersements`, `GestionnaireErreursTest` |

### Branches défensives inatteignables (à trancher)

| Classe | Lignes | Pourquoi inatteignable | Options |
|---|---|---|---|
| `CalculTotpHmac` | `catch (NoSuchAlgorithmException \| InvalidKeyException)` | HMAC-SHA1 est garanti par toute JVM; une clef vide lève une autre exception avant | Exclusion nominative motivée, ou extraction d'un utilitaire HMAC paramétré par l'algorithme |
| `NormalisateurDePhoto` | échec de `ImageIO.write` en PNG / `IOException` sur un `ByteArrayOutputStream` | L'encodeur PNG est fourni par la JVM; un flux mémoire ne lève pas d'E/S | Idem |
| `FiltreIdentite` | `catch` d'un établissement invalide | Tout en-tête non vide forme un identifiant valide; les rôles inconnus sont ignorés sans exception | Retirer la garde |
| `GererMonProfil` | refus « aucune identité » | `ContexteAutorisation` refuse déjà un utilisateur absent à sa construction | Retirer la garde redondante |
| `DepotAideRessource` | mode d'emploi introuvable, vide ou illisible | Ressource embarquée dans l'archive, vérifiée au démarrage | Exclusion nominative motivée, ou chargeur injecté |
| `EmetteurJetonLiveKit` | `JOSEException` à la signature HS256 | Clé validée (≥ 32 octets) au constructeur | Exclusion nominative motivée |
| `RepondreAuQuestionnaire` | tâche « déjà ouverte » pour une suite | L'identifiant du fait inclut l'identifiant neuf de la réponse, et les codes de règle sont uniques par version | Retirer la vérification, ou la garder comme garde d'idempotence documentée |
| `RepondreAuQuestionnaire` | « aucun porteur possible » | Toute transition de suivi porte un auteur; un épisode actif a au moins une transition | Retirer ou documenter |
| `DepotRapportsJpa` | `pourcentage` quand le total vaut 0 | Une ligne d'adhésion n'existe que si au moins une occurrence la compose | Retirer la branche lors du déplacement de ce calcul vers le domaine (US-413) |

### Écarts constatés en chemin, reportés vers d'autres stories

| Constat | Story |
|---|---|
| Les versions de questionnaires (`versionEnVigueur`, `versions`) ne sont pas cloisonnées par établissement | US-207 |
| Une règle d'alerte « sur réponse » peut viser une question qui n'existe pas dans le questionnaire : elle ne se déclencherait jamais | US-207, US-208 |
| Médiane, pourcentage et repli des statuts d'adhésion vivent dans `DepotRapportsJpa` (logique hors du domaine) | US-413 |
| `DepotSynthesesJpa.statuer` lève `IllegalStateException` (non typée) | US-310 |
| Plusieurs tests d'intégration existants tournent sur **H2 en mode PostgreSQL** (ex. `CloisonnementMultiLocataireTest`), contrairement à la règle « vraies dépendances » | US-312 (suite) |
| Le moteur d'IA (`local`, `anthropic`, `ouvert`) se choisit par variable d'environnement pour toute la plateforme | US-310, US-311 |
| Le `telesoin/README.md` annonce « 94,4 % » : chiffre de l'ancienne porte UI (7 fichiers sur 46), pas du serveur | US-312 (suite) |

### Reste à faire pour clore US-312

1. Rattraper les 45 classes restantes (contrôleurs web, sécurité, temps réel, assistance locale, quelques cas d'utilisation).
2. Porte MSI : PIT sur `telesoin-infrastructure`, seuil agrégé ≥ 80 %.
3. Interface : instrumenter les écrans (Karma ou Playwright) et relever le plancher de 85 % vers 96 % par paliers.
4. Mobile : tests unitaires Jest sur `src/services`, seuil 96 % par fichier.
5. Tests d'architecture « zéro statique » (liste blanche d'énumérations, schéma sans `CHECK … IN`, interface sans `<option value=` littéral) — prévus avec US-203.
6. Migrer les tests d'intégration H2 vers le socle PostgreSQL.
7. Corriger le chiffre de couverture du `telesoin/README.md`.
