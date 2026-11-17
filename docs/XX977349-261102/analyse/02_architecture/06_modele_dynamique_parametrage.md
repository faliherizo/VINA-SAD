# 6. Modèle dynamique de paramétrage — référence d'implémentation

> Ce document fixe les noms, contrats et règles que toutes les stories réutilisent.
> Exigences : [08_exigences_plateforme_dynamique.md](../01_analyse/08_exigences_plateforme_dynamique.md).

## 6.1 Trois niveaux de responsabilité

```mermaid
flowchart LR
  subgraph CODE[Code — capacités]
    MD[ModuleDescriptor<br/>clé, version, dépendances]
    PD[Permissions déclarées]
    TD[Types de référentiels<br/>+ schéma d'attributs]
    PA[Types de paramètres]
    MO[Moteurs : formulaire,<br/>workflow, règles, notification]
  end
  subgraph PLAT[Super-admin — plateforme]
    CAT[(module_catalogue)]
    TEN[(tenant + contrat)]
    TM[(tenant_module)]
    MOD[(modele_parametrage)]
    RP[(référentiels plateforme :<br/>régions, modèles d'appareils)]
  end
  subgraph TNT[Admin tenant — données]
    RV[(valeur_referentiel)]
    RO[(role + role_permission)]
    PV[(parametre_valeur)]
    FD[(formulaire_definition)]
    WD[(workflow_definition)]
    OR[(unite_organisationnelle)]
  end
  MD -- auto-enregistrement au démarrage --> CAT
  CAT --> TM
  TEN --> TM
  MOD -- application idempotente --> RV & RO & FD & WD
  TD --> RV
  PD --> RO
  PA --> PV
  MO --> FD & WD
```

## 6.2 Déclaration d'un module (code)

Chaque module Spring expose un bean `DescripteurDeModule` (port du domaine `plateforme`), découvert
par le registre au démarrage — ajout d'un module = ajout d'un bean, sans modifier de `switch` (OCP).

```java
public interface DescripteurDeModule {
    CleDeModule cle();                                   // ex. "sad-planification"
    VersionDeModule version();                           // semver
    Set<CleDeModule> dependances();                      // ex. {"usager", "organisation"}
    Set<DeclarationDePermission> permissions();          // ex. "visite.planifier"
    Set<DeclarationDeTypeReferentiel> typesReferentiels(); // ex. "motif-annulation-visite"
    Set<DeclarationDeParametre> parametres();            // ex. "visite.duree-defaut" (Duration, 15..240 min)
    SchemaDeConfiguration schemaConfiguration();         // JSON Schema de tenant_module.configuration
    Set<EntreeDeNavigation> navigation();                // libellé = clé i18n, chemin, permission requise
}
```

Le registre écrit (`upsert`) le contenu dans `module_catalogue`, `permission_catalogue`,
`type_referentiel`, `type_parametre`. **Aucune** de ces tables n'est saisie à la main ni alimentée par
migration : elles reflètent le code déployé. Une capacité disparue du code est marquée `retiree_a`,
jamais supprimée (l'historique y fait référence).

## 6.3 Garde unique côté serveur

Chaque cas d'utilisation déclare ce qu'il exige; la garde est appliquée dans la couche application,
avant toute lecture :

```java
contexte.exiger(Exigence.de(CleDeModule.of("sad-planification"),
                            CleDePermission.of("visite.planifier"),
                            Portee.equipe(equipeId)));
```

| Vérification | Échec | Code HTTP | Message (clé i18n) |
|---|---|---|---|
| Session valide | `NonAuthentifie` | 401 | `erreur.session-expiree` |
| Tenant actif | `TenantSuspendu` | 403 | `erreur.tenant-suspendu` |
| Module actif pour le tenant à la date du jour | `ModuleInactif` | 404 (le module n'existe pas pour ce tenant) | `erreur.module-indisponible` |
| Permission détenue via un rôle actif | `PermissionRefusee` | 403 | `erreur.permission-refusee` |
| Portée couvrant la ressource | `HorsPortee` | 403 | `erreur.hors-portee` |

Le refus est **par défaut** : un cas d'utilisation qui n'appelle pas `exiger` échoue au test d'architecture
`ToutCasDUtilisationDeclareSonExigence`.

## 6.4 Référentiels

### Tables

| Table | Colonnes principales | Propriétaire |
|---|---|---|
| `type_referentiel` | `cle` (PK, ex. `type-intervention`), `module_cle`, `portee` (`PLATEFORME`/`TENANT`), `hierarchique` bool, `parent_type_cle` (liste dépendante), `schema_attributs` jsonb, `retiree_a` | Code |
| `valeur_referentiel` | `id` uuid PK, `tenant_id` (null si plateforme), `type_cle` FK, `code` (unique par tenant+type), `parent_id` FK, `ordre`, `actif`, `valide_du`, `valide_au`, `attributs` jsonb (validé par `schema_attributs`), `codes_externes` jsonb (`{"iclsc": "…", "snomed": "…"}`), `version`, `cree_par`, `cree_a`, `modifie_par`, `modifie_a` | Admin tenant |
| `libelle_referentiel` | `valeur_id` FK, `langue` (`fr-CA`, `en-CA`), `libelle`, `libelle_court`, `description` | Admin tenant |
| `historique_referentiel` | `valeur_id`, `version`, `instantane` jsonb, `auteur`, `horodatage`, `motif` | Système |

### Règles

1. Les données métier référencent une valeur par **`id` uuid** (clé étrangère), jamais par code textuel.
2. Une valeur référencée ne se supprime pas (`ON DELETE RESTRICT`) : elle se désactive.
3. Les listes de saisie ne proposent que `actif = true` et `aujourd'hui ∈ [valide_du, valide_au]`;
   l'affichage d'une donnée historique résout toujours la valeur, même inactive.
4. Le code ne compare jamais un `code`; il lit un **attribut sémantique** déclaré dans `schema_attributs`
   (ex. `est_terminal`, `compte_comme_visite_realisee`, `requiert_cosignature`, `rang_gravite`).
5. Libellé manquant dans la langue de l'utilisateur → repli `fr-CA` (langue de la Charte).

### API

| Méthode | Chemin | Permission | Usage |
|---|---|---|---|
| GET | `/api/referentiels/{type}?actifs=true&parent={id}&q=` | Lecture implicite si le module du type est actif | Toute select box / autocomplétion |
| GET | `/api/referentiels/{type}/{id}` | idem | Résolution d'une valeur historique |
| GET | `/api/admin/referentiels` | `referentiel.administrer` | Liste des types des modules actifs |
| POST / PUT | `/api/admin/referentiels/{type}/valeurs[/{id}]` | `referentiel.administrer` | Création, modification (optimiste via `version`) |
| POST | `/api/admin/referentiels/{type}/valeurs/{id}/desactivation` | `referentiel.administrer` | Désactivation (pas de DELETE si référencée) |
| POST | `/api/admin/referentiels/{type}/import?simulation=true` | `referentiel.administrer` | Import CSV avec aperçu |
| GET | `/api/admin/referentiels/{type}/export` | `referentiel.administrer` | Export CSV |

### Composant UI unique

`<ts-selection-referentiel type="type-intervention" [parent]="…" formControlName="typeId">` —
composant Angular autonome qui appelle l'API, gère libellé `<label>` associé, état de chargement
annoncé (`aria-busy`), erreur, valeur inactive affichée « (désactivée) », autocomplétion accessible
au-delà d'un seuil de valeurs (paramètre `interface.seuil-autocompletion`). C'est le **seul** moyen
autorisé d'afficher une liste métier.

## 6.5 Rôles et permissions

| Table | Colonnes |
|---|---|
| `permission_catalogue` | `cle` PK (ex. `visite.planifier`), `module_cle`, `sensible` bool (accès santé), `retiree_a` |
| `role` | `id`, `tenant_id`, `code`, `version`, `actif`, `est_modele`, `consomme_licence`, `est_administration` |
| `libelle_role` | `role_id`, `langue`, `libelle`, `description` |
| `role_permission` | `role_id`, `permission_cle` |
| `attribution_role` | `id`, `compte_id`, `role_id`, `portee_type` (référentiel `type-portee`), `portee_id`, `valide_du`, `valide_au`, `attribue_par` |

Permissions déclarées par les **modules socle** (toujours actifs, non désactivables : `plateforme`,
`identite`, `referentiel`, `parametre`, `organisation`, `formulaire`, `workflow`, `notification`,
`audit`) :

| Module socle | Permissions |
|---|---|
| `identite` | `compte.administrer`, `role.administrer`, `role.attribuer` |
| `referentiel` | `referentiel.administrer` (la lecture est implicite si le module du type est actif) |
| `parametre` | `parametre.administrer` |
| `organisation` | `organisation.administrer`, `organisation.consulter` |
| `formulaire` | `formulaire.concevoir`, `formulaire.publier`, `formulaire.saisir` |
| `workflow` | `workflow.concevoir`, `workflow.publier` |
| `notification` | `notification.administrer` |
| `audit` | `audit.consulter`, `export.demander`, `export.recevoir` |

`est_administration = true` marque le rôle modèle attribué au premier administrateur du tenant
(US-102); `est_modele = true` marque un rôle copié depuis un modèle (US-106).

Le super-admin détient la permission plateforme `plateforme.administrer`, **hors** catalogue tenant :
aucun rôle de tenant ne peut la contenir, et elle n'ouvre aucun cas d'utilisation clinique (test
d'architecture). La licence d'intervenant est consommée par un rôle dont l'attribut
`consomme_licence = true` (remplace `Role.consommeUneLicenceDIntervenant()` codé).

## 6.6 Paramètres

| Table | Colonnes |
|---|---|
| `type_parametre` | `cle` PK, `module_cle`, `type` (`ENTIER`, `DUREE`, `BOOLEEN`, `TEXTE`, `REFERENTIEL`, `FUSEAU`), `min`, `max`, `defaut`, `type_referentiel_cle` |
| `parametre_valeur` | `tenant_id`, `cle`, `valeur` jsonb, `version`, `modifie_par`, `modifie_a` |

Résolution : valeur du tenant → valeur du modèle appliqué → défaut déclaré par le code.

## 6.7 Formulaires et workflows

| Table | Colonnes |
|---|---|
| `formulaire_definition` | `id`, `tenant_id`, `code`, `version`, `statut` (`BROUILLON`/`PUBLIE`/`RETIRE` — états **du moteur**, capacité), `schema` jsonb, `contexte_cle` (référentiel `contexte-formulaire`), `publie_par`, `publie_a` |
| `formulaire_instance` | `id`, `tenant_id`, `definition_id`, `definition_version`, `sujet_type`, `sujet_id`, `etat_id` (valeur de workflow), `reponses` jsonb, `cree_par`, `cree_a` |
| `formulaire_reponse_indexee` | `instance_id`, `champ_cle`, `valeur_referentiel_id`, `valeur_nombre`, `valeur_date`, `valeur_texte` — champs critiques typés pour recherche, indicateurs et export |
| `signature` | `id`, `instance_id`, `signataire_id`, `role_signature_id` (référentiel), `signe_a`, `empreinte` |
| `workflow_definition` | `id`, `tenant_id`, `code`, `version`, `objet_cle` (ex. `demande-sad`), `statut` moteur, `definition` jsonb (états = valeurs de référentiel, transitions, permissions, gardes, minuteries) |
| `workflow_instance` | `id`, `tenant_id`, `definition_id`, `definition_version`, `objet_id`, `etat_id`, `echeance_a` |
| `workflow_transition` | `instance_id`, `de_etat_id`, `vers_etat_id`, `par`, `a`, `motif_id` |

Les états d'un workflow sont des **valeurs de référentiel** (type déclaré par le module, ex.
`etat-demande-sad`) portant les attributs sémantiques `est_initial`, `est_terminal`, `est_actif`,
`compte_dans_liste_attente`. Le module SAD ne connaît que ces attributs.

## 6.8 Modèles (gabarits)

| Table | Colonnes |
|---|---|
| `modele_parametrage` | `id`, `code`, `version`, `description`, `contenu` jsonb (référentiels, rôles, paramètres, formulaires, workflows), `publie_a` |
| `application_modele` | `tenant_id`, `modele_id`, `modele_version`, `applique_par`, `applique_a`, `rapport` jsonb |

Application **idempotente** par `(type, code)` : une valeur déjà présente n'est pas écrasée sauf
option explicite « aligner ». Les jeux de démonstration actuels (changelogs 004, 014, 019, 020, 022,
024, 026) deviennent le modèle `demonstration`, jamais appliqué en production.

## 6.9 Tables complémentaires introduites par les fiches de stories

| Table | Rôle | Story |
|---|---|---|
| `historique_tenant_module` | Trace de chaque activation / désactivation (auteur, date d'effet, configuration) | US-104 |
| `derogation_licence` | Dépassement de plafond autorisé, motif et approbateur | US-107 |
| `consommation_licence_jour` | Instantané quotidien des licences consommées | US-107 |
| `historique_parametre` | Versions successives d'un paramètre de tenant | US-205 |
| `affectation_intervenant.fonction_id` | Fonction de l'intervenant dans l'unité (référentiel `fonction`) | US-206 |
| `envoi_notification` | Journal des envois (gabarit, destinataire résolu, canal, statut) | US-209 |

Éléments introduits par les fiches de conformité (EP-3) :
- permissions plateforme : `plateforme.detruire` (double approbation), `plateforme.soutien`, `hebergement.approuver`;
- référentiels plateforme : `jour-ferie` (calcul des jours ouvrables), `usage-hebergement`, `fournisseur-ia`, `methode-effacement`, `finalite-traitement`;
- modules socle de conformité (non désactivables) : `audit`, `reversibilite`, `securite-incidents`, `soutien`, `confidentialite`, `aide`.

Attributs sémantiques ajoutés par les fiches SAD : `profession.requiert_cosignature`,
`profession.peut_cosigner` (US-408); référentiels `mode-intervention` (US-407, US-409) et
`periode-tableau-bord` (US-413).

## 6.10 Cache et propagation

- Cache par `(tenant_id, type_cle)` côté serveur, invalidé par événement de domaine `ReferentielModifie`.
- Côté UI, cache mémoire par signal, rafraîchi à la navigation; en-tête `ETag` sur l'API.
- Côté mobile hors ligne, les référentiels nécessaires à la tournée sont inclus dans le paquet de
  synchronisation avec leur `version` (ADR-0012).
