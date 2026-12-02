# Cas e2e — gabarits de plan (Devis 4.2, point ambigu 4.2, US-536 et US-537, ADR-0142)

Écran : `/plans-d-intervention` — section « Gabarits de plan » (pilotage) et formulaires du plan (intervenante).
Données : `e2e/donnees/gabarits-de-plan.json`; fichier importé : `telesoin/gabarits-de-plan/pti-oiiq.json`, tel que
livré dans le dépôt. Doublure de l'API : `e2e/librairie/plans-d-intervention-simule.ts` (aucun gabarit semé).

Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, cibles d'au
moins 44 px (24 px quand l'avis d'erreur commun est affiché), aux quatre largeurs (390, 768, 1280, 1680).

| Cas | Compte | Gestes | Attendu | États éprouvés |
|---|---|---|---|---|
| E2E-01 | pilote | Ouvrir « Types et gabarits de plan » (`/parametrage/types-de-plan`, US-579) | « Aucun gabarit importé : chaque type de plan est en forme libre. » | Gabarits — rien de semé |
| E2E-02 | pilote | Choisir `pti-oiiq.json` | Aperçu : version 1, « Première version », rubriques et champs, « à confirmer » | Gabarits — aperçu |
| E2E-03 | pilote | Importer cette version, puis l'activer pour le PTI | La version figure à la liste; le PTI « Suit « … », version 1. » | Gabarits — activé |
| E2E-04 | intervenante | Ouvrir un plan, type PTI | Les rubriques « Constats de l'évaluation (obligatoire) » et « Suivi clinique — directives infirmières » s'affichent; aucun élément | Plan normé — ouverture |
| E2E-05 | intervenante | Inscrire une directive seulement, enregistrer | Refus « « Constats de l'évaluation » est obligatoire » sous le formulaire | Plan normé — refus |
| E2E-06 | intervenante | Ajouter le constat, enregistrer | Le plan relu nomme le gabarit, le constat n° 1, « Ouverte » | Plan normé — lu |
| E2E-07 | intervenante | Réviser : résoudre le constat 1, cesser la directive 1, inscrire un second constat; comparer 1 et 2 | « Close : Constats de l'évaluation, n° 1 », « Close : Suivi clinique — directives infirmières, n° 1 », « Inscrite : Constats de l'évaluation, n° 2 » | Plan normé — révision, comparaison |
