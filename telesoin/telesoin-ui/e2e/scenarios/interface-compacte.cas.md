# Cas e2e — ADR-0195 : interface web en fenêtre compacte (Samsung Galaxy S21)

- **Exigence** : Devis 23.6; SGQRI 008 3.0 / WCAG 2.2 AA — 1.4.10, 2.1.2, 2.4.3, 2.4.11, 2.5.3, 2.5.8; maquettes
  `analyse/04_maquettes/web-mobile-s21/` (W01 à W06).
- **Formats** : S21 debout (360 × 800, fenêtre compacte) et S21 couché (800 × 360, fenêtre moyenne : tiroir, barre
  ordinaire).
- **Données** : `e2e/donnees/interface-compacte.json`; écrans servis par les doublures de l'API.
- **Contrôles à chaque état** : axe-core sans violation, aucun débordement horizontal, aucun recouvrement, aucun texte
  recouvert; cibles de la barre et du tiroir ≥ 44 px.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-195-01 | Écran connecté, S21 debout | — | la barre d'application tient en une rangée (≤ 64 px); « Menu », la recherche, les tâches, les messages et le compte gardent leur nom accessible; aucune commande de la barre sous 44 px |
| CE-195-02 | Écran connecté, S21 debout ou couché | « Menu » | `aria-expanded="true"`; le tiroir « Navigation principale » est visible, superposé; l'en-tête et le contenu sont `inert`; le focus est dans le tiroir; cibles du tiroir ≥ 44 px; axe-core sans violation |
| CE-195-03 | Tiroir ouvert | Échap | tiroir fermé, page derrière de nouveau active, focus sur « Menu » |
| CE-195-04 | Tiroir ouvert | « Fermer le menu » | tiroir fermé, focus sur « Menu » |
| CE-195-05 | Tiroir ouvert, S21 debout | — | la langue (« English ») est au pied du tiroir, non dans la barre |
| CE-195-06 | Écran à fil d'Ariane, S21 debout | — | seul le lien vers le parent est affiché |
| CE-195-07 | Site vitrine sans session, S21 debout | — | en-tête d'une rangée : marque, « Menu » (`aria-expanded="false"`), « Se connecter »; rubriques masquées |
| CE-195-08 | Site vitrine | « Menu » | `aria-expanded="true"`; les quatre rubriques sont visibles sous l'en-tête; axe-core sans violation |
| CE-195-09 | Rubriques dépliées | une rubrique | panneau replié, `aria-expanded="false"` |
| CE-195-10 | Connexion sans session, S21 debout | — | une seule marque (le sigle de la carte est masqué); champs pleine largeur; aucun débordement |
