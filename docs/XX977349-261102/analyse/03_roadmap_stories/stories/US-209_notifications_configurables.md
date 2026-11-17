# US-209 — Configurer gabarits et règles de notification

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `communication` |
| Force | MANDAT (DYN-TA-09) + SOURCE (Contrat 10.23.03 d iii : canaux autorisés) |
| Priorité / Release | P2 / R3 |
| Dépend de | US-208 |
| ADR | — |
| Maquette | — (écran dérivé de TA-04, à produire) |
| Écarts couverts | G-23 |

## 1. Récit

En tant qu'**administrateur du tenant**, je veux définir quels événements déclenchent une
notification, à qui (par rôle ou relation, jamais par compte nommé), par quel canal autorisé et avec
quel texte, afin d'adapter les avis (échéance dépassée, visite réaffectée, demande acceptée) sans
livraison.

## 2. Analyse

- **Existant** : notifications et rappels codés — `domain/communication/Rappel.java`,
  `ReglageDesRappels.java`, `CanalCommunication` (énumération, 8 fichiers API),
  `telesoin-ui/src/app/noyau/notifications.ts`; textes dans le code.
- **Manque** : `gabarit_notification` (par langue, variables déclarées par l'événement),
  `regle_notification` (événement, condition déclarative, destinataires par rôle/relation/portée,
  canal), canal = référentiel plateforme `canal-notification` (attributs `transporte_rs` bool,
  `autorise_par_organisme` bool); historique des envois.

## 3. Règles métier

- **RG-209-1** Les événements notifiables et leurs variables sont déclarés par les modules (capacité); le tenant choisit lesquels notifier.
- **RG-209-2** Les destinataires sont exprimés par rôle, relation (intervenant pivot, membres de l'équipe) ou portée — jamais par identifiant de compte (`DestinataireNominatifInterdit`).
- **RG-209-3** Un canal dont `autorise_par_organisme = false` ne peut être choisi; un canal externe (courriel, SMS) ne transporte aucun renseignement de santé si `transporte_rs = false` : le message contient seulement un lien vers l'application.
- **RG-209-4** Un gabarit utilisant une variable non déclarée est refusé à la publication (`VariableInconnue`).
- **RG-209-5** Libellé `fr-CA` obligatoire.
- **RG-209-6** Chaque envoi est historisé (événement, règle, destinataire, canal, statut), sans le contenu de santé.

## 4. Données

| Table | Colonnes |
|---|---|
| `gabarit_notification` | `id`, `tenant_id`, `code`, `evenement_cle`, `version`, `textes` jsonb (par langue : objet, corps) |
| `regle_notification` | `id`, `tenant_id`, `evenement_cle`, `condition` (expression déclarative), `destinataires` jsonb, `canal_id` FK, `gabarit_id` FK, `actif` |
| `envoi_notification` | `id`, `tenant_id`, `regle_id`, `destinataire_id`, `canal_id`, `envoye_a`, `statut_id` FK |

Référentiels : `canal-notification` (plateforme), `statut-envoi` (`est_echec` bool). Permission : `notification.administrer`.

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/admin/notifications/evenements` | `notification.administrer` | communication | — |
| GET / POST / PUT | `/api/admin/notifications/gabarits[/{id}]` | idem | communication | `VariableInconnue`, `LibelleFrancaisObligatoire` |
| GET / POST / PUT | `/api/admin/notifications/regles[/{id}]` | idem | communication | `DestinataireNominatifInterdit`, `CanalNonAutorise` |
| GET | `/api/admin/notifications/envois?depuis=` | idem | communication | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Admin tenant | Événement début | Choisir un événement notifiable | Notifications | lit catalogue d'événements | `notification.administrer` | 2 |
| 2 | Admin tenant | Tâche utilisateur | Rédiger le gabarit (variables insérées par liste) | Notifications | écrit gabarit | idem | 3 |
| 3 | Admin tenant | Tâche utilisateur | Définir destinataires, canal, condition | Notifications | écrit règle | idem | 4 |
| 4 | Système | Événement message | `TransitionEffectuee` / `EcheanceDepassee` reçu | — | — | — | 5 |
| 5 | Système | Tâche service | Évaluer règles, résoudre destinataires, envoyer | — | écrit `envoi_notification` | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Échéance dépassée
  Étant donné une règle "EcheanceDepassee" → coordonnateurs de l'équipe, canal application
  Quand une demande prioritaire dépasse son délai cible
  Alors chaque coordonnateur de l'équipe reçoit l'avis dans l'application

Scénario: Pas de renseignement de santé par courriel
  Étant donné le canal courriel avec transporte_rs = false
  Alors le message ne contient que l'avis et un lien, jamais le nom de l'usager

Scénario: Destinataire nominatif refusé
  Quand je saisis un compte précis comme destinataire
  Alors l'erreur "DestinataireNominatifInterdit" est affichée

Scénario: Accessibilité
  Alors l'insertion de variables est possible au clavier, aucune violation axe-core, 4 largeurs
```

## 8. Tests

- Unitaires : résolution des destinataires, rendu de gabarit, filtrage RS — 100 %.
- Intégration : bout en bout événement → envoi (adaptateur de canal simulé), contrat de port `CanalDEnvoi` exécuté contre chaque adaptateur (LSP).
- E2E écran Notifications. PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus impact Rappel -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/communication/Rappel.java   # 6 symboles, 1 flux — LOW
gitnexus query "notification envoi canal"
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Q : quels canaux l'organisme autorise-t-il (courriel institutionnel, SMS) ? (Contrat 10.23.03 d iii.)
- Maquette dédiée non prévue au backlog (aucun identifiant TA-xx) : à ajouter au lot de maquettes.
