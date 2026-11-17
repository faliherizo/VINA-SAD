# US-205 — Gérer les paramètres typés du tenant

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `parametre` (socle) |
| Force | MANDAT (DYN-TA-06) |
| Priorité / Release | P1 / R2 |
| Dépend de | US-103 |
| ADR | — |
| Maquette | TA-04 (paramètres) |
| Écarts couverts | G-11 (`FUSEAUX`, `PERIODES`), G-20 |

## 1. Récit

En tant qu'**administrateur du tenant**, je veux régler les délais, seuils et options de mon
établissement (délai de verrouillage d'une note, avance des rappels, fuseau, seuil d'autocomplétion…)
dans un seul écran, afin d'adapter le comportement de la solution sans livraison.

## 2. Analyse

- **Existant** : réglages ponctuels et spécifiques — `domain/communication/ReglageDesRappels.java`
  (avance/grâce, `CHECK BETWEEN 1 AND 1440` dans `029-reglage-des-rappels.sql`), écran
  `fonctionnalites/rappels/reglage-rappels.ts` avec `FUSEAUX` constant; `PERIODES` constant dans
  `rapports/service-rapports.ts:100`. Impact gitnexus `ReglageDesRappels` : 13 symboles, 5 directs,
  3 flux — HIGH.
- **Manque** : `type_parametre` déclaré par module (type, bornes, défaut, référentiel associé) et
  `parametre_valeur` par tenant (06 §6.6); résolution tenant → modèle → défaut; historique; port
  `LectureDeParametre` typé injecté dans les cas d'utilisation.

## 3. Règles métier

- **RG-205-1** Une valeur est validée contre son type et ses bornes déclarées (`ValeurHorsBornes`, `TypeIncompatible`).
- **RG-205-2** Résolution : valeur du tenant, sinon valeur du modèle appliqué, sinon défaut déclaré par le code.
- **RG-205-3** Un paramètre de type REFERENTIEL n'accepte qu'une valeur active du type associé.
- **RG-205-4** Revenir au défaut supprime la valeur du tenant (traçé).
- **RG-205-5** Chaque changement est historisé (ancienne/nouvelle valeur, auteur, motif) et effectif à la requête suivante.
- **RG-205-6** Un paramètre d'un module inactif n'est ni visible ni modifiable.
- **RG-205-7** Le domaine ne lit jamais l'horloge système : la durée et le fuseau viennent du paramètre, l'instant de l'horloge injectée.

## 4. Données

`type_parametre`, `parametre_valeur` (06 §6.6) + `historique_parametre` (`tenant_id`, `cle`, `ancienne`, `nouvelle`, `auteur`, `a`, `motif`).

Paramètres déclarés (premier lot) :

| Clé | Module | Type | Bornes | Défaut |
|---|---|---|---|---|
| `rappels.avance` | communication | DUREE | 1..1440 min | valeur actuelle de `reglage_rappels` |
| `rappels.grace` | communication | DUREE | 1..1440 min | idem |
| `tenant.fuseau` | parametre | FUSEAU | IANA | `America/Toronto` |
| `rapports.periodes-proposees` | rapports | REFERENTIEL (`periode-rapport`) | — | modèle |
| `note.delai-verrouillage` | sad-notes | DUREE | 1..720 h | 24 h |
| `interface.seuil-autocompletion` | referentiel | ENTIER | 10..500 | 30 |

Permission : `parametre.administrer`. Type de référentiel `periode-rapport` (attribut `jours` entier).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/admin/parametres` | `parametre.administrer` | parametre | — (paramètres des modules actifs, valeur effective et origine) |
| PUT | `/api/admin/parametres/{cle}` | idem | parametre | `ValeurHorsBornes`, `TypeIncompatible`, `ConflitDeVersion`, `ModuleInactif` |
| DELETE | `/api/admin/parametres/{cle}` | idem | parametre | — (retour au défaut) |
| GET | `/api/admin/parametres/{cle}/historique` | idem | parametre | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Admin tenant | Événement début | Ouvrir « Paramètres », grouper par module | TA-04 | lit paramètres effectifs | `parametre.administrer` | 2 |
| 2 | Admin tenant | Tâche utilisateur | Modifier une valeur, saisir un motif | TA-04 | — | idem | 3 |
| 3 | Système | Tâche service | Valider type/bornes | — | lit `type_parametre` | — | 4 |
| 4 | Système | Passerelle XOR | Valide ? | — | — | — | 5 / 2 |
| 5 | Système | Tâche service | Enregistrer, historiser, invalider cache | — | écrit valeur, historique | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Borne respectée
  Quand je règle "rappels.avance" à 2000 minutes
  Alors l'erreur indique la plage autorisée 1 à 1440 et le champ est en erreur

Scénario: Origine affichée
  Étant donné "note.delai-verrouillage" non défini par le tenant
  Alors l'écran affiche 24 h "valeur par défaut"

Scénario: Migration du réglage des rappels
  Alors les valeurs actuelles de reglage_rappels sont reprises à l'identique et l'écran rappels lit le paramètre

Scénario: Accessibilité TA-04
  Alors chaque champ a son libellé, son aide (bornes) liée par aria-describedby, l'origine n'est pas signalée par la seule couleur, aucune violation axe-core, 4 largeurs
```

## 8. Tests

- Unitaires : résolution, validation par type — 100 %.
- Intégration Testcontainers : migration `reglage_rappels` → `parametre_valeur`.
- Contrat : `LectureDeParametre` JPA + double. E2E TA-04, écran rappels. PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus impact ReglageDesRappels -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/communication/ReglageDesRappels.java   # 13 symboles, 3 flux — HIGH
gitnexus impact Rappel -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/communication/Rappel.java   # 6 symboles — LOW
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Le réglage des rappels est-il par tenant ou par usager ? Aujourd'hui par tenant : conserver, ajouter au besoin un niveau « équipe » plus tard.
