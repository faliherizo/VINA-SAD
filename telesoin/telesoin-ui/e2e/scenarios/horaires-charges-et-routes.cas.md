# Cas e2e — US-576 : horaires, charges et continuité (E10); routes et carte (E11)

- **Exigence** : Devis 5.1, 5.4, 5.5, 5.9 à 5.12, 2.7 et 6.1 à 6.7; maquette E10 et E11; ADR-0181, note 9.
- **Écrans** : `/disponibilites-de-l-equipe`, `/horaires`, `/mon-horaire`, `/charge-de-travail`, `/charges-de-cas`,
  `/continuite`, `/changements-de-situation` (rendus par la page « Horaires, charges et continuité », chacun à son
  adresse) et `/routes`; comptes « pilote » (toutes les vues) et « intervenant » (« Mon horaire » seul).
- **Données** : `e2e/donnees/horaires-charges-et-routes.json` — l'équipe fictive « Soutien à domicile Est », l'absence
  « Formation » de `inf.tremblay` le 2026-11-24 (doublure des horaires, `librairie/horaires-simules.ts`), les
  changements de situation de la doublure des interfaces, le plan de routes de la doublure de planification. Aucun
  point d'entrée nouveau.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; l'onglet et la vue actifs sont dits par
  `aria-current`, la graisse et le trait, jamais par la seule couleur; la carte n'est jamais la seule voie.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-576-01 | `/charge-de-travail`, compte « pilote » | — | navigation « Horaires, charges et continuité » : « Horaires et disponibilités », « Charges » (`aria-current="page"`), « Continuité »; navigation « Vues de l’onglet Charges » : « Charge de travail » (`aria-current="page"`), « Charges de cas »; un seul `h1` « Charge de travail »; panneau « Absences et continuité » après le contenu |
| CE-576-02 | Panneau | — | « Absences de la semaine du 2026-11-23 au 2026-11-29 »; `inf.tremblay` et son absence du mardi; lien « Remplacer inf.tremblay » vers `/continuite`; « Transférer une charge », « Suspendre des services », « Changements de situation à décider : n » |
| CE-576-03 | Onglet « Horaires et disponibilités » | lien de l'onglet | adresse `/disponibilites-de-l-equipe`; vues « Semaine de l’équipe » (page), « Horaires des intervenants », « Mon horaire »; le panneau reste |
| CE-576-04 | Onglet « Continuité » | lien de l'onglet | adresse `/continuite`; vues « Remplacer, suspendre, transférer » (page), « Changements de situation »; aucun panneau |
| CE-576-05 | Panneau | « Remplacer inf.tremblay » | adresse `/continuite`, « Remplacer un intervenant » visible |
| CE-576-06 | Compte « intervenant », `/mon-horaire` | — | aucune navigation d'onglets; `h1` « Mon horaire »; aucun panneau |
| CE-576-07 | `/routes`, compte « pilote » | « Optimiser les routes » | section « Route de inf.tremblay — n visite(s), … km, trajet … min » (bouton `aria-expanded="true"`); tableau « Séquence de la route de inf.tremblay » clos par « Retour au point de départ »; la carte (`role="img"`, nom « Carte de n route(s) de l'équipe …; la liste qui précède en donne le détail. ») suit la liste et les interventions non affectées dans le DOM; légende « Route de inf.tremblay — trait plein, n visite(s) » |
| CE-576-08 | Route | clic sur le titre de la route | `aria-expanded="false"`, le tableau se masque; second clic : il revient |
| CE-576-09 | Plan | « Masquer la carte » | la carte disparaît (`aria-expanded="false"`), la liste reste intacte; « Afficher la carte » la rend |
| CE-576-10 | Largeur 390 | rechargement après optimisation | la carte attend « Afficher la carte » (`aria-expanded="false"`); chaque visite est une fiche (« Rang : 1 », « Lieu : … ») |
| CE-576-11 | Plan | « Route exécutée » | bouton `aria-pressed="true"`; « Comparer au réalisé » visible; l'application aux assignations et la liste du plan ne sont plus affichées; « Plan » les rend |
| CE-576-12 | Visite verrouillée | verrou « inf.tremblay » puis relance | la rangée dit « Verrouillée chez inf.tremblay » en mots |
