# ADR-0014 — Format du paquet de réversibilité

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-303, US-304

## Contexte et problème

Contrat 10.06 : extraction remise dans les **30 jours** suivant l'expiration, format **lisible,
exploitable et couramment utilisé**. 10.09 : accès libre aux données sans contrepartie. 10.23.03 d) vi) :
transmission sur demande en format **structuré** couramment utilisé. Écarts **G-41**, **G-42** :
`telesoin` n'offre qu'une extraction **pseudonymisée** d'évaluation (`domain/evaluation/JeuDeDonnees`).

## Facteurs de décision

- Lisible par l'établissement sans le logiciel du fournisseur.
- Complet : données, historiques, référentiels, définitions de formulaires/workflows, pièces jointes, journaux.
- Intégrité vérifiable.
- Réimportable dans une autre solution.

## Options envisagées

1. **Archive : JSON Lines par entité + CSV UTF-8 « à plat » + dictionnaire de données (Markdown/JSON Schema) + `manifeste.json` (empreintes SHA-256, volumes) + pièces jointes d'origine** (retenue).
2. Copie de la base PostgreSQL (`pg_dump`).
3. FHIR R4 uniquement (Bundle).
4. Excel.

## Décision

Option 1, produite par tenant, chiffrée, remise par canal approuvé, téléchargement journalisé. Les
valeurs de référentiel sont exportées avec code, libellés, attributs et codes externes; chaque donnée
garde l'`id` et le libellé résolu. Un export FHIR R4 (Patient, Encounter, Observation, CarePlan…) est un
complément optionnel si le Devis l'exige.

Option 2 écartée : dépend du schéma et du moteur du fournisseur, contient d'autres tenants (base
partagée, ADR-0001). Option 3 : ne couvre pas la configuration ni l'audit. Option 4 : limites de volume.

## Conséquences

**Positives** : test de réversibilité réalisable dès les premières versions (test de réimport).
**Négatives** : dictionnaire à maintenir à chaque évolution du modèle (vérifié en CI).

## Conformité

- Test : chaque table de tenant apparaît dans le dictionnaire et l'export (comparaison avec `information_schema`).
- Test : les empreintes du manifeste correspondent aux fichiers.
- Test de réimport dans une base vide : comptages identiques.

## Liens

ADR-0015 · US-303, US-304.
