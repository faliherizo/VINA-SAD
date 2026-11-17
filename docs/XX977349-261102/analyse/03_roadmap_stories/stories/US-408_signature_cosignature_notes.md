# US-408 — Signer, cosigner, corriger et verrouiller une note

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-notes` (dépend de `formulaires`) |
| Force | PROPOSITION · SOURCE 10.12 (auteur et date démontrables) |
| Priorité | P1 |
| Release | R4 |
| Dépend de | US-207, US-205, US-301 |
| ADR | ADR-0004, ADR-0013 |
| Maquette | SAD-07 — Note évolutive |
| Écarts couverts | G-35 |

> **À confirmer par le Devis**
> - H1 : règles de cosignature (ex. stagiaire, auxiliaire, infirmière auxiliaire) selon la profession et l'acte.
> - H2 : délai après lequel une note se verrouille.
> - H3 : forme de la signature électronique (authentification forte à la signature ?).

## 1. Récit

**En tant que** professionnel,
**je veux** rédiger une note évolutive, la signer, la faire cosigner si mon statut l'exige, et la corriger de façon traçable,
**afin que** le dossier soit fiable et chaque écrit attribuable.

## 2. Analyse

**État actuel.** `domain/intervention/NoteIntervention.java` (gitnexus impact : **10 symboles, 3 directs,
3 flux, 4 modules, HIGH**) n'a ni signature, ni cosignature, ni verrouillage; une rectification existe
(flux `Rectifier → Etablissement` remonté par `gitnexus query "note intervention documenter"`).
Le second facteur TOTP existe (`domain/identite/SecondFacteur.java`, `CalculTotp.java`) et peut servir
d'authentification renforcée à la signature.

**Réutilisation.** TOTP, journal, rectification comme modèle. **Écart.** Agrégat `NoteEvolutive` dans un
nouveau module; règles de cosignature pilotées par référentiels; verrouillage paramétrable.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-408-1 | La note est une instance de formulaire (contexte `note-evolutive`); son état est une valeur `etat-note` (attr. `est_brouillon`, `est_signee`, `est_corrigee`, `est_verrouillee`). |
| RG-408-2 | La signature exige une session valide et, si `notes.signature-renforcee` est vrai, un code TOTP. |
| RG-408-3 | Cosignature requise si la profession de l'auteur porte l'attribut `requiert_cosignature` **ou** si le type d'intervention le porte; le cosignataire doit avoir une profession à `peut_cosigner = true`. |
| RG-408-4 | Une note non cosignée après `notes.delai-cosignature-heures` crée une tâche au cosignataire désigné et une alerte au chef d'équipe. |
| RG-408-5 | Verrouillage automatique `notes.delai-verrouillage-heures` après signature; ensuite seule une **note de correction** liée est possible, avec motif (`motif-correction-note`). |
| RG-408-6 | Rien n'est supprimé; l'original reste lisible, barré visuellement **et** textuellement (« corrigée le … par … »). |
| RG-408-7 | Chaque signature calcule une empreinte du contenu, inscrite au journal chaîné (ADR-0013). |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `note_evolutive` (MCD), `signature` (MCD, `role_signature_id` : auteur / cosignataire), `correction_note` (note_id, note_corrigee_id, motif_id) |
| Référentiels | `etat-note`, `role-signature`, `motif-correction-note`; attributs ajoutés au référentiel `profession` : `requiert_cosignature`, `peut_cosigner` |
| Paramètres | `notes.signature-renforcee` (BOOLEEN, défaut faux), `notes.delai-cosignature-heures` (1..168, défaut 24), `notes.delai-verrouillage-heures` (0..72, défaut 24) |
| Permissions | `note.rediger`, `note.signer`, `note.cosigner`, `note.corriger`, `note.consulter` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/sad/visites/{id}/notes` | `note.rediger` | `sad-notes` | `ModuleInactif` |
| PUT | `/api/sad/notes/{id}` | `note.rediger` | `sad-notes` | `NoteVerrouillee`, `ConflitDeVersion` |
| POST | `/api/sad/notes/{id}/signature` | `note.signer` | `sad-notes` | `CodeTotpInvalide`, `ChampsObligatoiresManquants` |
| POST | `/api/sad/notes/{id}/cosignature` | `note.cosigner` | `sad-notes` | `CosignataireNonHabilite`, `AutoCosignatureInterdite` |
| POST | `/api/sad/notes/{id}/corrections` | `note.corriger` | `sad-notes` | `MotifObligatoire`, `NoteNonVerrouillee` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Professionnel | Événement début | Visite réalisée | — | — | — | 2 |
| 2 | Professionnel | Tâche utilisateur | Rédige la note (brouillon) | SAD-07 | `note_evolutive` | `note.rediger` | 3 |
| 3 | Professionnel | Tâche utilisateur | Signe (TOTP si exigé) | SAD-07 | `signature` | `note.signer` | 4 |
| 4 | Système | Passerelle XOR | Cosignature requise ? | — | attributs | — | 5 / 7 |
| 5 | Cosignataire | Tâche utilisateur | Relit et cosigne | SAD-07 | `signature` | `note.cosigner` | 7 |
| 6 | Système | Événement minuterie (bordure sur 5) | Délai de cosignature dépassé → tâche + alerte | — | `tache` | — | 5 |
| 7 | Système | Événement minuterie | Délai de verrouillage atteint → verrouille | — | état | — | 8 |
| 8 | Professionnel | Tâche utilisateur (facultative) | Rédige une note de correction avec motif | SAD-07 | `correction_note` | `note.corriger` | 3 |
| 9 | Système | Événement fin | Note verrouillée, empreinte au journal | — | audit | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Cosignature exigée par la profession
  Étant donné la profession « Stagiaire en soins infirmiers » avec requiert_cosignature vrai
  Quand une stagiaire signe une note
  Alors la note est « en attente de cosignature » et une tâche est créée au cosignataire

Scénario: Auto-cosignature interdite
  Quand l'auteur tente de cosigner sa propre note
  Alors l'erreur AutoCosignatureInterdite est renvoyée

Scénario: Correction tracée
  Étant donné une note verrouillée
  Quand je la corrige avec le motif « Erreur de dossier »
  Alors l'original reste lisible avec la mention « corrigée le 2027-05-03 par M. Côté »

Scénario: Accessibilité
  Alors l'état de la note est annoncé en texte (pas seulement par la couleur) et le dialogue TOTP garde le focus jusqu'à sa fermeture
```

## 8. Tests

- Domaine 100 % : matrice de cosignature (profession × type d'intervention), verrouillage, correction.
- Mutation ≥ 90 % sur `NoteEvolutive`.
- Intégration : empreinte de signature stable et vérifiable; journal chaîné.
- E2E : brouillon → signé → cosigné → verrouillé → corrigé, axe-core à chaque état.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus impact NoteIntervention --summary-only` | 10 symboles, 3 flux, 4 modules, **HIGH** — la note télésoin reste en place; migration éventuelle à planifier séparément |
| `gitnexus query "note intervention documenter"` | Flux `Rectifier → Etablissement` : modèle de la correction tracée |

## 10. Risques et questions

- Règles de cosignature par ordre professionnel (OIIQ, OIIAQ…) : l'établissement fournit-il la matrice ?
- Signature électronique « avancée » exigée (certificat) ou authentification forte suffisante ?
- Faut-il fusionner à terme `NoteIntervention` (télésoin) et `NoteEvolutive` (SAD) ? Décision à documenter en ADR si oui.
