# 2. MCD — modèle conceptuel de données

> Révision 2026-11-16. Trois zones : **Plateforme** (super-admin), **Paramétrage du tenant**
> (admin du tenant), **Métier SAD** (PROPOSITION, à confirmer par le Devis).
> Règle commune : toute entité de tenant porte `tenant_id`, appliqué par RLS (ADR-0003); toute
> liste métier est une `VALEUR_REFERENTIEL` référencée par `id` (ADR-0006). Le détail des colonnes
> de paramétrage est dans [06_modele_dynamique_parametrage.md](06_modele_dynamique_parametrage.md).

## 2.1 Zone Plateforme

```mermaid
erDiagram
  TENANT ||--|{ CONTRAT_TENANT : "est lié par"
  TENANT ||--o{ TENANT_MODULE : active
  MODULE_CATALOGUE ||--o{ TENANT_MODULE : "est activé dans"
  MODULE_CATALOGUE ||--o{ MODULE_DEPENDANCE : requiert
  MODULE_CATALOGUE ||--o{ PERMISSION_CATALOGUE : declare
  MODULE_CATALOGUE ||--o{ TYPE_REFERENTIEL : declare
  MODULE_CATALOGUE ||--o{ TYPE_PARAMETRE : declare
  CONTRAT_TENANT ||--o{ BON_DE_COMMANDE : recoit
  TENANT ||--o{ LIEU_HEBERGEMENT : "est hébergé à"
  TENANT ||--o{ APPLICATION_MODELE : recoit
  MODELE_PARAMETRAGE ||--o{ APPLICATION_MODELE : "est appliqué"
  TENANT ||--o{ AUTORISATION_IA : accorde
  TENANT ||--o{ EVENEMENT_SECURITE : concerne
  TENANT ||--o{ DEMANDE_SOUTIEN : ouvre
  TENANT ||--o{ OPERATION_REVERSIBILITE : "fait l'objet de"
  SOUS_TRAITANT ||--o{ LIEU_HEBERGEMENT : exploite

  TENANT {
    uuid id PK
    string code UK "immuable"
    string nom
    uuid etat_id FK "valeur: etat-tenant"
    uuid region_hebergement_id FK "valeur plateforme"
    timestamp inscrit_a
    string inscrit_par
  }
  CONTRAT_TENANT {
    uuid id PK
    uuid tenant_id FK
    string numero_ao "XX977349-261102"
    string lot "1 ou 2"
    date debut
    date fin_initiale
    int options_restantes
    date avis_option_avant "fin - 30 j"
  }
  BON_DE_COMMANDE {
    uuid id PK
    uuid contrat_id FK
    string numero
    int licences_intervenant
    date emis_le
  }
  MODULE_CATALOGUE {
    string cle PK
    string version
    jsonb schema_configuration
    timestamp retiree_a
  }
  TENANT_MODULE {
    uuid tenant_id FK
    string module_cle FK
    boolean actif
    date effectif_du
    date effectif_au
    jsonb configuration
    string modifie_par
  }
  AUTORISATION_IA {
    uuid id PK
    uuid tenant_id FK
    string module_cle
    string finalite
    jsonb categories_donnees
    jsonb tiers_et_lieux
    date accordee_le
    date retiree_le
    string reference_ecrit
  }
```

## 2.2 Zone Paramétrage du tenant

```mermaid
erDiagram
  TYPE_REFERENTIEL ||--o{ VALEUR_REFERENTIEL : contient
  VALEUR_REFERENTIEL ||--o{ VALEUR_REFERENTIEL : "parent de"
  VALEUR_REFERENTIEL ||--|{ LIBELLE_REFERENTIEL : "se lit en"
  VALEUR_REFERENTIEL ||--o{ HISTORIQUE_REFERENTIEL : versionne
  ROLE ||--o{ ROLE_PERMISSION : regroupe
  PERMISSION_CATALOGUE ||--o{ ROLE_PERMISSION : "est accordée par"
  COMPTE ||--o{ ATTRIBUTION_ROLE : recoit
  ROLE ||--o{ ATTRIBUTION_ROLE : "est attribué"
  UNITE_ORGANISATIONNELLE ||--o{ UNITE_ORGANISATIONNELLE : contient
  UNITE_ORGANISATIONNELLE ||--o{ AFFECTATION_INTERVENANT : accueille
  COMPTE ||--o{ AFFECTATION_INTERVENANT : "est affecté"
  TYPE_PARAMETRE ||--o{ PARAMETRE_VALEUR : valorise
  FORMULAIRE_DEFINITION ||--o{ FORMULAIRE_INSTANCE : instancie
  FORMULAIRE_INSTANCE ||--o{ FORMULAIRE_REPONSE_INDEXEE : indexe
  FORMULAIRE_INSTANCE ||--o{ SIGNATURE : "est signée"
  WORKFLOW_DEFINITION ||--o{ WORKFLOW_INSTANCE : instancie
  WORKFLOW_INSTANCE ||--o{ WORKFLOW_TRANSITION : trace
  GABARIT_NOTIFICATION ||--o{ REGLE_NOTIFICATION : "est utilisé par"

  VALEUR_REFERENTIEL {
    uuid id PK
    uuid tenant_id "null = plateforme"
    string type_cle FK
    string code
    uuid parent_id FK
    int ordre
    boolean actif
    date valide_du
    date valide_au
    jsonb attributs "attributs sémantiques"
    jsonb codes_externes "iclsc, snomed, loinc"
    int version
  }
  ROLE {
    uuid id PK
    uuid tenant_id
    string code
    boolean actif
    boolean consomme_licence
    boolean est_administration
    boolean est_modele
    int version
  }
  ATTRIBUTION_ROLE {
    uuid id PK
    uuid compte_id FK
    uuid role_id FK
    uuid portee_type_id FK "valeur: type-portee"
    uuid portee_id
    date valide_du
    date valide_au
  }
  UNITE_ORGANISATIONNELLE {
    uuid id PK
    uuid tenant_id
    uuid type_id FK "valeur: type-unite (installation, territoire, équipe, point de service)"
    uuid parent_id FK
    string nom
    date valide_du
    date valide_au
  }
```

## 2.3 Zone Métier SAD (PROPOSITION)

```mermaid
erDiagram
  USAGER ||--o{ PROCHE : "a pour"
  USAGER ||--o{ MILIEU_DE_VIE : "réside en"
  USAGER ||--o{ DEMANDE_SERVICE : "fait l'objet de"
  DEMANDE_SERVICE ||--o| EPISODE_SAD : "ouvre"
  USAGER ||--o{ EPISODE_SAD : "est suivi dans"
  EPISODE_SAD ||--o{ EVALUATION : comprend
  EPISODE_SAD ||--o{ PLAN_INTERVENTION : organise
  PLAN_INTERVENTION ||--o{ OBJECTIF : fixe
  OBJECTIF ||--o{ MOYEN : "est atteint par"
  EPISODE_SAD ||--o{ VISITE : planifie
  VISITE ||--o{ AFFECTATION_VISITE : "est confiée"
  COMPTE ||--o{ AFFECTATION_VISITE : realise
  VISITE ||--o| NOTE_EVOLUTIVE : documente
  VISITE ||--o{ STATISTIQUE_INTERVENTION : produit
  EPISODE_SAD ||--o{ SERVICE_AIDE : beneficie
  EPISODE_SAD ||--o| FIN_EPISODE : "se termine par"
  EVALUATION ||--|| FORMULAIRE_INSTANCE : "est saisie dans"
  NOTE_EVOLUTIVE ||--|| FORMULAIRE_INSTANCE : "est saisie dans"
  DEMANDE_SERVICE ||--|| WORKFLOW_INSTANCE : "suit"

  USAGER {
    uuid id PK
    uuid tenant_id
    string nam "chiffré"
    string nom
    date naissance
    uuid sexe_id FK "valeur: sexe"
    uuid langue_id FK "valeur: langue"
  }
  DEMANDE_SERVICE {
    uuid id PK
    uuid tenant_id
    uuid usager_id FK
    uuid source_id FK "valeur: source-demande"
    uuid priorite_id FK "valeur: priorite (attr: delai_cible)"
    uuid programme_id FK "valeur: programme (SAPA, DP...)"
    uuid etat_id FK "valeur: etat-demande-sad"
    timestamp recue_a
  }
  EPISODE_SAD {
    uuid id PK
    uuid tenant_id
    uuid usager_id FK
    uuid equipe_id FK "unite_organisationnelle"
    uuid intervenant_pivot_id FK
    uuid etat_id FK "valeur: etat-episode"
    date debut
    date fin
  }
  VISITE {
    uuid id PK
    uuid tenant_id
    uuid episode_id FK
    uuid type_intervention_id FK "valeur (attr: code_iclsc)"
    timestamp debut_prevu
    int duree_prevue_min
    uuid recurrence_id FK
    uuid etat_id FK "valeur: etat-visite (attr: compte_comme_realisee)"
    uuid motif_annulation_id FK "valeur"
    int version "synchro hors ligne"
  }
  NOTE_EVOLUTIVE {
    uuid id PK
    uuid visite_id FK
    uuid formulaire_instance_id FK
    uuid etat_id FK "brouillon / signée / corrigée (attr)"
    timestamp verrouillee_a
  }
```

## 2.4 Zone Conformité

| Entité | Attributs | Clause |
|---|---|---|
| `EVENEMENT_AUDIT` | id, tenant_id, acteur_id, permission, action, ressource_type, ressource_id, resultat, horodatage, empreinte_precedente, empreinte | 10.12 (≥ 12 mois) |
| `EVENEMENT_SECURITE` | id, tenant_id, detecte_a, connu_a, periode_estimee, description, renseignements_visés, nb_personnes, nb_residents_quebec, mesures, etat_id, rapport_post_evenement_ref | 10.23.05 b) i-vi |
| `DEMANDE_SOUTIEN` | id, tenant_id, priorite_id (attr : `delai_reponse`, `delai_resolution`, `urgence`), ouverte_a, reponse_a, resolution_a, mode_resolution_id | 10.19 |
| `OPERATION_REVERSIBILITE` | id, tenant_id, type (`EXPORT`, `EXTRACTION_FIN`, `DESTRUCTION`), demandee_a, echeance_a, terminee_a, manifeste_ref, attestation_ref | 10.06, 10.23.06 |
| `JOURNAL_EFFACEMENT` | operation_id, date_heure, methode, donnees, support, action, operateur | Annexe 10.23.06 A (3 ans) |
| `LIEU_HEBERGEMENT` | id, tenant_id, sous_traitant_id, usage (`PRIMAIRE`, `RELEVE`, `SAUVEGARDE`, `BILLETTERIE`…), adresse, pays, approuve_le | 10.23.04 |

## 2.5 Dictionnaire de données (entités principales)

Classe : **S** renseignement de santé · **P** renseignement personnel · **C** paramétrage ·
**T** technique. Cloisonnement : **T** par tenant (RLS) · **G** plateforme.

| Entité | Clé | Unicité métier | Cloisonnement | Classe | Conservation | Suppression |
|---|---|---|---|---|---|---|
| `TENANT` | `id` uuid | `code` (immuable) | G | C | Contrat + 3 ans | Jamais; état « clôturé » |
| `CONTRAT_TENANT` | `id` | (`tenant_id`, `numero_ao`, `lot`) | G | C | Idem | Jamais |
| `MODULE_CATALOGUE` | `cle` | `cle` | G | C | Permanente | `retiree_a`, jamais supprimé |
| `TENANT_MODULE` | (`tenant_id`, `module_cle`) | idem | G | C | Permanente + historique | Désactivation datée |
| `TYPE_REFERENTIEL` | `cle` | `cle` | G | C | Permanente | `retiree_a` |
| `VALEUR_REFERENTIEL` | `id` uuid | (`tenant_id`, `type_cle`, `code`) | T | C | Durée du contrat | Désactivation si référencée |
| `ROLE` | `id` | (`tenant_id`, `code`) | T | C | Durée du contrat | Désactivation |
| `ATTRIBUTION_ROLE` | `id` | — | T | P | ≥ 12 mois après fin | Fin de validité datée |
| `COMPTE` | `identifiant` | `identifiant` | T | P | Contrat | Désactivation |
| `UNITE_ORGANISATIONNELLE` | `id` | (`tenant_id`, `type_id`, `nom`, `valide_du`) | T | C | Contrat | Fermeture datée |
| `FORMULAIRE_DEFINITION` | `id` | (`tenant_id`, `code`, `version`) | T | C | Contrat | Retrait; version publiée immuable |
| `FORMULAIRE_INSTANCE` | `id` | — | T | S | Règles de conservation de l'établissement | Destruction de fin de contrat |
| `WORKFLOW_DEFINITION` | `id` | (`tenant_id`, `code`, `version`) | T | C | Contrat | Idem formulaires |
| `USAGER` | `id` | (`tenant_id`, NAM chiffré) | T | S | Règles de l'établissement | Fusion tracée, jamais supprimé en cours de contrat |
| `DEMANDE_SERVICE` | `id` | — | T | S | Idem | Idem |
| `EPISODE_SAD` | `id` | un épisode actif par (`usager`, `programme`) — à confirmer | T | S | Idem | Idem |
| `VISITE` | `id` | — | T | S | Idem | Annulation motivée |
| `NOTE_EVOLUTIVE` | `id` | — | T | S | Idem | Correction = nouvelle version |
| `SIGNATURE` | `id` | (`instance_id`, `signataire_id`, `role_signature_id`) | T | S | Idem | Jamais |
| `EVENEMENT_AUDIT` | `id` | chaîne (`empreinte_precedente`) | T | T/S (références) | ≥ 12 mois, paramétrable | Purge au-delà de la rétention seulement |
| `EVENEMENT_SECURITE` | `id` | — | G (par tenant concerné) | T | Contrat + 3 ans | Jamais |
| `OPERATION_REVERSIBILITE` | `id` | — | G | T | Contrat + 3 ans | Jamais |
| `JOURNAL_EFFACEMENT` | (`operation_id`, horodatage) | — | G | T | **3 ans** (annexe 10.23.06 A) | Après 3 ans |

## 2.6 Cardinalités

| Relation | Cardinalité | Règle |
|---|---|---|
| Tenant — Contrat | 1 — 1..n | Un établissement membre ajouté peut ouvrir un second contrat (QM-30) |
| Tenant — Module (activation) | 1 — 0..n | Les modules socle sont toujours actifs |
| Type de référentiel — Valeur | 1 — 0..n par tenant | Une valeur référencée ne se supprime pas |
| Valeur — Valeur (parent) | 0..1 — 0..n | Hiérarchie sans cycle |
| Compte — Rôle (attribution) | 0..n — 0..n | Avec portée et dates |
| Usager — Épisode SAD | 1 — 0..n | Épisodes concurrents par programme : à confirmer |
| Demande — Épisode | 1 — 0..1 | Une demande acceptée ouvre au plus un épisode |
| Épisode — Visite | 1 — 0..n | |
| Visite — Note évolutive | 1 — 0..1 | Visite non réalisée : motif sans note |
| Note — Signature | 1 — 1..n | Cosignature selon l'attribut de la profession |
| Définition de formulaire — Instance | 1 — 0..n | L'instance garde la version utilisée |
| Définition de workflow — Instance | 1 — 0..n | Idem |
