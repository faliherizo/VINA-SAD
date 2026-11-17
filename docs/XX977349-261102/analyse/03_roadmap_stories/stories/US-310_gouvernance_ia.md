# US-310 — Gouverner l'IA : module désactivé par défaut et registre d'autorisation

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `ia-assistance` (activable, **inactif par défaut**) |
| Force | SOURCE — Contrat 10.26.02 à 10.26.05 (10.26.01 incohérent, voir §10), 10.23.04, 10.23.03 d) iii) |
| Priorité | P0 |
| Release | R1 |
| Dépend de | US-104 |
| ADR | [ADR-0016](../../05_gouvernance/adr/ADR-0016-ia-desactivee-par-defaut.md) |
| Maquette | SA-07 |
| Écarts couverts | G-46 |

## 1. Récit

**En tant que** super-administrateur,
**je veux** que toute fonction d'intelligence artificielle soit un module inactif par défaut, activable pour un tenant seulement après enregistrement de l'autorisation écrite de l'établissement (finalité, données, tiers, lieux),
**afin de** respecter l'autorisation préalable du Contrat et de pouvoir la restreindre ou la retirer à tout moment.

## 2. Analyse

**Clauses.** 10.26.02 : demande d'autorisation détaillée — a) nature et finalités; b) types de données
(renseignements personnels, de santé, confidentiels); c) mesures de sécurité, gouvernance, transparence;
d) identité de tout fournisseur, sous-contractant ou **service infonuagique tiers**; e) **lieu d'hébergement
ou de traitement**. 10.26.03 : droit de refuser, **retirer**, restreindre ou conditionner. 10.26.04 :
usage conforme à l'autorisation; documenter et tenir à jour la description des systèmes d'IA (finalité,
sources); **validation par une personne compétente** de toute sortie avant intégration. 10.26.05 : le
fournisseur reste responsable des résultats. 10.23.04 : renseignements de santé hébergés au Canada,
aucune communication hors Canada sans autorisation. 10.23.03 d) iii) : seuls des produits technologiques
**autorisés par l'organisme**.

**État actuel** (`gitnexus query "consentement aide automatisée interprétation"`, `… "assistant conversationnel"`) :
- `domain/interpretation/InterpreteClinique`, `SyntheseClinique`, `RevueProfessionnelle`, `ConsentementALAideAutomatisee` — aide à l'interprétation avec **revue professionnelle** (bon point : 10.26.04 e).
- `domain/assistance/AssistantConversationnel`, `application/assistance/PoserUneQuestion`, `infrastructure/web/AssistantController` — assistant du domicile.
- Adaptateurs : `infrastructure/interpretation/InterpreteCliniqueClaude`, `infrastructure/assistance/AssistantClaude` (**API Anthropic distante**, `com.anthropic.*`), `AssistantOuvert` (protocole ouvert : OpenAI, Azure OpenAI région canadienne, Mistral, modèle local), `AssistantLocal`, `InterpreteCliniqueLocal`.
- `telesoin-bootstrap/src/main/resources/application.yml` : `interpretation.redacteur` et `assistant.moteur` valent `local` par défaut; le choix d'un moteur distant se fait par **variable d'environnement pour toute la plateforme**.

**Écarts.**
1. Le choix du moteur est **global** (variable de déploiement), pas par tenant : impossible d'autoriser l'IA pour GASPESIE et pas pour BSL.
2. Aucune trace de l'autorisation écrite (10.26.02) ni de son retrait.
3. Le moteur `anthropic` traite des renseignements de santé par un service dont le lieu de traitement n'est pas démontré au Canada : **interdit sans autorisation** (10.23.04) — doit être bloqué tant qu'une autorisation ne nomme pas ce tiers et ce lieu.
4. Pas d'inventaire documenté des systèmes d'IA (10.26.04 c).

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-310-1 | Les capacités IA (assistant, aide à l'interprétation, guide ouvert) sont regroupées dans le module `ia-assistance`, **inactif** à l'inscription de tout tenant. | 10.26 |
| RG-310-2 | L'activation exige une `AUTORISATION_IA` active couvrant : finalité, catégories de données, mesures, tiers (référentiel plateforme `fournisseur-ia`), lieu de traitement (référentiel `region-hebergement`), référence de l'écrit signé. | 10.26.02 a)-e) |
| RG-310-3 | Le moteur utilisé par un tenant est une **configuration du module** (schéma validé), choisi parmi les moteurs que l'autorisation couvre; plus de choix global par variable d'environnement (les secrets restent au coffre). | 10.26.04 a) |
| RG-310-4 | Un moteur dont le lieu de traitement est hors Canada ne peut être configuré que si l'autorisation l'indique explicitement (10.23.04, art. 70.1 A-2.1, art. 78 R-22.1). | 10.23.04 |
| RG-310-5 | Le retrait ou la restriction d'une autorisation désactive le module (ou le moteur) **immédiatement**; les synthèses déjà produites restent consultables avec leur mention d'origine. | 10.26.03 |
| RG-310-6 | Toute sortie d'IA porte la mention du moteur et de la consigne, et n'entre au dossier qu'après **revue professionnelle** (acquis `RevueProfessionnelle` généralisé à l'assistant quand il produit un contenu versé au dossier). | 10.26.04 e) |
| RG-310-7 | Fiche descriptive par système d'IA (finalité, sources, modèle, version de consigne, tiers, lieu) tenue à jour et exportable sur demande. | 10.26.04 c) |
| RG-310-8 | Aucune donnée d'un tenant ne sert à entraîner un modèle; l'option est refusée par schéma de configuration. | 10.26.04 b) d) |

## 4. Données

`AUTORISATION_IA` (MCD) : `id`, `tenant_id`, `module_cle`, `capacites` (assistant, interprétation, guide),
`finalite`, `categories_donnees`, `mesures`, `tiers_et_lieux` (fournisseur_id, region_id), `accordee_le`,
`restreinte_le`, `retiree_le`, `reference_ecrit`, `conditions`. `fiche_systeme_ia` (module_cle,
capacite, modele, consigne_version, sources, mis_a_jour_le).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/exploitation/tenants/{id}/autorisations-ia` | `plateforme.administrer` | plateforme | `RubriqueAutorisationManquante`, `LieuHorsCanadaNonAutorise` |
| POST | `/api/exploitation/tenants/{id}/autorisations-ia/{a}/retrait` | `plateforme.administrer` | plateforme | `DejaRetiree` |
| PUT | `/api/exploitation/tenants/{id}/modules/ia-assistance` (activation + moteur) | `plateforme.administrer` | plateforme | `AutorisationIaAbsente`, `MoteurNonCouvert` |
| GET | `/api/admin/ia/fiches` | `ia.consulter-fiches` | `ia-assistance` | `ModuleInactif` |
| POST | `/api/assistant/questions`, `/api/interpretation/…` (existants) | inchangées | `ia-assistance` | **nouvelle** : `ModuleInactif` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Établissement | Événement début (message) | Autorisation écrite reçue | — | Écrit | — | 2 |
| 2 | Super-admin | Tâche utilisateur | Saisir l'autorisation (5 rubriques 10.26.02) | SA-07 | Autorisation | `plateforme.administrer` | 3 |
| 3 | Système | Tâche règle métier | Vérifier rubriques et lieu (Canada ou autorisé) | — | — | — | 4 / 2 |
| 4 | Super-admin | Tâche utilisateur | Activer le module et choisir le moteur couvert | SA-02 | `tenant_module` | idem | 5 |
| 5 | Intervenant | Tâche utilisateur | Demander une synthèse | Dossier | — | `interpretation.produire` | 6 |
| 6 | Système | Tâche service | Produire la synthèse (moteur configuré), mention d'origine | — | Synthèse | — | 7 |
| 7 | Professionnel | Tâche utilisateur | Revue : accepter / corriger / rejeter | Dossier | `RevueProfessionnelle` | `interpretation.statuer` | 8 |
| 8 | Établissement | Événement intermédiaire (message) | Retrait ou restriction de l'autorisation | — | — | — | 9 |
| 9 | Système | Tâche service | Désactiver module/moteur immédiatement, journaliser | — | — | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Inactif par défaut
  Quand le super-admin inscrit le tenant "GASPESIE"
  Alors le module "ia-assistance" est inactif et POST /api/assistant/questions renvoie 404 "module indisponible"

Scénario: Activation impossible sans autorisation
  Quand le super-admin active "ia-assistance" pour BSL sans autorisation enregistrée
  Alors le refus indique "Enregistrez d'abord l'autorisation écrite de l'établissement (Contrat 10.26)"

Scénario: Lieu hors Canada bloqué
  Étant donné une autorisation de BSL qui ne couvre que la région "Canada — Québec"
  Quand le super-admin choisit le moteur "anthropic"
  Alors le refus indique que le lieu de traitement n'est pas couvert par l'autorisation

Scénario: Retrait immédiat
  Quand l'autorisation de BSL est retirée
  Alors la prochaine demande de synthèse est refusée et les synthèses existantes restent lisibles avec leur mention

Scénario: Accessibilité SA-07
  Alors les 5 rubriques ont des libellés explicites et les erreurs disent quoi compléter
```

## 8. Tests

- Domaine : règles d'autorisation (rubriques, lieux, retrait), choix du moteur.
- Tests de contrat des ports `InterpreteClinique` et `AssistantConversationnel` exécutés contre **chaque** adaptateur (local, Claude, ouvert) — LSP, erreurs comprises (`InterpretationIndisponible`, `AssistanceIndisponible`).
- Architecture : aucun adaptateur distant n'est instancié sans configuration de module du tenant.
- Intégration : bascule de moteur par tenant sans redémarrage.

## 9. Impact gitnexus

| Commande | Résultat (2026-11-16) |
|---|---|
| `gitnexus query "consentement aide automatisée interprétation"` | `PoserUneQuestion`, `ConsentementALAideAutomatisee`, `AccesAuDossier`, `GardesDeLAideALInterpretationTest`, `AssistantClaude` |
| `gitnexus query "assistant conversationnel question usage"` | `PoserUneQuestion`, `AssistantConversationnel`, `AssistantController` |
| À exécuter | `gitnexus impact AssistantConversationnel`, `gitnexus impact InterpreteClinique`, `gitnexus context AssistantClaude`, `gitnexus context InterpreteCliniqueClaude` |

## 10. Risques et questions ouvertes

- **Incohérence I-01** : 10.26.01 « Autorisation préalable requise » contient le texte TGV; la règle d'autorisation n'est énoncée qu'implicitement par 10.26.02-05 (Q-P0-09).
- Q 56-58 : l'organisme souhaite-t-il l'IA ? Si non, le module reste inactif et son coût n'entre pas au prix.
- L'existence de ces fonctions doit être déclarée dans la soumission (transparence), même inactives.
