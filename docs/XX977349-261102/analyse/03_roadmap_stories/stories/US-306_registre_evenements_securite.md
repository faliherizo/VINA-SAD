# US-306 — Tenir le registre des événements de sécurité et le signalement immédiat

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `securite-incidents` (socle) — espace super-admin + vue tenant |
| Force | SOURCE — Contrat 0.01.12, 10.23.05 a) b) c), 10.23.03 d) iv), 10.23.07 c) |
| Priorité | P0 |
| Release | R2 |
| Dépend de | US-301 |
| ADR | — |
| Maquette | CO-03 |
| Écarts couverts | G-44 |

## 1. Récit

**En tant que** responsable de la sécurité de l'information du fournisseur,
**je veux** enregistrer chaque événement de sécurité, le signaler immédiatement à l'établissement concerné avec les renseignements exigés, puis suivre l'enquête jusqu'au rapport post-événement,
**afin de** respecter le processus contractuel et de conserver les preuves.

## 2. Analyse

**Clauses.** 0.01.12 : Événement de Sécurité = atteinte présente ou **appréhendée** à la confidentialité,
l'intégrité ou la disponibilité d'un renseignement, incluant tout incident de confidentialité (A-2.1, R-22.1).
10.23.05 a) : processus de détection et d'intervention; documenter les mesures; rendre compte; **collecter et
préserver les éléments de preuve**; procédure transmise sur demande. b) : signalement **immédiat**, de
manière sécuritaire, avec : i) renseignements visés; ii) circonstances et cause; iii) date ou période;
iv) date de prise de connaissance; v) nombre de personnes concernées **et nombre résidant au Québec**;
vi) mesures prises ou envisagées et leur date — complété au fil de l'enquête. c) : enquête et **rapport
post-événement** (causes, actions, mesures préventives).

**État actuel.** Aucune classe ni table d'incident (`gitnexus query "incident sécurité signalement"` sans
flux pertinent; Grep `EvenementSecurite|Incident` sans résultat en production). Le responsable sécurité est
une obligation à J+10 de l'adjudication (10.23.02 c).

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-306-1 | Un événement peut être réel ou **appréhendé**; il est rattaché à un ou plusieurs tenants (ou à la plateforme). | 0.01.12 |
| RG-306-2 | Le signalement initial part dès la qualification minimale; les six rubriques b) i-vi sont des champs du registre, une rubrique inconnue exige la **raison** de l'impossibilité (i) ou une **approximation** (iii, v). | 10.23.05 b) |
| RG-306-3 | « Immédiatement » n'étant pas chiffré, l'objectif interne est un paramètre plateforme `incident.delai-signalement-cible` (défaut 1 h), mesuré et rapporté; l'objectif ne remplace pas l'obligation. | 10.23.05 b), Q 32 |
| RG-306-4 | Le signalement est transmis par canal sécurisé (portail authentifié + avis aux contacts sécurité du tenant), jamais de détail en clair par courriel. | 10.23.05 b) « de manière sécuritaire » |
| RG-306-5 | Chaque complément est versionné (historique des rubriques), horodaté, signé par son auteur. | 10.23.05 b) |
| RG-306-6 | Les preuves (extraits de journaux, captures) sont gelées : empreinte SHA-256, stockage immuable, chaîne de possession. | 10.23.05 a) iii) |
| RG-306-7 | Le rapport post-événement (causes, actions, mesures préventives) est obligatoire pour clore. | 10.23.05 c) |
| RG-306-8 | Le cycle de vie (détecté → qualifié → signalé → en enquête → rapport remis → clos) est un workflow configurable (US-208); la catégorie, la gravité et le type d'atteinte sont des référentiels plateforme. | Mandat DYN |
| RG-306-9 | Le tenant voit **ses** événements et peut demander un suivi; il ne voit jamais ceux d'un autre tenant. | 10.23.05 a), RLS |

## 4. Données

`EVENEMENT_SECURITE` (MCD) : `id`, `tenant_id[]`, `nature` (réel/appréhendé), `detecte_a`, `connu_a`,
`periode_estimee`, `description_circonstances`, `cause`, `renseignements_vises` / `raison_inconnue`,
`nb_personnes`, `nb_residents_quebec`, `estimation` bool, `mesures` (liste datée), `etat_id`,
`signale_a`, `rapport_post_evenement_ref`. `PREUVE_INCIDENT` (empreinte, emplacement immuable, collectee_par).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/exploitation/incidents` | `securite.incident.declarer` | plateforme | `RubriqueIncomplete` (raison/approximation absente) |
| POST | `/api/exploitation/incidents/{id}/signalement` | `securite.incident.declarer` | plateforme | `ContactSecuriteAbsent` |
| POST | `/api/exploitation/incidents/{id}/complements` | `securite.incident.declarer` | plateforme | `ConflitDeVersion` |
| POST | `/api/exploitation/incidents/{id}/preuves` | `securite.incident.declarer` | plateforme | `PreuveDejaGelee` |
| POST | `/api/exploitation/incidents/{id}/rapport` | `securite.incident.declarer` | plateforme | `RapportIncomplet` |
| GET | `/api/securite/incidents` (vue tenant) | `securite.incident.consulter` | `securite-incidents` | `PermissionRefusee` |
| POST | `/api/securite/incidents/{id}/demandes-suivi` | `securite.incident.consulter` | `securite-incidents` | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Supervision | Événement début (signal) | Alerte détectée ou signalement reçu | — | — | — | 2 |
| 2 | Responsable sécurité | Tâche utilisateur | Créer l'événement, qualifier (réel/appréhendé), rattacher les tenants | CO-03 | Registre | `securite.incident.declarer` | 3 |
| 3 | Système | Tâche service | Geler les premières preuves | — | Preuves | — | 4 |
| 4 | Responsable sécurité | Tâche d'envoi | Signalement initial sécurisé (rubriques i-vi disponibles) | CO-03 | Avis | idem | 5 |
| 5 | Système | Événement minuterie (limite) | Délai cible `delai-signalement-cible` dépassé → escalade direction | — | — | — | 4 |
| 6 | Établissement | Tâche utilisateur | Recevoir, donner instructions | CO-03 | Instructions | `securite.incident.consulter` | 7 |
| 7 | Responsable sécurité | Sous-processus | Enquêter, confiner, atténuer; compléments versionnés | CO-03 | Mesures | idem | 8 |
| 8 | Responsable sécurité | Tâche d'envoi | Rapport post-événement | CO-03 | Rapport | idem | 9 |
| 9 | Établissement | Passerelle XOR | Suivi demandé ? | CO-03 | — | — | 7 / 10 |
| 10 | Responsable sécurité | Événement fin | Clore, archiver preuves | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Rubrique inconnue justifiée
  Quand le responsable signale sans renseignements visés connus et sans raison
  Alors le signalement est refusé avec "Indiquez pourquoi les renseignements visés ne sont pas connus"

Scénario: Nombre de résidents du Québec obligatoire ou estimé
  Alors le formulaire exige le nombre de personnes et le nombre de résidents du Québec, ou leur approximation cochée

Scénario: Cloisonnement
  Étant donné un événement rattaché à GASPESIE seulement
  Quand un utilisateur de BSL liste les événements
  Alors il ne le voit pas

Scénario: Clôture sans rapport
  Quand on clôt un événement sans rapport post-événement
  Alors la clôture est refusée

Scénario: Accessibilité CO-03
  Alors chaque rubrique a un libellé et un message d'erreur qui dit quoi corriger, axe-core sans violation
```

## 8. Tests

- Domaine : complétude des rubriques, versionnement, gel des preuves, garde de clôture.
- Intégration : stockage immuable des preuves (port `CoffreDePreuves`), notification sécurisée (double du port).
- Exercice de table semestriel (procédure transmise sur demande, 10.23.05 a).

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "incident sécurité signalement"` (2026-11-16) | Résultats sans rapport (`Alerte` clinique, `FiltreIdentite`, `ConfigurationSecondFacteur`) : aucun flux d'événement de sécurité — capacité nouvelle. Ne pas confondre avec `Alerte` (alerte clinique de télésurveillance). |
| À exécuter | Aucun symbole existant modifié; `gitnexus detect-changes` à l'intégration |

## 10. Risques et questions ouvertes

- Délai opérationnel attendu derrière « immédiatement » (Q 32).
- Articulation avec le registre des incidents de confidentialité tenu par l'établissement (A-2.1 art. 63.11) : l'établissement reste responsable de son registre; la solution fournit l'export.
