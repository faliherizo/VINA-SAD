# Cas e2e — US-605 : tracé de la route exécutée comparé au planifié

- **Exigence** : Devis 6.6 (« conserve la route planifiée, la route exécutée et les motifs des écarts »). ADR-0207.
- **Écran** : `/routes`, compte « pilote » : « Optimiser les routes », bascule « Route exécutée », « Comparer au
  réalisé ».
- **Données** : `e2e/donnees/trace-de-la-route-executee.json`; la doublure `librairie/routes-simulees.ts` tient le
  plan; le scénario remplace la réponse de `GET /api/planification/equipes/*/routes/execution` pour fixer le réglage
  `traceDeLaRouteExecutee` (éteint, puis allumé, avec ou sans positions).
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 24 px, aux largeurs 360 (Samsung S21), 390, 768, 1280 et 1680. Les deux tracés se
  distinguent par le motif du trait (plein, pointillés) et par une légende écrite, jamais par la seule couleur; le
  dessin porte un résumé textuel (`role="img"`).
- **Statut** : écrit, **non exécuté** (une passe e2e longue occupait la machine lors de la livraison).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-605-E1 | Réglage éteint (par défaut) : `traceRecueillie` faux | « Comparer au réalisé » | le tableau « Route exécutée de inf.tremblay » paraît; le message « Le tracé de la route exécutée n'est pas recueilli : l'établissement ne l'a pas activé… » est affiché; aucune figure « Tracé de la route de inf.tremblay » |
| CE-605-E2 | Réglage allumé, cinq positions relevées pendant la tournée | « Comparer au réalisé » | la figure « Tracé de la route de inf.tremblay » montre les deux tracés; légende « Trait plein : route planifiée » et « Pointillés : route exécutée »; le dessin a pour nom accessible « 5 position(s) relevée(s) pendant la tournée de inf.tremblay, de 08:47 à 11:18. »; le message « non recueilli » est absent |
| CE-605-E3 | Réglage allumé, aucune position pendant la tournée | « Comparer au réalisé » | la figure ne dessine que la route planifiée; son nom accessible dit « Aucune position relevée pendant la tournée de inf.tremblay : seule la route planifiée est dessinée. » |
