# Cas d'essai — US-583 : règles de travail paramétrables (domaine)

- **Exigence** : Devis 5.1 (horaires, quarts) et 5.3 (conflits d'horaire signalés). Origine : réponses
  d'Urgences-santé (26-015-DO, addenda 7, Q8 et Q15; addenda 4, convention art. 14.06 et 16.02) — repos minimal entre
  deux journées, heures maximales par jour et par semaine, selon l'établissement et le groupe; un écart est signalé,
  jamais imposé en silence.
- **Objet essayé** : `ReglesDeTravail`, `ControleDeLAssignation.controler` (nature `REGLE_DE_TRAVAIL`, preuve
  `EcartALaRegleDeTravail`) (ADR-0185).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/planification/regles-de-travail.feature`.
- **Sémantique** : le temps de travail d'un intervenant est la somme de ses occurrences actives (et de celles qu'on
  lui assigne dans le même geste), comptées au **jour de leur début**, au fuseau de l'établissement; la semaine va du
  lundi au dimanche; le repos est l'écart entre la fin de la dernière occurrence d'un jour précédent et le début de la
  première du jour visé (et, symétriquement, avec le jour suivant). Une règle à zéro n'existe pas.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-583-01 | Aucune règle; 13 h déjà prévues le mardi | Contrôler une visite de 1 h le mardi | Aucun conflit | Sans règle, rien n'est contrôlé |
| CE-583-02 | Maximum 8 h par jour; 7 h 30 déjà prévues le mardi | Contrôler une visite de 1 h le mardi | Un conflit REGLE_DE_TRAVAIL, avertissement : « HEURES_PAR_JOUR », 8 h 30 constatées, limite 8 h, dépassement 30 min | Heures maximales par jour |
| CE-583-03 | Maximum 40 h par semaine; 39 h prévues du lundi au jeudi | Contrôler une visite de 2 h le vendredi | Écart « HEURES_PAR_SEMAINE », 41 h, dépassement 1 h | Heures maximales par semaine (lundi à dimanche) |
| CE-583-04 | Repos minimal 12 h; une occurrence finit lundi à 22 h | Contrôler une visite mardi à 7 h | Écart « REPOS_MINIMAL », 9 h de repos, manque 3 h | Repos entre deux journées (jour précédent) |
| CE-583-05 | Repos minimal 12 h; une occurrence commence mercredi à 6 h | Contrôler une visite mardi de 20 h à 21 h | Écart « REPOS_MINIMAL », 9 h | Repos avec le jour suivant |
| CE-583-06 | CE-583-02, règle de l'établissement « règle de travail : bloquer » | Contrôler | Gravité BLOCAGE, levable par dérogation (US-585) | Signaler ou bloquer, au choix de l'établissement |
| CE-583-07 | Une règle négative | Construire les règles | Refus nommé | Une règle se dit en durée positive |
