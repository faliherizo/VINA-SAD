# Analyse d'écarts — solution actuelle `telesoin` vs AO XX977349-261102 et mandat « tout dynamique »

> Date : 2026-11-16 · Périmètre analysé : `telesoin/` (API Java 475 classes, UI Angular 102 fichiers TS,
> mobile Expo, 32 changelogs Liquibase).
> Cible : exigences des fichiers [03](../01_analyse/03_exigences_fonctionnelles.md),
> [04](../01_analyse/04_exigences_non_fonctionnelles.md) et [08](../01_analyse/08_exigences_plateforme_dynamique.md).

## 1. Méthode — gitnexus d'abord

Le dépôt `telesoin` n'est pas un dépôt git; il a été indexé le 2026-11-16 par :

```bash
cd telesoin && gitnexus analyze --skip-git --skip-agents-md .
# 23 721 nœuds · 69 041 relations · 856 communautés · 1 538 flux
```

| Question | Commande | Résultat |
|---|---|---|
| Existe-t-il un flux d'activation de module par établissement? | `gitnexus query "activer module par établissement"` | **Aucun** flux pertinent (seul résultat : `MesEquipes → Equipe`) |
| Rayon d'impact de l'agrégat `Etablissement` (registre) | `gitnexus impact Etablissement -f …/tenant/Etablissement.java` | 17 symboles, 5 directs, 5 flux, risque **CRITICAL** |
| Rayon d'impact de l'agrégat `Locataire` (identité) | `gitnexus impact Locataire -f …/identite/Locataire.java` | 12 symboles, 5 directs, 2 modules, risque MEDIUM |
| Qui appelle la gestion du registre? | `gitnexus context GererLesEtablissements` | `ConfigurationCasDUtilisation`, `GardesDeRoleTest`, tests du cas |

Bruit constaté : l'index contient le bundle compilé `telesoin-mobile/dist-web/` (symboles `e`, `f`,
`n` dans les résultats); l'exclure (`.gitnexusignore` ou suppression du répertoire généré) avant la
prochaine indexation. Agrégats à fort rayon d'impact relevés pendant l'analyse des stories SAD :
`EpisodeSuivi` (37 symboles, CRITICAL), `Usager` (27, HIGH), `Tache` (20, CRITICAL), `TransitionSuivi`
(15, CRITICAL), `NoteIntervention` (10, HIGH) — les agrégats SAD sont créés à côté plutôt qu'en les étendant.

Limite constatée : les **énumérations Java** ne sont pas résolues par l'index (`impact` renvoie
`UNKNOWN`). Leur usage a donc été mesuré par recherche textuelle (tableau §3.2), conformément à
l'ordre de recours (gitnexus puis Grep sur les fichiers identifiés). Avant chaque story, l'équipe
exécute `gitnexus impact <symbole>` sur les symboles listés dans la story, et `gitnexus detect-changes`
avant chaque intégration.

## 2. Ce que la solution actuelle fait déjà bien (actifs réutilisables)

| Actif | Où | Réutilisation |
|---|---|---|
| Architecture hexagonale (domain / application / infrastructure / bootstrap) | `telesoin-api/*` | Base de tous les nouveaux modules |
| Cloisonnement par établissement, tenant issu de la **session** (en-têtes interdits hors dév.) | `infrastructure/securite`, README | Conservé; ajouter RLS (ADR-0003) |
| Rôle `ROLE_TS_SUPER_ADMIN` sans accès santé; registre des établissements (inscrire, suspendre, réactiver, premier compte admin) | `domain/partage/Role.java`, `application/tenant/GererLesEtablissements.java` | Point de départ de l'espace super-admin |
| Comptes, MFA TOTP, questions de récupération, décompte de licences | `domain/identite/*` | Conservé |
| Organisation : équipes, territoires, points de service | `domain/organisation/*` | À généraliser (hiérarchie datée) |
| Questionnaires **versionnés** avec questions, choix, règles sur réponse | `domain/questionnaire/*`, changelogs 010, 016, 030 | Embryon du moteur de formulaires (US-207) |
| Épisodes de suivi avec transitions | `domain/suivi/*` | Embryon de workflow (US-208) |
| Journal d'utilisation, extraction pseudonymisée d'évaluation | `domain/journal`, `domain/evaluation` | Base de US-301 et US-302 |
| Dossier de santé (allergies, médication, problèmes, consultations, signes vitaux) | `domain/sante/*` | Module `dossier-sante` |
| Télésurveillance complète (objets, protocoles, alertes, parc) | `domain/mesure, protocole, alerte, parc, objetconnecte` | Module `telesurveillance` |
| Porte qualité : 786 essais serveur, 553 E2E dont WCAG et 4 largeurs | README | Étendre aux nouveaux écrans |

## 3. Écarts

### 3.1 Tenants et super-administration

| ID | Exigence | État actuel | Écart | Story |
|---|---|---|---|---|
| G-01 | Un seul agrégat tenant | **Deux** agrégats : `domain/tenant/Etablissement` (record, registre) et `domain/identite/Locataire` (classe mutable, `region` texte libre) — deux dépôts `DepotEtablissements` / `DepotLocataires` | Duplication de la notion de tenant; deux sources de vérité pour « actif/suspendu » | US-101 |
| G-02 | Cycle de vie complet du tenant (préparation, actif, suspendu, clôture, clôturé) | `actif` booléen | Pas d'état « en clôture » pilotant export (30 j) et destruction (60 j) | US-101, US-304, US-305 |
| G-03 | Contrat du tenant (lot, durée, options, bons de commande, plafond de licences) | Absent | Aucun lien tenant ↔ contrat | US-101, US-107 |
| G-04 | Région d'hébergement contrôlée (Canada) | `Locataire.region` : chaîne libre | Doit être un référentiel plateforme + attestation | US-101, US-311 |
| G-05 | Catalogue de modules déclaré par le code | **Absent** (gitnexus : aucun flux) | À créer | US-103 |
| G-06 | Activation / désactivation de module par tenant | **Absente** — l'accès dépend du seul rôle | À créer, avec dépendances et garde serveur | US-104 |
| G-07 | Navigation calculée par le serveur | `telesoin-ui/src/app/noyau/plan-de-navigation.ts` : `PLAN_DE_NAVIGATION` constant, rôles recopiés du serveur (« la liste reproduit celle qu'applique le serveur ») | Double source de vérité; ignore les modules | US-105 |
| G-08 | Modèles de paramétrage appliqués à l'ouverture d'un tenant | Données de référence et de démonstration insérées **par migration Liquibase** (`003-donnees-reference.sql` : règles d'alerte, questionnaires; `004`, `014`, `019`, `020`, `022`, `024`, `026`) | Tout nouveau tenant hérite du même contenu figé, ou rien; démonstration mêlée au schéma | US-106 |

### 3.2 Listes statiques, lookups, select box

**Constat : 52 énumérations (dont `ActeJournalise`) dans le code serveur, dont ~35 métier.** Mesure des fichiers de
production qui les référencent (API / UI) :

| Énumération | Fichiers API | Fichiers UI | Nature | Cible |
|---|---:|---:|---|---|
| `Role` | 63 | 8 | Habilitation | Rôles dynamiques + permissions (US-204) |
| `Parametre` (+ `Unite`, codes LOINC en dur) | 45 | 7 | Référentiel clinique | Référentiel `parametre-clinique` avec codification (US-203) |
| `NiveauAlerte` | 18 | 7 | Référentiel + sémantique (gravité) | Référentiel, attribut `rang_gravite` |
| `EtatSuivi` | 15 | 2 | Cycle de vie | Workflow versionné (US-208) |
| `FamilleAppareil`, `EtatAppareil` | 12 / 8 | 2 / 2 | Référentiel / cycle de vie | Référentiel / workflow |
| `ModeCollecte` | 11 | 0 | Référentiel | Référentiel |
| `EtatAlerte`, `Disposition`, `EtatTache`, `OrigineTache` | 7-8 | 1-3 | Cycle de vie / référentiel | Workflow / référentiel |
| `CanalCommunication`, `TypeRapport`, `TypeBeneficiaire`, `Licence`, `TypeQuestion` | 6-8 | 0-3 | Référentiel | Référentiel (`TypeQuestion` = capacité du moteur de formulaire, reste en code) |
| `Profession` (libellés en dur, `estSoignante()` codé) | 6 | 0 (+ mobile `contrats.ts`, impact gitnexus 20 symboles) | Référentiel | Référentiel `profession`, attribut `est_soignante` |
| `TypeIntervention` | 5 | 0 | Référentiel | Référentiel `type-intervention`, attributs `code_iclsc`, `compte_comme_visite` |
| `CategorieAllergie`, `Criticite`, `VoieDAdministration`, `VoieDeTemperature`, `SourceDeLaMedication`, `TypeDeConsultation`, `NiveauDUrgence`, `StatutProbleme`, `StatutAllergie`, `StatutConsultation`, `SystemeDeCodage` | 3-5 | 0 | Référentiels cliniques | Référentiels du module `dossier-sante` |
| `ActeJournalise` (51 actes, libellés en dur) | — | — | Catalogue d'actions d'audit | Actions déclarées par les modules (comme les permissions), libellés i18n (US-301) |
| `ProtocoleTransport`, `FormatMessage`, `DecodeurZclIasZone`, `SecondFacteur`, `ModeleAppareil`* | — | — | **Technique** | Restent en code (liste blanche ArchUnit). *`ModeleAppareil` : la liste des modèles commerciaux devient un référentiel plateforme, le décodeur reste en code. |

| ID | Constat UI | Fichier | Story |
|---|---|---|---|
| G-10 | 20 `<option value="…">` littéraux (catégories d'allergie, criticité, source de médication, voies de température, SNOMED CT, régimes de licence) | `fonctionnalites/dossier-sante/dossier-sante.ts` (l. 171-764), `fonctionnalites/questionnaires/questionnaires.ts` (l. 235-237) | US-203 |
| G-11 | Tableaux constants de valeurs métier | `FAMILLES` (`parc/service-parc.ts:274`), `PARAMETRES`, `NIVEAUX`, `TYPES_DE_REGLE` (`protocoles/service-protocoles.ts:265-285`), `ETATS_TACHE` (`taches/service-taches.ts:200`), `FUSEAUX` (`rappels/reglage-rappels.ts:6`), `PERIODES` (`rapports/service-rapports.ts:100`) | US-203, US-205 |
| G-12 | Rôles accordables et connus en dur dans l'UI | `ROLES_ACCORDABLES` (`administration/administration.ts:15`), `ROLES_CONNUS` (`noyau/session.ts:272`), type `Role` (`noyau/contexte-utilisateur.ts:4`) | US-204 |
| G-13 | Pas d'écran « Référentiels » dans l'espace admin du tenant | `fonctionnalites/administration` ne gère que les comptes | US-202 |
| G-14 | Libellés métier portés par le code Java (`Profession("Infirmière ou infirmier")`) | `domain/profil/Profession.java`, `domain/intervention/TypeIntervention.java` | US-203 |
| G-15 | Contraintes SQL : codes métier en `varchar` sans clé étrangère | changelogs 001-032 (aucune table de référentiel) | US-203 |

### 3.3 Paramètres, formulaires, workflows

| ID | Exigence | État actuel | Écart | Story |
|---|---|---|---|---|
| G-20 | Paramètres typés par tenant | Ponctuels : `reglage_rappels` (avance/grâce, `CHECK BETWEEN 1 AND 1440`), seuils de protocole | Pas de registre générique de paramètres | US-205 |
| G-21 | Formulaires dynamiques pour évaluations SAD, notes, demandes | Questionnaires versionnés orientés usager | Généraliser : sections, conditions, champs liés à des référentiels, signature, contexte (demande, visite, plan) | US-207 |
| G-22 | Workflows configurables | Transitions codées (`TransitionSuivi`, `EtatTache`, `EtatAlerte`) | Moteur d'états versionné par tenant | US-208 |
| G-23 | Notifications configurables | Notifications et rappels codés | Gabarits et règles d'envoi par tenant | US-209 |
| G-24 | Organisation hiérarchique datée | `Equipe`, `Territoire`, `PointDeService` à plat | Installations, hiérarchie, validité | US-206 |

### 3.4 Fonctions SAD (à confirmer par le Devis)

| ID | Capacité | État actuel | Écart | Story |
|---|---|---|---|---|
| G-30 | Demande de services, triage, liste d'attente | Inscription d'un usager au télésuivi (`RapprochementUsager`, `SourceUsager`) | Pas de demande SAD ni triage | US-401 |
| G-31 | Évaluation standardisée (OEMC/SMAF) | Questionnaires génériques | Pas d'outil d'évaluation, ni signature | US-403 |
| G-32 | PI / PII / PSI | Absent | À créer | US-404 |
| G-33 | Agenda, planification des visites, tournées | `PlanificationMesure` (mesures attendues) uniquement | Aucune planification d'intervenants | US-405 |
| G-34 | Application terrain hors ligne pour l'intervenant | Mobile Expo **pour l'usager** (file d'envoi hors connexion `telesoin-mobile/src/services/file-envoi.ts`, stockée **en clair** dans `AsyncStorage`) | Pas d'application intervenant; le patron de file est réutilisable mais le stockage doit être **chiffré** (dossiers de plusieurs usagers sur l'appareil de l'intervenant) | US-406, US-407, ADR-0012 |
| G-35 | Notes signées, cosignature, verrouillage | `NoteIntervention` sans signature | À créer | US-408 |
| G-36 | Statistiques I-CLSC | Absent | Interface à confirmer | US-409 |
| G-37 | Fin d'épisode, transfert | Fermeture de suivi | Motifs dynamiques, transfert inter-équipe | US-411 |

### 3.5 Conformité contractuelle

| ID | Exigence contractuelle | État actuel | Écart | Story |
|---|---|---|---|---|
| G-40 | Journaux ≥ 12 mois, date + auteur, accès organisme (10.12) | `journal` d'utilisation (`ActeJournalise` enum) | Rétention paramétrable non garantie, pas d'accès « organisme », pas d'inaltérabilité démontrée | US-301 |
| G-41 | Export libre et sans frais (10.09, 10.23.03 d vi) | Extraction **pseudonymisée** d'évaluation seulement | Pas d'export complet par tenant avec dictionnaire | US-303 |
| G-42 | Extraction de fin de contrat ≤ 30 j (10.06) | Absent | Paquet de réversibilité | US-304 |
| G-43 | Destruction NIST 800-88 + attestation ≤ 60 j + journaux 3 ans | Suspension seulement (« Suspendre, non supprimer ») | Processus de destruction pilotée | US-305 |
| G-44 | Registre des événements de sécurité (10.23.05) | Absent | À créer | US-306 |
| G-45 | Soutien P1-P4 et mesure des délais (10.19) | Absent | Portail / intégration billetterie hébergée au Canada | US-307 |
| G-46 | IA sous autorisation préalable (10.26) | `AssistantConversationnel`, `InterpreteClinique`, consentement d'aide automatisée **déjà en code**. Moteur choisi **pour toute la plateforme** par variable d'environnement (`TELESOIN_ASSISTANT_MOTEUR`, `application.yml` l. 83-91) : `local` par défaut, mais `anthropic` (`infrastructure/assistance/AssistantClaude.java`, `infrastructure/interpretation/InterpreteCliniqueClaude.java`) ou `ouvert` transmettent hors du parc | Choix du moteur **par tenant**, subordonné au module `ia-assistance` (désactivé par défaut) et à une autorisation écrite précisant fournisseur et lieu de traitement | US-310 |
| G-47 | Hébergement Canada et registre des sous-traitants | Docker Compose local; pas de registre. Un moteur IA distant configuré au niveau plateforme enverrait des renseignements de santé **hors Canada** sans autorisation (10.23.04) | Registre hébergeurs/sous-traitants (dont fournisseurs d'IA et leur région), attestation; refus de démarrer un moteur distant non inscrit au registre | US-311, US-310 |
| G-48 | Interface et documentation en français (10.03) | Interface française | Conforme; garder l'i18n pour l'anglais facultatif | — |

### 3.6 Qualité (CLAUDE.md)

| ID | Règle | État | Écart | Action |
|---|---|---|---|---|
| G-50 | Couverture ≥ 96 % globale **et par classe** | Serveur : porte JaCoCo agrégée **déjà à 96,5 % lignes / 94 % branches, domaine 100 %** (`telesoin-api/telesoin-couverture/pom.xml`). Le « 94,4 % » du `telesoin/README.md` désigne l'ancienne porte **UI**, qui ne mesurait que 7 fichiers sur 46 (`telesoin-ui/outils/verifier-couverture-ui.mjs`) | Aucune règle **par classe**; exclusion par motif `*Jpa*` au lieu d'une liste nominative; UI plafonnée à 85 %, écrans non instrumentés; mobile sans test unitaire | US-312 |
| G-51 | MSI ≥ 80 % global, ≥ 90 % domaine (PIT) | PIT sur le domaine (90 %) et l'application (96 %) | Pas de PIT sur l'infrastructure ni d'équivalent Stryker côté UI | US-312 |
| G-52 | Tests d'architecture des règles « zéro statique » | Absents | ArchUnit + test de schéma + test UI sans `<option` littéral | US-203 |

## 4. Synthèse chiffrée

| Domaine | Écarts | Bloquants pour l'AO | Bloquants pour le mandat « tout dynamique » |
|---|---:|---:|---:|
| Tenants / super-admin / modules | 8 | 1 (G-03 contrat/licences) | 6 |
| Référentiels et listes | 6 + 35 enums | 0 | 6 |
| Paramétrage (formulaires, workflows…) | 5 | 0 | 5 |
| SAD | 8 | Selon Devis | 0 |
| Conformité contractuelle | 9 | 7 | 0 |
| Qualité | 3 | 0 | 1 |

Ordre de traitement retenu dans la [roadmap](../03_roadmap_stories/01_roadmap.md) : socle dynamique
(tenants, modules, référentiels, rôles) **avant** les fonctions SAD, parce que chaque fonction SAD
consomme des référentiels et des permissions — la construire avant le socle reviendrait à recréer des
énumérations qu'il faudrait ensuite migrer.
