# Cas d'essai — US-507 : export complet du dossier, sans plafond et avec ses pièces jointes (application)

- **Exigences** : Devis 3.8 — « La SOLUTION permet l'export complet du dossier selon les droits, les formats et
  les règles d'archivage de l'ÉTABLISSEMENT. »; 22.2 (formats documentés et exploitables); 3.7 (pièces jointes
  selon les droits); 16.13 (extraction journalisée).
- **Décision** : ADR-0130 (export complet : lecture page après page, pièces jointes, mémoire bornée).
- **Objet essayé** : `ExporterLeDossier` sur les sources de la chronologie (ADR-0042) et la vraie source des pièces
  jointes `PiecesJointesAuDossier`, branchées sur des doubles en mémoire; pièces déposées par `JoindreAuDossier`
  (chiffrées par la clé de l'établissement). Le producteur est une doublure qui retient le dossier et en lit chaque
  contenu livré, comme le ferait l'archive.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/chronologie/export-complet-du-dossier.feature`.

Instant fixe : le 19 novembre 2026, midi UTC; établissement au fuseau America/Toronto.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | 250 mesures, 45 alertes, 45 consultations, 15 synthèses au dossier de santé | Le pilotage exporte le dossier | Toutes y sont : au-delà des plafonds d'écran (60, 30, 30, 10) et d'une page de lecture (200) | Export complet, sans troncature (ADR-0130) |
| CE-02 | Une photo et un résumé déposés; le résumé retiré (« Mauvais usager ») | Le pilotage exporte le dossier | Deux pièces décrites; seule la photo est livrée, contenu identique à celui déposé; le contenu du résumé n'est jamais lu | Pièces selon les droits; une pièce retirée n'est pas livrée |
| CE-03 | Une photo déposée; la personne qui exporte n'a pas la permission de consulter les pièces jointes | Elle exporte le dossier | Les pièces jointes sont exclues pour « droit manquant »; le reste du dossier est exporté | Refus par défaut, par rubrique |
| CE-04 | Une photo déposée | Le paquet de l'établissement emporte le dossier en FHIR | La pièce y est désignée, son contenu n'est pas relu (le paquet le porte déjà) | Pas de double copie au paquet (ADR-0113) |
| CE-05 | Une photo déposée | Le pilotage exporte le dossier | La trace au journal dit le format et « pièces jointes livrées : 1 », sans titre ni nom de fichier | Extraction journalisée, sans renseignement de santé |
