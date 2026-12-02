# Cas e2e — US-572 : onglet Plans de l'espace de l'usager

- **Exigence** : Devis 4.2, 4.8 et 4.11, addenda 1 Q18 (PSI partagé en lecture seule), Q19 (plan remis en PDF), Q25
  (circuit de signatures par étapes); maquette E08; ADR-0181, note 5.
- **Écrans** : `/usagers/{usager}/plans`, `/usagers/{usager}/plans?plan={plan}`, l'ancienne adresse
  `/plans-d-intervention?usager={usager}&plan={plan}` (qui y renvoie) et la carte « Plans en vigueur » de l'aperçu;
  compte « intervenant ».
- **Données** : `e2e/donnees/onglet-plans.json` — l'usager fictif « Boucher, Sophie » et son « PTI — soins de plaie »
  des doublures des plans et des signatures (`librairie/plans-d-intervention-simule.ts`,
  `librairie/signatures-simulees.ts`). Aucun point d'entrée nouveau.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; l'étape du circuit est écrite, jamais portée
  par la seule couleur.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-572-01 | Onglet Plans, compte « intervenant » | — | `h2` « Plans »; le nom est le seul `h1` (bandeau); aucune recherche d'usager ni « Ciblage des types de plan »; navigation « Sections de l'onglet Plans » avec le seul lien « Plans de l'usager »; le PTI listé dit « Version 2 en vigueur » et « Signature de la version 2 : Étape 1 sur 2 : signature de l'auteur, attendue » |
| CE-572-02 | Liste des plans | « Lire le plan PTI — soins de plaie » | le focus est sur le titre du plan; le bouton est marqué `aria-current="true"`; les liens d'ancrage deviennent : Plans de l'usager, Plan affiché, Circuit de signatures, Remise à l'usager, Chronologie des versions |
| CE-572-03 | Plan affiché | lien « Remise à l'usager » | l'adresse prend `#remise-du-plan`; le focus est sur « Remettre le plan à l'usager » |
| CE-572-04 | Plan affiché | lien « Circuit de signatures » | le focus est sur le titre « Signature » du panneau, qui liste le circuit en mots |
| CE-572-05 | Adresse `…/plans?plan={plan}` | ouverture directe | le plan nommé est affiché, sans geste |
| CE-572-06 | Ancienne adresse `/plans-d-intervention?usager=…&plan=…` | ouverture directe | renvoyée vers `/usagers/{usager}/plans?plan={plan}`, le plan affiché |
| CE-572-07 | Aperçu, carte « Plans en vigueur » | « Ouvrir les plans » | ouvre `/usagers/{usager}/plans` |
| CE-572-08 | Téléphone (390 px), plan affiché | — | les liens d'ancrage passent à la ligne, aucun défilement horizontal; cibles ≥ 44 px |
