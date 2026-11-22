# Cas d'essai — US-421 et US-404 (lot D3) : plans et mesures sous les règles de consignation, ciblage des types de plan (domaine)

- **Exigences** :
  - Devis 4.1 — « La SOLUTION permet à chaque catégorie d'intervenants autorisés de documenter les
    observations, évaluations, interventions, notes et suivis relevant de son rôle et de son champ
    d'exercice. »
  - Devis 4.9 — « La SOLUTION offre des formulaires, gabarits de notes, évaluations, plans et outils
    configurables selon la profession, le rôle, le service, le programme, le territoire et le contexte
    d'intervention. »
- **Objet essayé** : `NatureDeConsignation` (`TYPE_DE_PLAN`, `PARAMETRE_DE_MESURE`), `RegleDeConsignation`,
  `CiblageDuTypeDePlan` (ADR-0056).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/exercice/consignation-des-plans-et-des-mesures.feature`.

Les champs d'exercice sont des identifiants opaques nommés par l'essai; les codes de ciblage sont des codes de
valeur de référentiel. Le domaine ne lit ni horloge ni référentiel.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CP-01 | Aucune règle pour un type de plan, ni pour un paramètre | Un compte sans champ d'exercice rédige, puis saisit | Ouvert dans les deux cas | Défaut : rien de plus n'est refusé qu'avant |
| CP-02 | Type de plan réservé au champ « infirmière » | Un compte du seul champ « travail social » le rédige | Refus d'accès : « … ne vous permet pas de rédiger ce type de plan d'intervention … » | 4.1 pour les plans, refus en clair |
| CP-03 | Paramètre réservé au champ « infirmière » | Un compte du seul champ « travail social » le saisit | Refus d'accès : « … ne vous permet pas de saisir ce paramètre pour un usager … » | 4.1 pour les mesures, refus en clair |
| CP-04 | Même paramètre réservé | Un compte du champ « infirmière » le saisit | Ouvert | Champ autorisé |
| CP-05 | Type de plan sans ciblage | Une situation inconnue | Proposé | Défaut : proposé à tous |
| CP-06 | Type ciblé : profession « INFIRMIERE », contexte « DOMICILE » | Une travailleuse sociale, sans contexte déclaré | Non proposé; motifs « profession hors de : INFIRMIERE » et « contexte d'intervention hors de : DOMICILE »; ouverture refusée | 4.9 : ciblage par dimension, motif en clair |
| CP-07 | Même ciblage | Une infirmière, à domicile | Proposé | Situation visée |
