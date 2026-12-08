# Cas e2e — Mon agenda et Mon horaire en calendrier (ADR-0199)

- **Demande** (2026-12-08) : afficher Mon agenda et Mon horaire dans un calendrier.
- **Écrans** : `/agenda` (vue Semaine, compte « intervenant ») et `/mon-horaire` (couvert par
  `horaires-et-disponibilites.spec.ts`, qui contrôle aussi la grille à chaque largeur).
- **Point d'entrée** : `GET /api/planification/agenda`, simulé par `e2e/donnees/agenda-en-calendrier.json`
  (deux interventions qui se chevauchent le lundi, une brève de 15 min, une en soirée). Données fictives.
- **Contrôles à chaque largeur** (360, 390, 768, 1280, 1680) : axe-core sans violation, aucun débordement, aucun
  recouvrement, cibles ≥ 44 px.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-CAL-01 | Semaine, au large (portable, ≥ 1280 px) | — | groupe « Agenda, une colonne par jour »; 7 colonnes titrées; gouttière des heures de « 08:00 » à « 19:00 » (la soirée étire la grille) |
| CE-CAL-02 | Lundi, deux interventions de 09:00 et 09:30 | — | côte à côte, sans se recouvrir; la première commence à la hauteur du repère « 09:00 » |
| CE-CAL-03 | Lundi, intervention de 15 min | — | bloc d'au moins 44 px, nom complet dans son nom accessible |
| CE-CAL-04 | Téléphone et tablette (≤ 768 px) | — | pas de gouttière; un jour sous l'autre; chaque bloc prend la largeur de son jour |
| CE-CAL-05 | Au clavier | Tab jusqu'au premier bloc, Entrée | le bloc devient `aria-current="true"` |
