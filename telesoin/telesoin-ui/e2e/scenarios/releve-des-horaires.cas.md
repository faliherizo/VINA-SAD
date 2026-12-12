# Cas e2e — Relevé quotidien des horaires (Devis 17.6, US-622, ADR-0230)

- **Exigence** : l'organisme récupère chaque jour, sans intervention, les horaires en vigueur et planifiés dans un
  format exploitable sans la solution. Deux interfaces s'y rattachent : l'écran **Clients externes**, où
  l'administration accorde le scope `telesoin.horaires.relever` au client de relevé, et la **page HTML hors ligne**
  que le client dépose chez l'organisme (`telesoin/outils/releve-des-horaires/html.mjs`).
- **Écrans** : `/clients-externes` (compte « administration », API simulée par `librairie/clients-externes-simules.ts`)
  et la page `releve.html` rendue depuis `e2e/donnees/releve-des-horaires.json` (trois jours, un rendez-vous déplacé,
  un annulé sans usager, une carte aux textes très longs). Données fictives.
- **Contrôles à chaque largeur** (360, 390, 768, 1280, 1680) : axe-core sans violation (WCAG 2.2 AA, SGQRI 008 3.0),
  aucun débordement horizontal, aucun recouvrement, aucun texte recouvert; cibles ≥ 24 px à l'écran d'administration
  (comme `clients-externes.spec.ts`) et ≥ 44 px dans la page du relevé, destinée aussi au terrain. La page du relevé
  est éprouvée en thème clair et en thème sombre.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-RH-01 | Écran « Clients externes », scope au catalogue | Enregistrer `releve-des-horaires`, compte `svc.releve`, cocher le seul scope « telesoin.horaires.relever » | la région du client affiche le scope et son libellé; aucun autre scope; l'état est conforme à chaque largeur |
| CE-RH-02 | Page `releve.html`, thème clair | Ouvrir la page | titre de niveau 1 avec l'établissement; résumé « 4 rendez-vous »; sommaire de trois jours; une section titrée par jour; la visite de Louise porte 09:00–09:45, Julie Tremblay, l'adresse et la tâche |
| CE-RH-03 | Même page | Activer le lien du sommaire « mardi 15 décembre 2026 » au clavier | le titre du jour devient la cible (`:target`), sans quitter la page |
| CE-RH-04 | Même page, thème sombre | Rejouer les contrôles | axe-core sans violation (contrastes du thème sombre), même mise en page |
| CE-RH-05 | Relevé vide | Ouvrir la page | « Aucun rendez-vous dans la fenêtre relevée. », pas de sommaire, conforme |
