# US-201 — Déclarer les types de référentiels et le schéma de leurs attributs sémantiques

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `referentiel` (socle) |
| Force | MANDAT (FONC-T03, DYN-TX-01) |
| Priorité / Release | P0 / R1 |
| Dépend de | US-103 |
| ADR | ADR-0004, ADR-0006 |
| Maquette | — (consommé par TA-01) |
| Écarts couverts | G-14, G-15 (fondation) |

## 1. Récit

En tant que **développeur d'un module**, je veux déclarer les types de listes dont mon module a besoin
et les attributs sur lesquels mon code s'appuie, afin que les valeurs soient entièrement gérées par les
établissements et que mon code ne compare jamais un code de valeur.

## 2. Analyse

- **Existant** : la sémantique est codée dans les énumérations, p. ex.
  `domain/profil/Profession.java#estSoignante()` (liste de constantes), `domain/partage/Role.java#consommeUneLicenceDIntervenant()`,
  `domain/protocole/Parametre.java` (codes LOINC en dur), `domain/intervention/TypeIntervention.java`
  (libellés en dur). 52 énumérations, ~35 métier (06_ecarts §3.2).
- **Manque** : `DeclarationDeTypeReferentiel` portée par le `DescripteurDeModule` (06 §6.2) : `cle`,
  `portee` (PLATEFORME/TENANT), `hierarchique`, `parent_type_cle` (liste dépendante),
  `schema_attributs` (JSON Schema : types, obligatoires, bornes). Port de domaine
  `LectureDeReferentiel` exposant `attribut(valeurId, cle)` typé — jamais `code()`.

## 3. Règles métier

- **RG-201-1** Toute liste métier est un type de référentiel déclaré par un module; une énumération Java métier dans `domain/` échoue au test ArchUnit (liste blanche d'énumérations techniques).
- **RG-201-2** Le schéma d'attributs est un JSON Schema; chaque valeur est validée à l'écriture (`AttributsInvalides`).
- **RG-201-3** Ajouter un attribut **optionnel** est compatible; ajouter un attribut **obligatoire** exige un défaut déclaré, appliqué aux valeurs existantes au démarrage.
- **RG-201-4** Le code ne lit que des attributs déclarés; lire une clé non déclarée lève `AttributNonDeclare` (erreur de programmation détectée en test).
- **RG-201-5** Un type de portée PLATEFORME n'est éditable que par le super-admin; TENANT par l'admin du tenant.
- **RG-201-6** Un type n'est visible d'un tenant que si son module y est actif.

## 4. Données

| Table | Colonnes |
|---|---|
| `type_referentiel` | `cle` PK, `module_cle`, `portee`, `hierarchique`, `parent_type_cle`, `schema_attributs` jsonb, `retiree_a` |

Types déclarés par les modules existants (premier lot, migration US-203) :

| Type | Module | Attributs sémantiques |
|---|---|---|
| `profession` | `identite` | `est_soignante` bool |
| `type-intervention` | `telesurveillance` / `sad-*` | `code_iclsc` texte, `compte_comme_visite` bool |
| `niveau-alerte` | `telesurveillance` | `rang_gravite` entier, `exige_accuse` bool |
| `parametre-clinique` | `telesurveillance` | `loinc` texte, `unite_ucum` texte, `decimales` entier |
| `categorie-allergie`, `criticite`, `voie-administration`, `voie-temperature`, `source-medication`, `type-consultation`, `niveau-urgence` | `dossier-sante` | `snomed` texte; `criticite` : `rang` entier |
| `famille-appareil` | `parc` | `modele_requis` bool |
| `type-portee` | `identite` | `niveau` entier (tenant > installation > territoire > équipe > relation) |
| `type-unite` | `organisation` | `accepte_membres` bool, `peut_contenir` liste de clés |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/admin/referentiels` | `referentiel.administrer` | referentiel | — (types des modules actifs, avec schéma) |
| GET | `/api/plateforme/referentiels` | `plateforme.administrer` | plateforme | — (types PLATEFORME) |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Développeur | Événement début | Déclarer le type dans le descripteur du module | — | code | — | 2 |
| 2 | Système | Tâche service (démarrage) | Valider le JSON Schema, appliquer défauts aux valeurs existantes | — | écrit `type_referentiel`, valeurs | — | 3 |
| 3 | Système | Passerelle XOR | Schéma valide ? | — | — | — | 4 / Fin erreur |
| 4 | Admin tenant | Tâche utilisateur | Voir le nouveau type dans l'écran Référentiels | TA-01 | lit types | `referentiel.administrer` | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Énumération métier interdite
  Étant donné une nouvelle enum "MotifAnnulation" dans domain/
  Quand la suite ArchUnit s'exécute
  Alors elle échoue en nommant la classe

Scénario: Attribut obligatoire ajouté
  Étant donné 8 valeurs "profession" existantes
  Quand le module déclare l'attribut obligatoire "est_soignante" avec défaut false
  Alors les 8 valeurs portent est_soignante = false après démarrage

Scénario: Validation à l'écriture
  Quand une valeur de "niveau-alerte" est enregistrée avec rang_gravite = "élevé"
  Alors l'erreur "AttributsInvalides" désigne le champ rang_gravite
```

## 8. Tests

- Unitaires : validation de schéma, lecture typée d'attribut — 100 %.
- ArchUnit : liste blanche des énumérations (`ProtocoleTransport`, `FormatMessage`, `DecodeurZclIasZone`, `SecondFacteur`, états des moteurs).
- Contrat : `LectureDeReferentiel` (JPA + double, mêmes erreurs). PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus query "profession soignante"     # usages de Profession.estSoignante()
gitnexus context Profession               # mobile contrats.ts : 20 symboles impactés (MEDIUM)
gitnexus detect-changes
```

Limite : l'index ne résout pas les énumérations Java (`impact` → UNKNOWN); décompte par grep dans 06_ecarts §3.2.

## 10. Risques et questions ouvertes

- Frontière capacité / donnée : les états des **moteurs** (brouillon/publié d'un formulaire) restent en code (ADR-0004).
- ADR requis : ADR-0004, ADR-0006.
