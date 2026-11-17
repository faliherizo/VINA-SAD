# US-406 — Consulter sa tournée sur mobile, y compris hors ligne

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-terrain` (dépend de `sad-planification`) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R4 |
| Dépend de | US-405, US-203 |
| ADR | ADR-0012 |
| Maquette | SAD-06 — Application intervenant |
| Écarts couverts | G-34 |

> **À confirmer par le Devis**
> - H1 : les intervenants travaillent à domicile avec un appareil mobile fourni (téléphone ou tablette) géré par MDM.
> - H2 : la couverture cellulaire est intermittente (Gaspésie, Bas-Saint-Laurent rural) — le hors-ligne est nécessaire.
> - H3 : durée maximale de conservation des données sur l'appareil acceptée par l'établissement.

## 1. Récit

**En tant qu'** intervenant à domicile,
**je veux** voir ma tournée du jour, l'adresse et les renseignements utiles de chaque usager, même sans réseau,
**afin de** préparer et réaliser mes visites sans dépendre de la couverture.

## 2. Analyse

**État actuel.** `telesoin-mobile` (Expo 57, React Native) est une application **pour l'usager**
(écrans `MaSante`, `MesFiches`, `MesQuestionnaires`, `MesTaches`, `Messagerie`…). Son service
`src/services/file-envoi.ts` (repéré par `gitnexus query "file envoi hors connexion"` → `CLE_FILE`)
met en file des mesures hors réseau en conservant **l'heure réelle de prise**, purge à l'accusé de
réception, limite de 50 tentatives. Il utilise `AsyncStorage` **non chiffré** — acceptable pour une
mesure de l'usager sur son propre appareil, **pas** pour un paquet de dossiers d'usagers sur
l'appareil d'un intervenant.

**Réutilisation.** Patron de file (heure réelle, purge, écarter une entrée sans dossier), client API, thème, i18n `fr.json`.
**Écart.** Application (ou profil) intervenant; paquet de tournée chiffré; référentiels embarqués versionnés; effacement à distance.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-406-1 | Le paquet de tournée contient uniquement les visites affectées sur `terrain.fenetre-jours` jours et le **minimum** de données par usager (minimisation 10.23.03 a) : identité, adresse, consignes d'accès, allergies, plan en vigueur, dernières notes (nombre = `terrain.nb-notes-embarquees`). |
| RG-406-2 | Le paquet est chiffré au repos (clé dans le trousseau sécurisé de l'appareil) et expire après `terrain.duree-max-hors-ligne-heures`; au-delà, il est illisible et purgé. |
| RG-406-3 | Les référentiels nécessaires sont embarqués avec leur `version`; une valeur désactivée depuis reste affichable. |
| RG-406-4 | Le déverrouillage exige l'authentification locale (biométrie ou NIP de l'appareil) après `terrain.inactivite-verrouillage-min`. |
| RG-406-5 | Le retrait du rôle, la suspension du compte ou du tenant, ou la désactivation du module provoquent la purge à la prochaine connexion; effacement à distance via MDM. |
| RG-406-6 | Toute consultation hors ligne est journalisée localement puis versée au journal serveur (US-301) à la synchronisation. |

## 4. Données

| Élément | Détail |
|---|---|
| Serveur | `paquet_tournee` (id, compte_id, genere_a, expire_a, version_max, empreinte), `appareil_intervenant` (id, compte_id, inscrit_a, revoque_a) |
| Appareil | base locale chiffrée (SQLite chiffrée) : visites, usagers minimaux, référentiels, journal local |
| Paramètres | `terrain.fenetre-jours` (1..7, défaut 2), `terrain.duree-max-hors-ligne-heures` (8..72, défaut 24), `terrain.nb-notes-embarquees` (0..10, défaut 3), `terrain.inactivite-verrouillage-min` (1..30, défaut 5) |
| Permissions | `terrain.tournee`, `terrain.inscrire-appareil` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/terrain/appareils` | `terrain.inscrire-appareil` | `sad-terrain` | `AppareilDejaInscrit` |
| GET | `/api/terrain/tournee?depuis-version=` | `terrain.tournee` | `sad-terrain` | `ModuleInactif`, `AppareilRevoque` |
| GET | `/api/terrain/referentiels?depuis-version=` | `terrain.tournee` | `sad-terrain` | — |
| POST | `/api/terrain/journal` | `terrain.tournee` | `sad-terrain` | `EntreeJournalInvalide` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant | Événement début | Ouvre l'application en début de journée | SAD-06 | — | — | 2 |
| 2 | Intervenant | Tâche utilisateur | S'authentifie (session + biométrie locale) | SAD-06 | — | — | 3 |
| 3 | Application | Passerelle XOR | Réseau disponible ? | — | — | — | 4 / 6 |
| 4 | Application | Tâche service | Télécharge le paquet différentiel et les référentiels | — | `paquet_tournee` | `terrain.tournee` | 5 |
| 5 | Application | Tâche service | Chiffre et stocke; purge l'ancien paquet | — | base locale | — | 7 |
| 6 | Application | Passerelle XOR | Paquet local valide (non expiré) ? | — | — | — | 7 / 8 |
| 7 | Intervenant | Tâche utilisateur | Consulte la tournée et ouvre une visite | SAD-06 | visites | — | 9 |
| 8 | Application | Tâche utilisateur | Affiche « Tournée indisponible hors ligne — reconnectez-vous » | SAD-06 | — | — | fin |
| 9 | Intervenant | Événement fin | Visite ouverte (suite US-407) | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Tournée hors ligne
  Étant donné un paquet synchronisé il y a 3 heures et une durée maximale de 24 heures
  Et l'appareil en mode avion
  Quand j'ouvre ma tournée
  Alors mes 6 visites du jour s'affichent avec l'heure de dernière synchronisation

Scénario: Expiration
  Étant donné un paquet synchronisé il y a 25 heures
  Quand j'ouvre l'application hors ligne
  Alors les données d'usagers ne s'affichent pas et le paquet est purgé

Scénario: Révocation
  Étant donné que l'admin a retiré mon rôle
  Quand l'application se reconnecte
  Alors toutes les données locales sont effacées

Scénario: Module inactif
  Quand le module sad-terrain est désactivé
  Alors GET /api/terrain/tournee répond 404 erreur.module-indisponible et l'application purge son paquet

Scénario: Accessibilité terrain
  Alors toutes les cibles tactiles mesurent au moins 44 × 44 px
  Et l'application reste utilisable avec la taille de texte système à 200 %
```

## 8. Tests

- Unitaires (Jest) : expiration, purge, chiffrement (le fichier brut ne contient aucun NAM ni nom lisible).
- Contrat API ↔ application (schéma OpenAPI partagé).
- E2E mobile (Expo + Maestro ou Detox) : mode avion, expiration, révocation.
- Couverture ≥ 96 % sur les services `tournee`, `stockage-chiffre`, `synchronisation`.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "file envoi hors connexion"` | `telesoin-mobile/src/services/file-envoi.ts` (`CLE_FILE`), plus des fichiers compilés `dist-web/` — à exclure de l'index (bruit) |

Le service existant n'est pas modifié : le patron est reproduit dans un service chiffré distinct.

## 10. Risques et questions

- MDM de l'établissement (Intune ? autre) et parc d'appareils (iOS/Android) ?
- Durée de conservation hors ligne acceptable par le responsable de la sécurité de l'établissement ?
- Application distincte ou profil « intervenant » dans l'application existante ? (ADR-0012 recommande une application distincte : publics et exigences de sécurité différents.)
