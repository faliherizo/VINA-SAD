# Cas e2e — US-577 : services rendus et conciliation (E12), file des écarts

- **Exigence** : Devis 5.6, 7.1 à 7.6 et 9.1; maquette E12; ADR-0181, note 10. Question Q-E12-1 (place des formats de
  factures) non tranchée : « Formats des factures » reste à son adresse, hors de la page.
- **Écran** : `/services-rendus`, `/services-rendus?occurrence=<identifiant>`, `/services-rendus/corrections`,
  `/services-rendus/suivi-des-interventions`, `/services-rendus/factures-des-prestataires` (rubrique « Services
  rendus »); compte « pilote ».
- **Données** : `e2e/donnees/services-rendus-et-conciliation.json`; la file, les occurrences, les corrections et les
  décisions viennent de la doublure `librairie/services-rendus-simules.ts` (aucun point d'entrée nouveau).
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; chaque écart écrit en mots, jamais porté par la
  seule couleur; tableaux à en-têtes `scope="col"`.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-577-01 | Compte « pilote », `/services-rendus` | — | `h1` « Services rendus »; navigation « Vues de la page Services rendus » : « File des écarts » (`aria-current="page"`), « Corrections à approuver (1) », « Suivi des interventions », « Factures des prestataires », chacune à son adresse |
| CE-577-02 | CE-577-01 | — | phrase « Du 2026-11-18 au 2026-11-24 : 1 occurrence(s) en écart sur 3 rapprochée(s)… » (`role="status"`); tableau légendé « Occurrences en écart du 2026-11-18 au 2026-11-24 », six en-têtes (Quand, Usager et service, Planifié, Rendu, Facturé, Écart); la rangée du 20 novembre dit « Boucher, Sophie · Soins infirmiers », « Soutien à domicile Est : inf.tremblay », « Non réalisé », la ligne facturée et ses deux écarts en toutes lettres; « Facturé sans occurrence planifiée » en second tableau |
| CE-577-03 | CE-577-02 | Tab jusqu'à « Voir l'occurrence du 2026-11-20 10:00 », Entrée | panneau « Occurrence choisie » dans le flux (à côté du tableau à 1280 et 1680, dessous à 390 et 768), focus sur son titre; la rangée porte `aria-current="true"`; l'adresse devient `/services-rendus?occurrence=<visite passée>`; le panneau montre « Ce qui était prévu », les écarts et les versions, et la correction en attente se tranche |
| CE-577-04 | CE-577-03 | « Fermer » | panneau retiré; l'adresse redevient `/services-rendus`; le focus revient au bouton de la rangée |
| CE-577-05 | `/services-rendus?occurrence=<visite passée>` (lien gardé) | — | panneau ouvert, focus sur son titre; « Ouvrir l'occurrence dans l'agenda » mène à `/agenda?occurrence=<visite passée>` |
| CE-577-06 | « Corrections à approuver (1) » | — | adresse `/services-rendus/corrections`; la correction du 2026-11-20 : en vigueur, proposée, « Par inf.tremblay — motif : … »; « Voir l'occurrence du 2026-11-20 » mène à `/services-rendus?occurrence=<visite passée>` |
| CE-577-07 | CE-577-06 | « Refuser » sans motif | alerte « Écrivez le motif du refus : il est exigé pour refuser une correction. »; le champ « Motif (obligatoire pour refuser) » porte `aria-invalid="true"` et reçoit le focus; aucun appel |
| CE-577-08 | CE-577-07 | motif écrit, « Refuser » | « Correction refusée. » annoncé (`role="status"`); « Aucune correction n'attend d'approbation. »; la vue dit « Corrections à approuver (0) » |
| CE-577-09 | `/suivi-des-interventions` (ancienne adresse) | — | redirigée vers `/services-rendus/suivi-des-interventions`; un seul `h1` « Services rendus »; la vue « Suivi des interventions » porte `aria-current="page"`; le décompte par état s'affiche |
| CE-577-10 | `/factures-des-prestataires` (ancienne adresse) | — | redirigée vers `/services-rendus/factures-des-prestataires`; un seul `h1`; « Choix du prestataire » présent; « Formats des factures » reste offert par le rail (Q-E12-1) |
