# Cas e2e — US-584 : seuil de durée par type d'absence (continuité proposée, transfert temporaire et retour)

- **Exigence** : Devis 2.7, 5.5, 5.11 et 5.12; intention : Urgences-santé 26-015-DO, addenda 7 Q7 et addenda 8 M-12;
  ADR-0186.
- **Écran** : `/continuite` et `/continuite?intervenant=<identifiant>` (lien « Remplacer … » du panneau « Absences et
  continuité »); compte « pilote ».
- **Données** : `e2e/donnees/seuil-par-type-d-absence.json`; les propositions, les interventions, l'aperçu, le
  transfert et son retour viennent de la doublure `librairie/continuite-simulee.ts` (points d'entrée nouveaux :
  `GET /api/planification/intervenants/{intervenant}/propositions-de-continuite`,
  `POST /api/planification/transferts/{transfert}/retour`).
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; la voie proposée est écrite en toutes lettres,
  jamais portée par la seule couleur. L'état « continuité proposée » figure aussi dans `librairie/ecrans-de-la-navigation.ts`
  (espacement, focus, contraste des limites).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-584-01 | Compte « pilote », `/continuite?intervenant=inf.tremblay` | — | section « Absences de inf.tremblay et continuité proposée » : vacances de 11 jours (seuil 5) avec « transfert temporaire … du 2026-11-25 au 2026-12-04 » et « Aujourd’hui reste traité intervention par intervention »; maladie de 2 jours avec « réaffectation intervention par intervention »; « Une proposition ne fait rien »; les interventions de inf.tremblay listées |
| CE-584-02 | CE-584-01 | « Préparer le transfert temporaire de inf.tremblay du 2026-11-25 au 2026-12-04 » | « Intervenant qui part » = inf.tremblay, « À compter du » = 2026-11-25, « Jusqu’au » = 2026-12-04; focus sur « Intervenant qui reçoit »; annonce « Transfert temporaire du 2026-11-25 au 2026-12-04 préparé … » |
| CE-584-03 | CE-584-02, qui reçoit inf.gagnon, motif « Absence de l'intervenant » | « Voir l'aperçu » | aperçu « Transfert temporaire jusqu’au 2026-12-04. »; les deux interventions de la période (2026-11-25 et 2026-12-02) y figurent; rien n'est écrit |
| CE-584-04 | CE-584-03, motif d'acceptation | « Transférer » | « Charge transférée. »; la liste des transferts dit « Transfert temporaire jusqu’au 2026-12-04. » et offre « Rendre la charge de inf.gagnon à inf.tremblay » (`aria-expanded="false"`) |
| CE-584-05 | CE-584-04 | « Rendre la charge … » | formulaire de retour dans le flux (`aria-expanded="true"`), « Motif », « Précision », « Motif d’acceptation, s’il y a des avertissements »; sans motif, « Rendre » est refusé en clair |
| CE-584-06 | CE-584-05, motif choisi | « Rendre » | « Charge rendue. »; annonce « … élément(s) rendu(s) à inf.tremblay. »; le transfert se lit « …, rendu. »; le retour « Retour d’un transfert temporaire. »; plus aucun « Rendre la charge » |
| CE-584-07 | CE-584-01 | « Lister les interventions de inf.tremblay du 2026-12-14 au 2026-12-15 » | « Du » = 2026-12-14, « Au » = 2026-12-15; la liste des interventions relue pour cette période |
| CE-584-08 | Compte « pilote », `/horaires-charges-continuite` (panneau « Absences et continuité ») | « Remplacer inf.tremblay » | arrivée sur `/continuite?intervenant=inf.tremblay`, propositions affichées |
