# US-302 — Minimiser, masquer et pseudonymiser selon la finalité

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `confidentialite` (socle) |
| Force | SOURCE — Contrat 10.23.03 a), 10.23.03 d) i) |
| Priorité | P1 |
| Release | R3 |
| Dépend de | US-204 |
| ADR | — |
| Maquette | — (composants de masquage dans les écrans existants) |
| Écarts couverts | G-41 (partie pseudonymisation), FONC-S15 |

## 1. Récit

**En tant que** responsable de la protection des renseignements de l'établissement,
**je veux** que chaque écran, export et rapport n'expose que les renseignements nécessaires à sa finalité, en forme non identifiante quand c'est possible,
**afin de** respecter l'obligation de minimisation du Contrat et des lois A-2.1 et R-22.1.

## 2. Analyse

**Clauses.** 10.23.03 a) : « Lorsqu'il est possible d'utiliser ou de communiquer les Renseignements de
Santé sous une forme ne permettant pas d'identifier directement la personne concernée, l'utilisation ou
la communication doit se faire sous cette forme. » et « ne recueillir […] que les Renseignements […]
nécessaires ». 10.23.03 d) i) : communication uniquement aux personnes qui doivent en prendre connaissance.

**État actuel** (`gitnexus query "extraction jeu de données pseudonyme"`) :
- `domain/evaluation/Pseudonyme.java` : pseudonyme HMAC salé, sel = secret de déploiement (longueur minimale contrôlée).
- `application/evaluation/ExtraireJeuDeDonnees.java`, `ConsulterDictionnaire.java`, `infrastructure/web/ExtractionController.java` (`/api/extraction/{jeu}.csv|xlsx|pdf|json`, `/dictionnaire`).
- `domain/partage/NumeroAssuranceMaladie.java` : objet valeur du NAM.

**Écarts.** La pseudonymisation n'existe que pour l'extraction d'évaluation. Aucune notion de **finalité**
déclarée par permission, pas de masquage des champs identifiants dans les listes (NAM complet affiché),
sel unique de plateforme (pas par tenant), pas de règle « champ sensible » configurable.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-302-1 | Chaque permission déclare une **finalité** (référentiel plateforme `finalite-traitement` : soins, gestion, évaluation, soutien technique, audit). | 10.23.03 a) |
| RG-302-2 | Chaque champ de donnée porte une **classe de sensibilité** (attribut sémantique du type de champ : `identifiant_direct`, `identifiant_indirect`, `clinique`, `administratif`). | 10.23.03 a) |
| RG-302-3 | Une politique de visibilité (finalité × classe → `visible`, `masque`, `pseudonymise`, `absent`) est gérée par l'admin du tenant à partir d'un modèle; le défaut est **le plus restrictif**. | Mandat DYN |
| RG-302-4 | Le NAM est masqué partout sauf à l'identification de l'usager (4 derniers caractères visibles); le démasquage est une action journalisée. | 10.23.03 d) i) |
| RG-302-5 | Les finalités « évaluation » et « gestion » ne reçoivent jamais d'identifiant direct; le pseudonyme est calculé avec un **sel par tenant** stocké dans le coffre de secrets. | 10.23.03 a) |
| RG-302-6 | Le soutien technique du fournisseur ne voit que des données masquées; un accès non masqué exige une autorisation datée de l'établissement (journalisée). | 10.23.03 d) i), iii) |

## 4. Données

- `politique_visibilite(tenant_id, finalite_id, classe_sensibilite_id, traitement_id, version)` — valeurs de référentiels.
- `permission_catalogue.finalite_cle` (ajout).
- Secret `pseudonyme.sel.{tenant}` dans le coffre (jamais en base, jamais en configuration versionnée).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/admin/confidentialite/politique` | `confidentialite.administrer` | `confidentialite` | `PermissionRefusee` |
| PUT | `/api/admin/confidentialite/politique` | `confidentialite.administrer` | `confidentialite` | `PolitiqueMoinsRestrictiveQueLePlancher`, `ConflitDeVersion` |
| POST | `/api/usagers/{id}/demasquage` (motif obligatoire) | `usager.demasquer` | `usager` | `MotifObligatoire`, `HorsPortee` |

## 6. Parcours BPMN 2.0 — application de la politique à une lecture

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant | Événement début | Ouvrir une liste d'usagers | Liste | — | `usager.consulter` | 2 |
| 2 | Système | Tâche service | Déterminer la finalité de la permission utilisée | — | Catalogue | — | 3 |
| 3 | Système | Tâche règle métier | Appliquer la politique finalité × sensibilité | — | Politique du tenant | — | 4 |
| 4 | Système | Tâche service | Masquer / pseudonymiser / retirer les champs | — | Vue projetée | — | 5 |
| 5 | Intervenant | Passerelle XOR | Besoin du NAM complet ? | Fiche | — | — | 6 / 8 |
| 6 | Intervenant | Tâche utilisateur | Saisir le motif et démasquer | Fiche | Motif | `usager.demasquer` | 7 |
| 7 | Système | Tâche service | Journaliser le démasquage (US-301) | — | Audit | — | 8 |
| 8 | Intervenant | Événement fin | Consultation terminée | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Le NAM est masqué dans les listes
  Quand une intervenante affiche la liste de ses usagers
  Alors le NAM apparaît sous la forme "•••• •••• 1234"

Scénario: Démasquage motivé et journalisé
  Quand elle démasque le NAM de U1 sans motif
  Alors l'action est refusée avec "Indiquez le motif du démasquage"
  Quand elle saisit un motif
  Alors le NAM complet s'affiche et une entrée "usager.demasquer" est journalisée

Scénario: Une extraction d'évaluation ne contient aucun identifiant direct
  Quand un gestionnaire extrait le jeu "suivi" du tenant BSL
  Alors aucune colonne de classe "identifiant_direct" n'est présente
  Et le pseudonyme de U1 diffère de celui calculé pour le même usager dans le tenant GASPESIE

Scénario: Accessibilité
  Alors le champ masqué a un nom accessible qui annonce "numéro d'assurance maladie masqué"
```

## 8. Tests

- Domaine : matrice de politique (tous les couples finalité × sensibilité), plancher restrictif, pseudonyme par sel.
- Propriété (jqwik) : aucune projection d'une finalité ≠ soins ne contient d'identifiant direct.
- Intégration : sel lu depuis le coffre (double de test du port `CoffreDeSecrets`), refus de démarrer sans sel.
- E2E : masquage visible, démasquage clavier, axe-core.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "extraction jeu de données pseudonyme"` | `ExtraireJeuDeDonnees`, `ConsulterDictionnaire`, `Pseudonyme`, `ExtractionDonneesTest`, `InvariantsDuNoyauTest` |
| `gitnexus context ExtraireJeuDeDonnees` | Appelé par `ExtractionController` (`extractionEnFlux`, `extractionAutorisee`, `extractionRefusee`); dépend de `depotExtraction` |
| À exécuter | `gitnexus impact Pseudonyme -f …/evaluation/Pseudonyme.java`, `gitnexus impact NumeroAssuranceMaladie` |

## 10. Risques et questions ouvertes

- Le changement de sel (par tenant) rompt la continuité longitudinale des jeux déjà extraits : prévoir une table de correspondance chiffrée pour la période de transition, ou accepter la rupture (décision de l'établissement).
- Politiques de gouvernance applicables (10.23.03 c) : dans le Devis manquant.
