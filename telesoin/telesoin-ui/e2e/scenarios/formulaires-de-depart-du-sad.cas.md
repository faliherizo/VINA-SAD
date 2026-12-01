# Cas e2e — US-566 : formulaires de départ « Risques à domicile » et « Équipements remis »

- **Exigence** : Devis 3.5 et 4.9; addenda 1, Q26 et Q29; ADR-0180.
- **Écran** : `/questionnaires` (éditeur), compte « pilote ».
- **Données** : `e2e/donnees/formulaires-de-depart-du-sad.json` — les deux séries telles que le serveur les rend, et un
  brouillon vide « Risques à domicile ».
- **Contrôles à chaque état** : axe-core sans violation, aucun débordement, aucun recouvrement, cibles ≥ 24 px, aux
  largeurs 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-F1 | brouillon « Risques à domicile » ouvert | « Partir d'une série clinique » | les deux séries, chacune avec son intention « Formulaire de l'intervenante »; « Insérer 6 question(s) » pour les risques, « Insérer 7 question(s) » pour les équipements |
| CE-F2 | séries dépliées | « Insérer 6 question(s) » (Risques à domicile) | la série est insérée : six questions au brouillon, la première « Date de l'évaluation des risques », l'aide des consignes d'accès rappelle de n'inscrire « ni code de porte » |
