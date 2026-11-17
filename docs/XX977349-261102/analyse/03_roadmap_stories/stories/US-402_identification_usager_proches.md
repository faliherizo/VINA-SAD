# US-402 — Identifier l'usager, rapprocher les doublons, gérer proches et milieu de vie

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `usager` (socle, requis par tous les modules SAD) |
| Force | PROPOSITION (identification) · SOURCE 10.23.03 a) (minimisation) |
| Priorité | P1 |
| Release | R3 |
| Dépend de | US-203 (référentiels), US-204 (rôles), US-301 (journal) |
| ADR | ADR-0004, ADR-0006 |
| Maquette | SAD-02 — Fiche usager |
| Écarts couverts | G-30 (partiel), G-14, G-15 |

> **À confirmer par le Devis**
> - H1 : le système maître de l'identité (index patient de l'établissement, DSQ) et le mode d'échange.
> - H2 : les renseignements obligatoires d'une fiche usager SAD.
> - H3 : la gestion des proches aidants et du milieu de vie (domicile, RPA, RI) est dans le périmètre.

## 1. Récit

**En tant qu'** agent d'accueil ou intervenant,
**je veux** retrouver un usager par NAM, nom ou date de naissance, éviter les doublons et tenir à jour ses proches et son milieu de vie,
**afin de** travailler toujours sur le bon dossier.

## 2. Analyse

**État actuel.** `domain/usager/Usager.java` existe (gitnexus `impact Usager` : **27 symboles, 10 directs, 3 flux, risque HIGH**).
`application/usager/GererLesUsagers.java` (impact 4, LOW), `RapprochementUsager` et `SourceUsager`
sont des **énumérations** (écart G-14). La validation du NAM existe côté UI (`partage/nam.ts`). Les
proches existent sous forme de consentement (`domain/consentement/*`, `TypeBeneficiaire` énumération).
Le milieu de vie (RI/RPA) existe pour le télésuivi (changelog `018-consentement-milieu-de-vie.sql`).

**Réutilisation.** Agrégat `Usager`, contrôle NAM, consentements, recherche.
**Écart.** Sexe, langue, type de milieu de vie, lien avec le proche, source et règle de rapprochement
deviennent des référentiels; ajout d'un statut « fiche provisoire » et d'une fusion tracée de doublons.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-402-1 | Le NAM est unique par tenant, chiffré au repos, affiché masqué sauf permission `usager.voir-nam`. |
| RG-402-2 | Une fiche provisoire (sans NAM) est permise; elle porte l'attribut d'état `est_provisoire` et ne peut pas être exportée vers I-CLSC. |
| RG-402-3 | Le rapprochement propose les candidats au-dessus du seuil `usager.seuil-rapprochement` (paramètre); la fusion exige la permission `usager.fusionner` et conserve l'historique des deux identifiants. |
| RG-402-4 | Un proche porte un lien (référentiel `lien-proche`) et une portée d'accès décidée par le consentement de l'usager. |
| RG-402-5 | Le milieu de vie est daté; le type est un référentiel `type-milieu-vie` (attr. `est_hebergement_collectif`). |
| RG-402-6 | Toute consultation de fiche est journalisée (US-301). |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `usager` (existant, colonnes `sexe_id`, `langue_id`, `etat_id` ajoutées), `proche`, `milieu_de_vie`, `fusion_usager` |
| Référentiels | `sexe`, `langue`, `lien-proche`, `type-milieu-vie` (attr. `est_hebergement_collectif`), `etat-fiche-usager` (attr. `est_provisoire`, `est_actif`), `source-usager` (remplace l'énumération) |
| Paramètres | `usager.seuil-rapprochement` (ENTIER 50..100, défaut 85) |
| Permissions | `usager.rechercher`, `usager.consulter`, `usager.modifier`, `usager.voir-nam`, `usager.fusionner` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/usagers?q=&nam=&naissance=` | `usager.rechercher` | `usager` | `CritereInsuffisant` |
| POST | `/api/usagers` | `usager.modifier` | `usager` | `NamInvalide`, `NamDejaUtilise` |
| PUT | `/api/usagers/{id}` | `usager.modifier` | `usager` | `ConflitDeVersion`, `HorsPortee` |
| GET | `/api/usagers/{id}/candidats-rapprochement` | `usager.fusionner` | `usager` | — |
| POST | `/api/usagers/{id}/fusion` | `usager.fusionner` | `usager` | `FusionImpossible` |
| POST/PUT | `/api/usagers/{id}/proches[/{pid}]` | `usager.modifier` | `usager` | `ConsentementRequis` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Agent | Événement début | Besoin d'identifier un usager | — | — | — | 2 |
| 2 | Agent | Tâche utilisateur | Saisit NAM ou nom + date de naissance | SAD-02 | critères | `usager.rechercher` | 3 |
| 3 | Système | Passerelle XOR | Trouvé ? | — | — | — | 4 / 5 |
| 4 | Agent | Tâche utilisateur | Ouvre la fiche | SAD-02 | `usager` | `usager.consulter` | 8 |
| 5 | Agent | Tâche utilisateur | Crée la fiche (provisoire si NAM inconnu) | SAD-02 | `usager` | `usager.modifier` | 6 |
| 6 | Système | Tâche service | Calcule les candidats de rapprochement | — | seuil | — | 7 |
| 7 | Archiviste | Tâche utilisateur | Confirme ou écarte la fusion | SAD-02 | `fusion_usager` | `usager.fusionner` | 8 |
| 8 | Agent | Tâche utilisateur | Met à jour proches et milieu de vie | SAD-02 | `proche`, `milieu_de_vie` | `usager.modifier` | 9 |
| 9 | Système | Événement fin | Fiche à jour, accès journalisé | — | audit | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: NAM masqué
  Étant donné un rôle sans la permission usager.voir-nam
  Quand j'ouvre la fiche d'un usager
  Alors le NAM s'affiche sous la forme « TREM •••• ••12 »

Scénario: Listes issues des référentiels
  Étant donné que l'admin du tenant a désactivé la valeur « RPA » de type-milieu-vie
  Quand je saisis un nouveau milieu de vie
  Alors « RPA » n'est pas proposée
  Mais un milieu de vie historique « RPA » reste affiché avec la mention « (désactivée) »

Scénario: Doublon probable
  Quand je crée un usager dont le score de rapprochement avec un existant est 92 et le seuil 85
  Alors un avertissement propose d'ouvrir le dossier existant

Scénario: Module inactif — non applicable (module socle, sa désactivation est refusée tant qu'un module SAD actif en dépend)
```

## 8. Tests

- Domaine : NAM (clé de contrôle), masquage, fusion (historique, idempotence).
- Migration de l'énumération `SourceUsager` vers le référentiel : test de non-régression sur les données de démonstration.
- Intégration : chiffrement du NAM en base (la colonne lue brute ne contient pas le NAM en clair).
- E2E : recherche, création, rapprochement; axe-core; formulaire utilisable au clavier.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus impact Usager --summary-only` | 27 symboles, 10 directs, 3 flux, **HIGH** — modification additive seulement (nouvelles colonnes optionnelles) |
| `gitnexus impact RapprochementUsager --summary-only` | 5 symboles, LOW |
| `gitnexus impact GererLesUsagers --summary-only` | 4 symboles, LOW |
| `gitnexus query "inscription usager rapprochement"` | Flux `Rapatrier → ParNam` : point d'ancrage du rapprochement |

## 10. Risques et questions

- Quel est l'index patient de référence ? Interface synchrone ou import ?
- Les fusions doivent-elles être propagées au système maître ?
- Risque HIGH sur `Usager` : changer la signature du constructeur casserait 10 appelants directs; prévoir des ajouts optionnels.
