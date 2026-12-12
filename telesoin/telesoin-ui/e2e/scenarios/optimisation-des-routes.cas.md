# Cas e2e — US-635 (b) : « Optimiser les routes »

- **Exigence** : Devis 6.1, 6.7; ADR-0062 (OSRM, VROOM, géocodeur au format Nominatim). Défaut signalé le
  2026-12-12 sur la démonstration OVH : le bouton affichait une erreur générique (500 — OSRM refusait une table de
  moins de deux points, un jour sans quart).
- **Écran** : `/routes`, compte « pilote ».
- **Données** : `e2e/donnees/optimisation-des-routes.json`; doublure de planification `librairie/routes-simulees.ts`
  (succès); le service cartographique indisponible est simulé par une réponse 503 `routes-indisponibles`, celle que
  rend `GestionnaireErreurs` pour `MoteurDeRoutesIndisponible`. Aucun point d'entrée nouveau.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 360, 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-635-01 | `/routes`, doublure de planification | « Optimiser les routes » | état « Version 1 — Optimisation »; section « Route de inf.tremblay »; aucun message `role="alert"`; le bouton devient « Relancer l’optimisation » |
| CE-635-02 | Plan affiché, service cartographique indisponible (503) | « Relancer l’optimisation » | un message `role="alert"` dit « Le service cartographique ne répond pas » et quoi faire (« à la main dans l'agenda »); le focus est sur le message; lien « Planifier à la main dans l'agenda » vers `/agenda`; le plan non optimisé (« Version 1 — Optimisation ») reste affiché; aucune bannière d'erreur générique; le bouton reste actif |
| CE-635-03 | Message affiché | « Planifier à la main dans l'agenda » | adresse `/agenda` |
