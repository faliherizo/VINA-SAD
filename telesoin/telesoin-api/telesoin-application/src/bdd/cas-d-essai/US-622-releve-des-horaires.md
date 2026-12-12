# Cas d'essai — US-622 : relever les horaires en vigueur et planifiés (application)

- **Exigence** : Devis **17.6** (ajouté par l'addenda no 3) — l'organisme récupère automatiquement, au moins une fois
  par 24 heures, l'ensemble des horaires de rendez-vous en vigueur et planifiés, incluant les affectations, les dates,
  les heures, l'adresse des clients et les tâches associées. Sécurité : refus par défaut, cloisonnement par
  établissement (ADR-0090). Voir ADR-0231.
- **Objet essayé** : `ReleverLesHoraires.relever` et sa mise en forme (`MiseEnFormeDuReleve`), sur les doubles en
  mémoire `ReleveEnMemoire` (horaires et tâches), `DepotsEnMemoire.Usagers` et `FicheUsagerEnMemoire.Fiches`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/releve-des-horaires.feature`.
- **Aujourd'hui** : vendredi 11 décembre 2026, 10 h à Québec (America/Toronto).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite de Louise samedi 12 décembre 09:00–09:45, assignée à inf.a (Julie Tremblay); Louise vit au 12, rue des Érables (lieu de prestation); une tâche ouverte « Renouveler l'ordonnance » | Le client autorisé relève sans rien préciser | Un rendez-vous : 2026-12-12, 09:00–09:45, PREVU, inf.a « Julie Tremblay », adresse « 12, rue des Érables, Québec (QC), G1R 2B5 », la tâche | Affectations, dates, heures, adresse, tâches (17.6) |
| CE-02 | Aucune demande précise | Le client relève | Fenêtre du 2026-12-10 au 2026-12-25 | La veille et les quatorze jours qui suivent, par défaut |
| CE-03 | Visite de Louise annulée lundi | Le client relève | Le rendez-vous y est, statut ANNULE | Ce qui n'aura pas lieu se sait aussi |
| CE-04 | Visite d'un autre établissement le même jour | Le client relève | Elle n'y est pas | Cloisonnement par établissement |
| CE-05 | Trois visites | Le client relève par pages de deux | Page 1 : deux rendez-vous, une page suivante; page 2 : un, plus de suite | Pagination à ordre total |
| CE-06 | — | Une autorisation accordée par un autre établissement est présentée | Refus d'accès | Aucun relevé sans l'octroi de l'établissement |
| CE-07 | — | Le client demande du 2026-01-01 au 2026-12-31 | Refus : 93 jours au plus | Fenêtre bornée |
