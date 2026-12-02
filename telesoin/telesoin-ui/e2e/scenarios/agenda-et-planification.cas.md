# Cas e2e — US-575 : agenda et planification (E09), occurrence dans l'adresse

- **Exigence** : Devis 5.2, 5.3, 5.4, 5.5, 5.8 et 5.11 (et 6.7 pour les anomalies); maquette E09, question Q-E01-2
  (« « Régler » une anomalie ouvre l'agenda sur l'occurrence »); ADR-0181, note 8.
- **Écran** : `/agenda` et `/agenda?occurrence=<identifiant>` (rubrique « Agenda et tournées »); comptes
  « intervenant » et « pilote ».
- **Données** : `e2e/donnees/agenda-et-planification.json`; l'agenda, les équipes, les gestes et la lecture d'une
  occurrence viennent de la doublure `librairie/planification-simulee.ts` (point d'entrée nouveau :
  `GET /api/planification/occurrences/{occurrence}`); le relevé des anomalies de l'équipe est servi par le scénario.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; l'état d'une occurrence (« Non assignée »,
  « Annulée », « Déplacée », « Avertissement accepté ») est écrit, jamais porté par la seule couleur ni le seul motif.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-575-01 | Compte « intervenant », `/agenda` | — | `h1` « Agenda »; groupe « Affichage » : « Semaine » `aria-pressed="true"`; aucune « Agenda de », aucun « Planifier une intervention »; une région par jour, la colonne du mardi tient la visite de Sophie Boucher, bouton au nom complet (heures, usager, service, mode) |
| CE-575-02 | CE-575-01 | Tab jusqu'à la visite, Entrée | panneau « Occurrence choisie : Soins infirmiers » dans le flux, focus sur son titre (`h2`); le bloc porte `aria-current="true"`; l'adresse devient `/agenda?occurrence=<visite>`; « Service rendu » présent, aucun geste de planification |
| CE-575-03 | Panneau ouvert | « Fermer » (ou Entrée sur le bouton) | panneau retiré; l'adresse redevient `/agenda`; le focus revient au bloc de la visite |
| CE-575-04 | Compte « pilote », `/agenda`, « Agenda de » : « Une équipe », équipe « Soutien à domicile Est », « Jour », « Suivant » | — | colonnes « À assigner » (bordure tiretée), « inf.gagnon », « inf.tremblay », « pilote.clinique », chacune nommée avec son nombre d'interventions et ses heures prévues; la rencontre dit « Non assignée » |
| CE-575-05 | Agenda de l'équipe | — | carte « Anomalies de planification » : « Sans intervenant 2026-11-24 à 13:00 » et « Régler » au nom « Régler l'anomalie du 2026-11-24 à 13:00 : ouvrir l'occurrence » |
| CE-575-06 | CE-575-05 | « Régler » | panneau de la rencontre, focus sur son titre, adresse `?occurrence=<rencontre>`; la journée du 24 novembre de l'équipe est affichée |
| CE-575-07 | Panneau de la rencontre | « Annuler », motif, « Annuler l'occurrence » | « Occurrence annulée. » annoncé (`role="status"`); le panneau dit « État Annulée : <motif> »; le bloc est barré et dit « Annulée : <motif> »; le focus revient au titre du panneau |
| CE-575-08 | Compte « pilote », `/agenda` | « Planifier une intervention » | `aria-expanded="true"`; formulaire inséré sous l'en-tête, trois groupes « Quoi », « Pour qui et où », « Quand »; focus dans « Équipe responsable »; aucun dialogue |
| CE-575-09 | CE-575-08 rempli (équipe, Téléconsultation, Soins infirmiers, Urgente, « En ligne », 2026-11-25) | « Planifier » | « Intervention planifiée. » annoncé; formulaire retiré; focus sur « Planifier une intervention »; à l'agenda de l'équipe, la téléconsultation paraît le mercredi (non assignée, elle n'est à l'agenda de personne) |
| CE-575-10 | Compte « pilote », `/agenda?occurrence=<rencontre>` (lien gardé) | — | journée du 24 novembre de l'équipe, panneau de la rencontre, focus sur son titre |
| CE-575-11 | Compte « intervenant », `/agenda?occurrence=<rencontre>` (elle n'y participe pas) | — | alerte « L'occurrence demandée est introuvable, ou hors de votre portée. »; adresse `/agenda`; sa semaine affichée |
| CE-575-12 | Compte « pilote », `/accueil`, carte « Anomalies de planification » du tableau de coordination servie par le scénario | « Régler » | arrivée sur `/agenda?occurrence=<rencontre>`, panneau de la rencontre ouvert, focus sur son titre |
