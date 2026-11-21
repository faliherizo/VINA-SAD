# Cas d'essai — US-419 (lot B4) : export complet du dossier d'un usager (application)

- **Exigence** : Devis 3.8 — « La SOLUTION permet l'export complet du dossier selon les droits, les formats et
  les règles d'archivage de l'ÉTABLISSEMENT. »; FONC-T01 (portée d'équipe); ADR-0031 (extraction journalisée).
- **Objet essayé** : `ExporterLeDossier.exporter` (ADR-0054), sur les sources de la chronologie du dossier
  (ADR-0042) branchées sur des doubles en mémoire; le producteur de l'archive est une doublure qui retient le
  dossier qu'on lui confie.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/chronologie/export-du-dossier.feature`.

Instant fixe : le 19 novembre 2026, midi UTC; établissement au fuseau America/Toronto.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une note, une version de plan, un problème de santé au dossier | Le pilotage exporte le dossier | Les trois rubriques incluses; les fiches de formulaire exclues faute de droit (le pilotage n'en remplit pas); les pièces jointes dites non tenues | Sources lues sous leurs propres droits, exclusions nommées |
| CE-02 | Une demande de services; le module « demandes » inactif | Le pilotage exporte le dossier | Les demandes exclues, raison « module inactif » | Un module inactif n'est pas lu, et c'est dit |
| CE-03 | Une intervenante sans la permission d'exporter | Elle exporte le dossier | Refus d'accès; aucune archive produite | Refus par défaut |
| CE-04 | Un usager d'un autre établissement | Le pilotage exporte le dossier | Introuvable; aucune archive produite | Cloisonnement par établissement |
| CE-05 | Une personne dont la permission d'exporter est limitée à ses équipes, aucune ne suivant l'usagère | Elle exporte le dossier | Refus d'accès | Portée d'équipe (FONC-T01) |
| CE-06 | Tout export | Exporter | L'acte « export du dossier d'un usager » est journalisé, clinique | Extraction journalisée (16.13, ADR-0031) |
