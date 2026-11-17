# US-412 — Échanger des messages sécurisés entre intervenants

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `communication` |
| Force | PROPOSITION · SOURCE 10.23.03 d) iii) (outils autorisés seulement) |
| Priorité | P2 |
| Release | R5 |
| Dépend de | US-209 (notifications), US-204 (rôles), US-301 (journal) |
| ADR | ADR-0004 |
| Maquette | — (réutilise l'écran `messagerie` existant) |
| Écarts couverts | G-23 (partiel) |

> **À confirmer par le Devis**
> - H1 : messagerie interne entre intervenants autour d'un usager (pas de courriel externe).
> - H2 : messagerie avec l'usager ou le proche : dans le périmètre SAD ?
> - H3 : notifications hors application (courriel, SMS) autorisées sans contenu clinique.

## 1. Récit

**En tant qu'** intervenant,
**je veux** écrire à un collègue ou à l'équipe au sujet d'un usager depuis son dossier,
**afin de** coordonner sans recourir au courriel ou au texto personnel.

## 2. Analyse

**État actuel.** Une messagerie existe : `application/communication/EchangerDesMessages.java` (gitnexus
impact : **6 symboles, 6 directs, MEDIUM**), `ConsulterMaMessagerie`, `ConsulterLesCorrespondants`,
domaine `domain/communication/Message.java` (contient une énumération), `CanalCommunication` et
`RoleCorrespondant` (énumérations, 8 fichiers API pour `CanalCommunication`). `gitnexus query "message
securise"` → flux `MarquerLu → Etablissement`. Elle est conçue pour l'échange intervenant ↔ usager du
télésuivi; UI `fonctionnalites/messagerie`.

**Réutilisation.** Agrégat, flux de lecture, écran. **Écart.** Fils entre professionnels rattachés à un
épisode, destinataires par rôle ou équipe (jamais par compte codé), canaux et catégories en référentiels.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-412-1 | Un fil porte un sujet (usager/épisode facultatif) et une catégorie (`categorie-message`, attr. `est_urgent`, `delai_reponse_attendu_heures`). |
| RG-412-2 | Destinataires : comptes, équipes ou rôles du tenant; la visibilité d'un fil lié à un usager exige la portée sur cet usager. |
| RG-412-3 | Aucune pièce clinique ne quitte la plateforme; les notifications externes (canal du référentiel `canal-notification`, attr. `peut_contenir_donnees_sante = faux`) ne contiennent qu'un lien. |
| RG-412-4 | Un message envoyé ne se modifie pas; il peut être retiré par son auteur avec trace dans `communication.delai-retrait-min`. |
| RG-412-5 | Accusé de lecture horodaté; un message urgent non lu après `delai_reponse_attendu_heures` notifie l'expéditeur. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | Tables existantes de messagerie + `fil_message.episode_id`, `fil_destinataire` (type, id) |
| Référentiels | `categorie-message`, `canal-notification` (remplace `CanalCommunication`), `role-correspondant` (remplace l'énumération) |
| Paramètres | `communication.delai-retrait-min` (0..60, défaut 5) |
| Permissions | `message.envoyer`, `message.lire`, `message.diffuser-equipe` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/messagerie/fils` | `message.envoyer` | `communication` | `ModuleInactif`, `DestinataireHorsTenant`, `HorsPortee` |
| POST | `/api/messagerie/fils/{id}/messages` | `message.envoyer` | `communication` | `FilFerme` |
| POST | `/api/messagerie/messages/{id}/retrait` | `message.envoyer` | `communication` | `DelaiRetraitDepasse` |
| GET | `/api/messagerie/fils?episode=&non-lus=` | `message.lire` | `communication` | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant A | Événement début | Besoin de coordination | Dossier | — | — | 2 |
| 2 | Intervenant A | Tâche utilisateur | Écrit au rôle « Ergothérapeute » de l'équipe, catégorie urgente | Messagerie | `fil_message` | `message.envoyer` | 3 |
| 3 | Système | Tâche service | Résout les destinataires, vérifie la portée, notifie (lien seulement) | — | — | — | 4 |
| 4 | Intervenant B | Tâche utilisateur | Lit et répond | Messagerie | accusé | `message.lire` | 6 |
| 5 | Système | Événement minuterie (bordure sur 4) | Non lu après délai → rappel à A | — | — | — | 4 |
| 6 | Système | Événement fin | Fil à jour, journalisé | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Destinataire par rôle
  Quand j'écris au rôle « Ergothérapeute » de l'équipe Matane
  Alors les 2 ergothérapeutes actifs de l'équipe reçoivent le message

Scénario: Pas de donnée de santé hors plateforme
  Alors le courriel de notification ne contient ni nom d'usager ni contenu, seulement un lien

Scénario: Accessibilité
  Alors l'arrivée d'un message est annoncée par une région aria-live polie, sans déplacer le focus
```

## 8. Tests

- Domaine : résolution des destinataires, portée, retrait.
- Non-régression du flux usager existant (`EchangerDesMessages`) avant et après migration des énumérations.
- E2E : envoi, lecture, rappel; axe-core.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "message securise"` | Flux `MarquerLu → Etablissement / Identifiant` |
| `gitnexus impact EchangerDesMessages --summary-only` | 6 symboles, 6 directs, **MEDIUM** — extension additive |

## 10. Risques et questions

- La messagerie avec l'usager / le proche est-elle requise en SAD ?
- Outil de communication institutionnel déjà imposé (Teams) ? Si oui, la story se réduit à des liens profonds.
