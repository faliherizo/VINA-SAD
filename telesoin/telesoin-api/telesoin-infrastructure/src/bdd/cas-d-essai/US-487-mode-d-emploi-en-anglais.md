# Cas d'essai — US-487 : mode d'emploi servi dans la langue choisie

- **Exigence** : Devis 1.2 — l'interface servie en anglais ne montre pas, sans l'annoncer, de texte français (ADR-0122;
  WCAG 3.1.2).
- **Objets essayés** : `DepotAideRessource` (pages `aide/<langue>/modules/<module>.json`, repli français par page).
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/assistance/mode-d-emploi-dans-la-langue-choisie.feature`.
- **Autres preuves** : `DepotAideRessourceTest`, `ModeDEmploiTraduitTest` (même structure, mêmes écrans, mêmes liens et
  codes), `ModeDEmploiCouvreLaNavigationTest` (chaque langue), `AideParHttpTest`, Karma `aide.spec.ts`, e2e
  `documentation.spec.ts` (ancres en anglais) et `langue-de-l-interface.spec.ts` (CE-17).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Mode d'emploi livré | Lire en anglais | La section de `/tableau-bord` s'intitule « Population dashboard », langue `en` | Page traduite servie |
| CE-02 | Mode d'emploi livré | Lire en anglais, puis en français | Mêmes rattachements, dans le même ordre | Mêmes ancres dans chaque langue |
| CE-03 | Mode d'emploi livré | Lire dans une langue non livrée (`de`) | Les sections françaises, langue `fr` | Repli sur le français |
