# Cas d'essai — US-615 : points d'entrée du cycle des gabarits de note (démarrage)

- **Exigence** : Devis 4.10 — « La SOLUTION permet aux administrateurs autorisés de créer, modifier, tester,
  publier, versionner et retirer les outils cliniques sans altérer les documents déjà complétés. »
- **Objet essayé** : `POST /api/interventions/gabarits/{code}/essai`, `PUT /api/interventions/gabarits/{code}`
  (publication), `GET /api/interventions/gabarits`, `GET /api/interventions/gabarits/{code}/versions`,
  `POST /api/interventions/gabarits/{code}/versions/{version}/retrait`, et leur effet sur
  `GET /api/interventions/usagers/{usager}/gabarits` et `POST /api/interventions/usagers/{usager}/brouillons`
  (ADR-0219).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/intervention/cycle-des-gabarits-de-note.feature`.

Application démarrée sur PostgreSQL (Testcontainers), identité par les en-têtes du profil `test-postgres`; chaque
scénario crée son établissement, une infirmière et un usager suivi.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun gabarit | Le pilotage essaie « VISITE » ciblé sur le contexte « DOMICILE », situation d'exemple « DOMICILE » | 200, version 1, proposée, texte d'amorce; la liste des gabarits reste vide | L'essai n'écrit rien |
| CE-02 | Aucun gabarit | Le pilotage essaie « VISITE » sans libellé | 400 | Validation à la frontière |
| CE-03 | Aucun gabarit | L'infirmière essaie « VISITE » | 403 | Permission de configurer |
| CE-04 | « VISITE » publié en version 1 | Le pilotage retire la version 1, motif « Remplacé par le protocole 2026 » | 201, motif relu; la liste dit `RETIREE` avec le motif; l'infirmière ne se le voit plus proposer; ouvrir un brouillon depuis lui répond 422 | Retrait effectif |
| CE-05 | « VISITE » publié | Le pilotage retire sans motif | 400 | Motif obligatoire, vérifié à la frontière |
| CE-06 | « VISITE » publié | Le pilotage retire à compter d'hier | 422, « passé » | Jamais rétroactif |
| CE-07 | « VISITE » version 1 retirée | Le pilotage la retire de nouveau | 422, « déjà retirée » | Un retrait ne se répète pas |
| CE-08 | « VISITE » publié | L'infirmière retire la version 1 | 403 | Permission de retrait |
| CE-09 | « VISITE » publié | Le pilotage retire la version 7 | 404 | Seule une version publiée se retire |
| CE-10 | « VISITE » version 1 retirée | Le pilotage republie, puis lit les versions | 200; versions 2 `PROPOSEE`, 1 `RETIREE` avec son retrait | Republier rend le gabarit; l'historique reste |
| CE-11 | « VISITE » publié en version 1 | L'infirmière ouvre un brouillon depuis lui, puis le pilotage retire la version 1 et l'infirmière relit son brouillon | 201 puis 200; le brouillon cite « VISITE » version 1 et garde le texte | Les documents commencés ne sont pas altérés |
| CE-12 | « VISITE » publié ici | Le pilotage d'un autre établissement retire la version 1 de « VISITE » | 404 | Cloisonnement par établissement |
