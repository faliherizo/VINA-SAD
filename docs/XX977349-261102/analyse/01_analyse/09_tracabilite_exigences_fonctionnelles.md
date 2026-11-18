# 9. Traçabilité des exigences fonctionnelles — état de la solution

> Établie le 2026-11-17, re-validée le même jour contre les PDF de l'appel d'offres, sur la branche `develop`, à partir du **code**, non des intentions : chaque
> statut cite la preuve (point d'entrée, cas d'utilisation, écran) et le test bout en bout qui la
> vérifie. Source des exigences : [03_exigences_fonctionnelles.md](03_exigences_fonctionnelles.md).
>
> Les tests bout en bout sont dans `telesoin-ui/e2e/exigences/`, un fichier par famille, avec leurs
> données dans `telesoin-ui/e2e/exigences/donnees/*.json`. Une exigence **manquante** a son test
> marqué `fixme` : il documente le critère d'acceptation et échouera le jour où l'on retirera la
> marque sans avoir livré la fonction.

## Légende

| Statut | Signification |
|---|---|
| ✅ Implémentée | Fonction livrée, vérifiée par un test bout en bout |
| 🟡 Partielle | Une part livrée et testée; le reste est nommé, avec sa story |
| ❌ Manquante | Aucune fonction livrée; story planifiée |
| ⚪ Hors logiciel | Engagement de service ou de processus (formation, soutien) : prouvé par un livrable, non par du code |

## Synthèse

| Famille | Total | ✅ | 🟡 | ❌ | ⚪ |
|---|---:|---:|---:|---:|---:|
| SOURCE (FONC-S) | 16 | 11 | 3 | 0 | 2 |
| MANDAT (DYN) | 9 | 5 | 4 | 0 | 0 |
| PROPOSITION SAD (FONC-P) | 14 | 3 | 5 | 6 | 0 |
| Transversales (FONC-T) | 7 | 3 | 4 | 0 | 0 |
| **Total** | **46** | **22** | **16** | **6** | **2** |

**Lecture honnête** : la solution actuelle couvre bien la **télésurveillance** (mesures, protocoles,
alertes, questionnaires, messagerie, dossier de santé) et le **socle multi-établissement**. Elle ne
couvre pas encore le cœur **SAD** (demande, évaluation, plan, planification, terrain, I-CLSC) ni la
**plateforme dynamique** (référentiels, rôles, paramètres, formulaires, workflows), qui forment
l'essentiel des stories restantes de la [roadmap](../03_roadmap_stories/01_roadmap.md). Les
exigences PROPOSITION restent à confirmer par le Devis, non reçu.

## 3.1 SOURCE

| ID | Exigence | Statut | Preuve dans le code | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| FONC-S01 | Licence multi-établissement | ✅ | Registre unique `GererLesEtablissements`; cloisonnement de chaque lecture (`exigerMemeEtablissement`); postes `GET /api/utilisation/licences`; plafond par bon de commande appliqué à l'ouverture des comptes (DYN-01) | — | `source.spec.ts` › S01 | US-101 |
| FONC-S02 | Journalisation (date, auteur, ≥ 12 mois, accès de l'organisme) | ✅ | `@Journalise` + `AspectJournalisation` (auteur, établissement, acte, horodatage, issue); journal détaillé `GET /api/utilisation/journal`; **chaînage SHA-256 par établissement** (ADR-0013, Liquibase 041) et vérification `GET /api/utilisation/journal/integrite` qui situe la première rupture; ajout seul imposé par déclencheur PostgreSQL; **export CSV** `GET /api/utilisation/journal/export` (10.12.02, journalisé); **journal plateforme** : les actes de l'exploitation versés au journal de l'établissement visé (DYN-SA-09); aucune purge — conservation au-delà de 12 mois (2026-11-17) | Ancrage de l'empreinte de tête hors plateforme (affichée, à noter); rétention paramétrable et purge tracée; actes du cycle de vie des établissements à verser au journal plateforme | `source.spec.ts` › S02, `journal-inalterable.spec.ts` | US-301 |
| FONC-S03 | Accès libre aux données, format exploitable | ✅ | Export **complet** de l'établissement (`GET /api/administration/donnees/export`, permission `plateforme.donnees.exporter`, modèle Administration) : archive ZIP, un CSV UTF-8 par table, identités comprises, dictionnaire et manifeste; périmètre lu dans le catalogue PostgreSQL, toute table non classée fait refuser l'export; secrets d'authentification exclus avec motif; acte `EXPORTER_LES_DONNEES`; cloisonnement prouvé (`DonneesDeLEtablissementSurPostgresTest`); écran `/donnees` (2026-11-17) | Chiffrement de l'archive; essai de réimport dans une base vide; JSON Lines de l'ADR-0014 | `export-des-donnees.spec.ts` | US-303 |
| FONC-S04 | Transmission sur demande, format structuré | ✅ | Registre des demandes de l'organisme (objet, réception, délai fixé par l'organisme), situation et jours restants; la remise (paquet, date, SHA-256) s'inscrit par l'export qui y répond, une seule fois; saisie par l'administration de l'établissement (Liquibase 045, 2026-11-17) | Vue du registre par l'exploitation; rappel à l'approche de l'échéance | `export-des-donnees.spec.ts` | US-303 |
| FONC-S05 | Extraction de fin de contrat (≤ 30 j) | ✅ | Échéance fixée à l'engagement de la clôture : 30 jours suivant l'expiration du contrat (Contrat 10.06), jours restants et dépassement; paquet de réversibilité produit par l'exploitation (même format que l'export complet, manifeste SHA-256); remise consignée, empreinte reprise du paquet; accusé de réception de l'organisme sur une page publique, par l'empreinte SHA-256 de l'archive reçue (l'établissement en clôture n'ouvre plus de session); clôture définitive refusée sans remise (Liquibase 049, 2026-11-17) | Chiffrement de l'archive et canal de remise intégré; rappel avant l'échéance; stratégie de sortie du Devis (10.05) non consultable | `fin-de-contrat.spec.ts`; `FinDeContratSurPostgresTest` | US-304 |
| FONC-S06 | Destruction sur instruction, reddition | 🟡 | Instruction de destruction consignée (qui pour l'organisme, portée, échéance); exécution par l'exploitation : suppression SQL transactionnelle cloisonnée, vérifiée par recomptage et empreinte SHA-256 par table, annulée en entier s'il reste une ligne; journal d'effacement en ajout seul conservé au moins 3 ans (annexe A); compte rendu PDF consultable par l'établissement (Liquibase 051, 2026-11-17) | Sauvegardes, WAL et répliques; réécriture des supports (NIST 800-88); invalidation des sessions ouvertes; rendu de compte automatisé | `destruction.spec.ts`; `DestructionSurPostgresTest` | US-305 |
| FONC-S07 | Destruction de fin de contrat, attestation ≤ 60 j | 🟡 | Destruction de fin de contrat d'un établissement clôturé, échéance fin du contrat + 60 jours (10.23.06 b) iv)); levée encadrée des verrous en ajout seul (journal, registre de sécurité, cycles de vie) vérifiée par la base elle-même; attestation annexe C en PDF fidèle à ce qui a été fait — elle déclare « NON effectué » pour la réécriture des supports et liste ce qui n'est pas couvert (Liquibase 051, 052, 2026-11-17) | Effacement cryptographique et destruction des clés (ADR-0015); sauvegardes et WAL; infrastructure et préproduction; signature effective par la personne autorisée | `destruction.spec.ts`; `DestructionSurPostgresTest` | US-305 |
| FONC-S08 | Événements de sécurité | ✅ | Registre en ajout seul par établissement (Liquibase 046, déclencheur refusant UPDATE et DELETE) : signalement aux rubriques i à vi de 10.23.05 b), compléments au fil de l'eau, mesures datées et comptes rendus, preuves, observations de l'organisme, rapport post-événement (c); délai prise de connaissance → signalement mesuré, non-signalés mis en évidence; détection (refus répétés, verrouillages, trames d'appareils inconnus) sous seuils paramétrés, qualifiée par une personne; écrans exploitation et établissement (2026-11-17) | Envoi actif du signalement hors plateforme (l'organisme le lit à l'écran); trames d'appareils jamais appariés non attribuées; ADR de la détection | `evenements-de-securite.spec.ts`; `EvenementsDeSecuriteSurPostgresTest` | US-306 |
| FONC-S09 | Soutien technique priorisé | ⚪ | — | Processus de soutien, outil de billetterie | — | US-307 |
| FONC-S10 | Documentation d'utilisateur | ✅ | Mode d'emploi découpé par module (`aide/modules/*.json` : écrans, parcours par métier, dépannage des questions courantes — 0.01.08 b)), servi selon les modules actifs et les écrans ouverts (`GET /api/aide`, `ModeDEmploiSurPostgresTest`); aide contextuelle depuis chaque écran web; aide dans l'application mobile (onglet Compte); guide du formateur généré du même contenu (`docs/documentation-utilisateur/guide-du-formateur.md`, 0.01.08 a)) et vérifié; la construction échoue si un écran de la navigation n'a pas sa section (2026-11-17) | Remise formelle au déploiement (10.15), livrable de service; pas d'export PDF du guide | `documentation.spec.ts`; `ModeDEmploiCouvreLaNavigationTest` | US-309 |
| FONC-S11 | Formation | ⚪ | — | Plan et matériel de formation | — | US-309 |
| FONC-S12 | Mises à jour sans retrait de fonction | ✅ | Version servie par l'API depuis la construction (build-info, commit git), notes de livraison tirées de l'historique git et vérifiées contre lui (`NotesDeLivraisonFidelesALHistoriqueTest`); inventaire de référence `fonctions-offertes.txt` (modules, écrans, adresses HTTP) : tout retrait fait échouer la construction sans décision consignée (`FonctionsOffertesArchitectureTest`, premier usage : retrait des anciennes adresses des tâches, décision DYN-08); écran « Nouveautés », version dans Mon compte mobile (2026-11-17) | Version de l'application mobile elle-même; canaux STOMP et routes hors plan de navigation hors inventaire; notes non consultables sur mobile | `nouveautes.spec.ts` | US-308 |
| FONC-S13 | Gouvernance de l'IA | 🟡 | **Registre des autorisations écrites** par établissement (10.26.02 a-e, conditions; restriction et retrait datés, en ajout seul — Liquibase 042), tenu par l'exploitation et consultable par l'établissement (`/gouvernance-ia`); activation d'`ia-assistance` **refusée sans autorisation en vigueur**, retrait ou expiration → module non offert; **registre des usages** décrit depuis les systèmes en service (10.26.04 c); validation humaine des synthèses (`StatuerUneSynthese`) (2026-11-17, agent) | Aide à l'interprétation (module `dossier-sante`) non soumise à l'autorisation (séparation US-310); établissements actifs avant le registre maintenus et signalés « actif sans autorisation enregistrée » jusqu'à inscription; bouton de l'assistant mobile non masqué (refus serveur) | `source.spec.ts` › S13, `gouvernance-ia.spec.ts` | US-310 |
| FONC-S14 | Interface en français | ✅ | Interface et messages d'erreur en français; libellés de modules traduits (`i18n/libelles.properties`) | — | `source.spec.ts` › S14 | Transverse |
| FONC-S15 | Minimisation, pseudonymisation | ✅ | Jeu d'évaluation pseudonymisé (`Pseudonyme`, `JeuDeDonnees`); consentements par usage | — | `source.spec.ts` › S15 | US-302 |
| FONC-S16 | Ajout d'établissements en cours de contrat | ✅ | Inscription au registre et premier administrateur (US-101, US-102) | — | `source.spec.ts` › S16 | US-101 |

## 3.2 MANDAT

| ID | Exigence | Statut | Preuve | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| DYN-01 | Espace super-administrateur | ✅ | Inscrire (ou en préparation), mettre en service, suspendre, réactiver, **engager la clôture, clôturer** (cycle de vie `EtatDuTenant`, Liquibase 040); premier administrateur (US-102); **contrat** : lot, dates, options d'un an, région d'hébergement choisie parmi les régions canadiennes autorisées (Contrat 10.23.04), **plafond de licences** avec seuil d'alerte, refus d'ouvrir ou de réactiver un compte au-delà (Contrat 9.04) (2026-11-17) | — (l'extraction et la destruction déclenchées par la clôture relèvent de FONC-S05 à S07) | `mandat.spec.ts` › DYN-01 | US-101, US-102, US-107 |
| DYN-02 | Catalogue et activation par tenant | ✅ | `/exploitation/modules` : version, dépendances, **permissions, référentiels, réglages** de chaque module (DYN-SA-04); activation datée par établissement, garde unique; **réglages validés par le schéma que le module déclare** (`SchemaDeConfiguration`, `ConfigurerUnModule`, `PUT …/modules/{cle}/configuration`, formulaire généré) (DYN-SA-05, 2026-11-17) | — (la lecture des réglages par les cas d'utilisation relève de DYN-05) | `mandat.spec.ts` › DYN-02 | US-103, US-104 |
| DYN-03 | Référentiels gérés par le tenant | 🟡 | Moteur livré (2026-11-17) : types déclarés par les modules (`TypeDeReferentiel`, attributs sémantiques, listes dépendantes, semence), valeurs par établissement (fr obligatoire, en facultatif, ordre, code externe), écran `/referentiels`, API `/api/referentiels/{type}` et `/api/administration/referentiels`, composant `ts-selection-referentiel`; **type d'intervention migré** (les notes référencent la valeur par identifiant, clé étrangère sans cascade) | 20 énumérations métier restent à migrer (liste-cliquet) ; import et export CSV (DYN-TA-01) | `mandat.spec.ts` › DYN-03 | US-201–203 |
| DYN-04 | Rôles dynamiques | ✅ | Toutes les vérifications par rôle codé des cas d'utilisation d'établissement (100) décident désormais par permission (`exigerPermission`), avec équivalence exacte aux rôles de départ vérifiée par le cliquet `PermissionsDesModelesTest` (plafond ramené à 0); 24 permissions déclarées par leur module; adresses ouvertes aux rôles personnalisés là où le cas d'utilisation décide; rôles personnalisés composés, attribués, désactivés (2026-11-17) | 23 vérifications qui qualifient la personne par rapport au dossier (usager lui-même, proche, milieu de vie) et `AccesAuDossier` restent par rôle, une permission ne pouvant dire « mon propre dossier »; rôles de départ non modifiables par choix | `permissions.spec.ts`; `PermissionsDynamiquesSurPostgresTest`; `RolesSurPostgresTest` | US-204 |
| DYN-05 | Paramètres typés par tenant | 🟡 | Paramètres déclarés par les modules (type, bornes, défaut — `avecParametres`), fixés par l'administration de l'établissement avec une **date d'effet** jamais rétroactive, historique en ajout seul (`ParametresDuModule`, Liquibase 039), écran `/parametres`; **consommés** : longueur minimale des mots de passe (plancher 12, `PolitiqueDesMotsDePasse`) et période par défaut du journal (2026-11-17) Fuseau horaire de l'établissement en paramètre typé (région IANA), lu par les dates d'effet et par le journal (2026-11-17). | Numérotation : aucun numéro existant ni aucune source de l'AO ne la fonde; activation des modules, fin de contrat et attestation encore au fuseau de la plateforme | `mandat.spec.ts` › DYN-05 | US-205 |
| DYN-06 | Modèles de tenant | ✅ | L'exploitation capture le paramétrage d'un établissement pilote — valeurs de référentiels, rôles personnalisés, paramètres fixés, **formulaires** (dernière version publiée, avec destination et provenance, appliqués en brouillon, sans le droit d'usage) et **cycles de vie** configurés (publiés après validation du moteur) — et l'applique à un autre : idempotent par type et code, sans écrasement sauf « aligner », refus motivés au rapport conservé; **modèle choisi à l'inscription** d'un établissement (2026-11-17) | Refus d'un modèle de démonstration en production : aucune donnée ne distingue aujourd'hui démonstration et production; listes dépendantes refusées par modèle | `mandat.spec.ts` › DYN-06; `modeles-complets.spec.ts`; `ModelesSurPostgresTest` | US-106 |
| DYN-07 | Formulaires dynamiques versionnés | ✅ | Un même moteur sert l'usager et l'intervenant : le pilotage conçoit sans programmation (types, conditions d'affichage, **questions dont les options sont copiées d'un référentiel**), **destine** le formulaire à l'usager ou à l'intervenant, publie une version immuable; l'intervenant remplit une évaluation au dossier (`RemplirUnFormulaire`, permission `questionnaires.formulaires.remplir`), la fiche référence et se relit avec **sa** version; destination contrôlée au serveur dans les deux sens; versions publiées **cloisonnées par établissement** (défaut corrigé, Liquibase 044); rendu générique web (`ts-formulaire-dynamique`) et mobile (types alignés sur le serveur) (2026-11-17) | Limites assumées : types de champ du moteur (oui/non, échelle, choix unique, nombre, texte) — ni date ni choix multiple; formulaires absents des modèles de paramétrage (DYN-06) | `mandat.spec.ts` › DYN-07 (×2); `FormulairesSurPostgresTest`; `QuestionnairesSurPostgresTest` › cloisonnement | US-207 |
| DYN-08 | Workflows configurables | 🟡 | Machine à états déclarative interne (ADR-0011) : l'établissement compose et publie des versions immuables du cycle de vie (états à nature sémantique, état initial, transitions réservées chacune à une permission, motif exigé ou non), validées à la publication (état initial de la bonne nature, au moins un état terminal, aucun état inatteignable, aucune sortie d'un état terminal, permissions déclarées); versions en ajout seul (Liquibase 048, déclencheurs); **appliquée aux tâches** : une tâche retient sa version, la file n'offre que les transitions permises à la personne, l'action décide par la permission configurée; cycle par défaut identique à l'ancien cycle codé; écran `/cycles-de-vie` (2026-11-17) | Autres objets (épisodes, notes, demandes SAD — après le Devis); minuteries et gardes déclaratives; historique des transitions (le motif d'une étape intermédiaire n'est conservé qu'au journal d'acte, sans texte); évaluateur mobile | `mandat.spec.ts` › DYN-08 (×2); `CyclesDeVieSurPostgresTest`; `DefinitionDeCycleDeVieTest` | US-208 |
| DYN-09 | Navigation calculée par le serveur | 🟡 | Navigation calculée par le serveur : écrans des modules actifs (incr. 1), puis 26 écrans web décidés par permission, leurs adresses décidant dans le cas d'utilisation, de sorte qu'un rôle personnalisé voie ceux de ses permissions; menu et gardes du web suivent la navigation servie; onglets mobiles filtrés par la navigation servie (2026-11-17) | `/utilisation` (permission d'un autre module), `/rapports`, `/console-objets` encore par rôle; onglets mobiles par qualité de la personne, non par permission | `NavigationParPermissionTest`; `EcransParPermissionTest`; `permissions.spec.ts` | US-105 |

## 3.3 PROPOSITION SAD (à confirmer par le Devis)

| ID | Capacité | Statut | Preuve | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| FONC-P01 | Demande de services, triage | ❌ | — | Tout | fixme | US-401 |
| FONC-P02 | Identification de l'usager, proches, milieu de vie | 🟡 | Registre des usagers (NAM validé, recherche); espaces proche et milieu de vie | Rapprochement de doublons, index patient | `sad.spec.ts` › P02 | US-402 |
| FONC-P03 | Évaluations standardisées | ❌ | — | OEMC / ISO-SMAF | fixme | US-403 |
| FONC-P04 | Plan d'intervention / PSI | ❌ | — | Tout | fixme | US-404 |
| FONC-P05 | Planification des visites | ❌ | — | Tout | fixme | US-405 |
| FONC-P06 | Terrain hors ligne | ❌ | — (l'application mobile est celle de l'usager) | Tout | fixme | US-406, US-407 |
| FONC-P07 | Notes évolutives, correction tracée | 🟡 | `DocumenterUneIntervention` : note non modifiable, correction ajoutée et liée (AD-24) | Signature, cosignature, verrouillage | `sad.spec.ts` › P07 | US-408 |
| FONC-P08 | Statistiques I-CLSC | ❌ | — | Tout | fixme | US-409 |
| FONC-P09 | Services d'aide, équipements | 🟡 | Parc d'appareils (cycle logistique) | Services d'aide, EÉSAD, fournitures | `sad.spec.ts` › P09 | US-410 |
| FONC-P10 | Fin d'épisode, transfert | 🟡 | Clôture d'épisode de suivi (`GererEpisodeSuivi`) | Transfert inter-équipe | `sad.spec.ts` › P10 | US-411 |
| FONC-P11 | Messagerie, notifications | ✅ | Messagerie et temps réel, rappels réglables | — | `sad.spec.ts` › P11 | US-412 |
| FONC-P12 | Tableaux de bord | 🟡 | File d'alertes, cohorte, rapports, volumétrie | Indicateurs SAD (attente, délais, visites) | `sad.spec.ts` › P12 | US-413 |
| FONC-P13 | Télésurveillance | ✅ | Ingestion, protocoles, alertes, questionnaires, objets connectés | — | `sad.spec.ts` › P13 | Existant |
| FONC-P14 | Assistance IA, désactivée par défaut | ✅ | Moteur `local` par défaut; module désactivable; consentement; activation conditionnée à l'autorisation écrite de l'organisme (FONC-S13) | — | `sad.spec.ts` › P14 | US-310 |

## 3.4 Transversales

| ID | Règle | Statut | Preuve | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| FONC-T01 | Autorisation serveur : permission + tenant + module + portée | 🟡 | Permission + établissement + module, partout; portée d'un rôle personnalisé (établissement ou équipe, Liquibase 053) appliquée au traitement d'une alerte, à la file d'alertes et ses indicateurs, à la cohorte, à la file des tâches et ses compteurs, au dossier de télésuivi et aux alertes d'un usager, par une clause de requête (la pagination et les totaux ne comptent que ce qui s'ouvre); un usager sans équipe responsable est fermé à un rôle d'équipe (2026-11-17) | Portée sur les autres lectures du dossier (santé, chronologie, notes, messagerie, interprétations); territoire (aucune donnée); relation de soins | `permissions.spec.ts`; `PermissionsDynamiquesSurPostgresTest`; `PorteeDesListesTest` | US-204 |
| FONC-T02 | Auteur, horodatage, provenance, historique; pas de suppression | 🟡 | Auteur et horodatage sur les faits cliniques et le journal (provenance plateforme); notes corrigées par ajout; journal en ajout seul (déclencheur); **`AucuneSuppressionPhysiqueArchitectureTest`** : aucune suppression physique hors liste blanche motivée et non clinique, requêtes `delete` nommées, `orphanRemoval` énumérés (2026-11-17) | Transitions d'alerte et de suivi, éléments de synthèse réécrits à chaque enregistrement (`orphanRemoval`) : à convertir en ajout seul | `transverses.spec.ts` › T02 | US-301 |
| FONC-T03 | Aucune liste métier en dur | 🟡 | `ListesMetierArchitectureTest` : chaque énumération du domaine est classée (technique, cycle de vie, à migrer) et la liste « à migrer » a un plafond qui ne fait que baisser (20); la liste « Nature » d'une note vient du référentiel | 20 énumérations à migrer (US-203), dont `Role` (US-204); cycles de vie (US-208) | `transverses.spec.ts` › T03 | US-201–203 |
| FONC-T04 | Valeur utilisée désactivée, non supprimée | ✅ | Référentiels : aucune opération ni adresse de suppression, désactivation et réactivation, valeur désactivée toujours résolue à l'affichage; la base refuse la suppression d'une valeur référencée (clé étrangère, éprouvé sur PostgreSQL); organisation : équipes désactivées | — | `transverses.spec.ts` › T04 | US-202 |
| FONC-T05 | Configuration publiée versionnée et immuable | ✅ | Protocoles, questionnaires, formulaires et cycles de vie en versions immuables qu'une donnée référence; rôles (composition, libellé, portée, activation) et réglages de modules publiés en versions signées, immuables, en ajout seul, avec attributions de rôles inscrites (Liquibase 057, déclencheurs; levée encadrée à la destruction de fin de contrat); historique à `/roles` et au dialogue de réglages (2026-11-17) | Rôles de départ attribués à l'écran des comptes non inscrits au registre des mouvements | `configuration-versionnee.spec.ts`; `ConfigurationVersionneeSurPostgresTest` | US-207 |
| FONC-T06 | Module désactivé : API refusées, écrans masqués, données conservées | 🟡 | API refusées en 404 `erreur.module-indisponible`, données conservées (US-104); **écrans retirés du menu web et des onglets mobiles**, adresse directe refusée avec sa raison (`gardeEcranOuvert`) (US-105, 2026-11-17) | Sous-parties d'écran d'un autre module (ex. assistant IA dans la messagerie, panneau de dossier de santé dans la fiche d'un usager) | `transverses.spec.ts` › T06 | US-105 |
| FONC-T07 | Export structuré, dictionnaire, manifeste, empreintes | ✅ | `manifeste.json` (paquet, établissement, date, auteur, version du schéma, conventions; lignes, octets et SHA-256 par fichier); dictionnaire JSON et CSV tiré des commentaires PostgreSQL (045, 047), complétude vérifiée en CI; empreintes recalculées par l'essai PostgreSQL; preuve du paquet conservée en ajout seul (2026-11-17) | Pièces jointes hors base (aucune à ce jour) | `export-des-donnees.spec.ts`; `transverses.spec.ts` › T07 | US-303 |

## Re-validation contre les pièces de l'appel d'offres (2026-11-17)

Chaque exigence SOURCE a été relue contre le texte des trois PDF reçus (`Contrat`, `Régie`,
`Formulaire de soumission` — XX977349-261102); chaque exigence ✅ a été relue contre le code.

### Constats sur les pièces

| # | Constat | Pièce | Incidence |
|---|---|---|---|
| R-1 | Le **Devis** (annexe 0.01.07) reste un renvoi vers un « fichier séparé » non fourni; la Grille des exigences de conformité et le Bordereau de prix (Formulaire, annexes 7.00 et 2.00) sont vides | Contrat p. 50 · Formulaire p. 9, 19 | Les FONC-P restent des **propositions**; aucune n'est déclarée conforme au sens de la Grille |
| R-2 | Les citations des FONC-S sont exactes : 10.06 (30 j), 10.09, 10.12.01-02 (date, auteur, ≥ 12 mois, accès sur demande), 10.23.03 a) et d) vi), 10.23.05 b) (6 rubriques), 10.23.06 a)-b) et annexe A (NIST 800-88, journaux d'effacement 3 ans / 10 jours ouvrables), 13.03 d), 16.00 | Contrat | Aucune correction de texte |
| R-3 | 10.23.03 d) **v)** : l'organisme peut effectuer « toute vérification ou toute enquête » | Contrat p. 33 | Renforce FONC-S02 : le journal doit être consultable par l'organisme **sans intervention du fournisseur** — c'est ce que livre la consultation du journal; l'export du journal reste à faire (US-301) |
| R-4 | 10.23.04 : hébergement **au Canada**, relève et sauvegardes comprises; 10.27 : certification **TGV** | Contrat p. 33, 39 · Régie 1.06.02, 1.06.21 | Exigences non fonctionnelles, tenues dans [04](04_exigences_non_fonctionnelles.md) et [02](02_exigences_soumissionnaire.md); conséquence fonctionnelle : la **région d'hébergement** de chaque tenant (manque de DYN-01) |
| R-5 | Annexe A : deux établissements participants, **Gaspésie (lot 1)** et **Bas-Saint-Laurent (lot 2)** | Contrat p. 49 | Le **lot** fait partie du contrat d'un tenant (manque de DYN-01, US-101 incr. 2) |
| R-6 | Régie 1.13.03 b)-c) : essais et **démonstration de conformité** sur convocation de 2 jours | Régie p. 28 | Chaque exigence livrée doit être démontrable sur données de démonstration : c'est le rôle des tests `e2e/exigences` |
| R-7 | Contrat 9.04 : licences par **bon de commande** | Contrat p. 19 | Plafonds de licences par tenant (DYN-SA-08, US-107) : non couvert, rattaché à FONC-S01 dans la planification |

### Exigences ✅ relues contre le code

| ID | Verdict | Motif |
|---|---|---|
| FONC-S01 | ✅ maintenue | Registre unique, cloisonnement par établissement vérifié sur PostgreSQL, décompte des postes. Les plafonds par bon de commande (R-7) sont un complément de gestion, planifié |
| FONC-S14 | ✅ maintenue | Interface web, application mobile (`fr.json`, écrans) et messages d'erreur en français |
| FONC-S15 | ✅ maintenue | Jeu d'évaluation pseudonymisé; consentement par usage |
| FONC-S16 | ✅ maintenue | Inscription d'un établissement et de son premier administrateur |
| DYN-02 | **🟡 rétrogradée** | Ses propres critères (DYN-SA-04, DYN-SA-05) exigent une configuration validée par schéma et l'affichage des permissions et référentiels de chaque module : non livrés |
| FONC-P11 | ✅ maintenue | Messagerie, temps réel, rappels |
| FONC-P13 | ✅ maintenue | Ingestion, protocoles, alertes, questionnaires, objets connectés |
| FONC-P14 | ✅ maintenue | Un établissement **nouvellement inscrit** n'a que les modules socle : l'assistance IA y est inactive tant qu'on ne l'active pas. Les établissements existants la gardent (continuité, migration 035). L'autorisation écrite 10.26 relève de FONC-S13 |

La planification des 37 exigences non conformes (🟡 et ❌), répartie entre interface web, application
mobile et serveur, est dans
[04_planification_exigences_non_conformes.md](../03_roadmap_stories/04_planification_exigences_non_conformes.md).

## Ce qui est ajouté dans ce changement

| Exigence | Ajout |
|---|---|
| FONC-S13 | Registre des autorisations écrites d'utilisation de l'IA, garde de l'activation et de l'usage, registre des usages; aucune autorisation fabriquée pour les établissements déjà actifs, signalés comme tels |
| FONC-S02, FONC-T02 | Journal scellé par chaînage d'empreintes, vérifiable, exportable en CSV, en ajout seul imposé par la base; actes de l'exploitation versés au journal de l'établissement visé; test d'absence de suppression physique |
| DYN-06 | Modèles de paramétrage : le paramétrage d'un établissement pilote se capture et se propage aux suivants, sans défaire leurs choix | ✅ | L'exploitation capture le paramétrage d'un établissement pilote — valeurs de référentiels, rôles personnalisés, paramètres fixés, **formulaires** (dernière version publiée, avec destination et provenance, appliqués en brouillon, sans le droit d'usage) et **cycles de vie** configurés (publiés après validation du moteur) — et l'applique à un autre : idempotent par type et code, sans écrasement sauf « aligner », refus motivés au rapport conservé; **modèle choisi à l'inscription** d'un établissement (2026-11-17) | Refus d'un modèle de démonstration en production : aucune donnée ne distingue aujourd'hui démonstration et production; listes dépendantes refusées par modèle | `mandat.spec.ts` › DYN-06; `modeles-complets.spec.ts`; `ModelesSurPostgresTest` | Modèles de paramétrage : le paramétrage d'un établissement pilote se capture et se propage aux suivants, sans défaire leurs choix |
| DYN-01 | Cycle de vie complet du tenant jusqu'à la clôture ; contrat (lot, durée, options, région au Canada) ; plafond de licences avec alerte, appliqué à l'ouverture des comptes |
| DYN-05 | Paramètres de l'établissement datés et historisés ; la politique des mots de passe et la période du journal sont désormais propres à chaque établissement |
| DYN-04, FONC-T01 | Rôles composés de permissions et attribués aux comptes ; décision par permission résolue à chaque requête, à comportement constant (équivalence vérifiée par test) ; les fonctions migrées s'ouvrent à un rôle personnalisé sans le rôle codé |
| DYN-03, FONC-T03, FONC-T04 | Référentiels administrés par l'établissement (ajout, renommage, ordre, désactivation, libellés fr/en, listes dépendantes) ; type d'intervention migré de l'énumération vers le référentiel ; liste-cliquet des énumérations restantes |
| DYN-02 | Réglages de module par établissement, validés par le schéma que le module déclare (formulaire généré, refus expliqué); le catalogue montre les permissions et référentiels de chaque module |
| DYN-09, FONC-T06 | Navigation calculée par le serveur selon les modules actifs : un module désactivé disparaît du menu web et des onglets de l'application mobile; son adresse directe ramène à l'accueil avec « Fonction non offerte à votre établissement » |
| FONC-S02 | Consultation du **journal détaillé** par l'administration de l'établissement : qui, quand, quel acte, sur quel dossier, réussi ou refusé, filtrable par période et paginé — l'organisme peut désormais « démontrer date et auteur » sans demande au fournisseur |

Les exigences ❌ relèvent de stories entières (référentiels, rôles, formulaires, workflows, cœur
SAD); elles sont traitées dans l'ordre de la roadmap, une à une, et cette matrice est mise à jour à
chaque livraison.
