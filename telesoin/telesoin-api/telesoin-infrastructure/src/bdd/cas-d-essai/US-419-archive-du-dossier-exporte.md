# Cas d'essai — US-419 (lot B4) : archive du dossier exporté (infrastructure)

- **Exigence** : Devis 3.8 — « La SOLUTION permet l'export complet du dossier selon les droits, les formats et
  les règles d'archivage de l'ÉTABLISSEMENT. »
- **Objet essayé** : `PaquetDuDossierZip` (paquet `infrastructure.chronologie`, ADR-0054), avec
  `DossierEnPdf` et `DossierEnJson`, sur un `DossierExporte` construit en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/chronologie/archive-du-dossier-exporte.feature`.

| Cas | Dossier confié | Archive attendue | Règle vérifiée |
|---|---|---|---|
| CE-01 | Une note incluse; les fiches de formulaire exclues faute de droit | `dossier.pdf`, `rubriques/note_d_intervention.json`, `manifeste.json` | Document lisible, contenu structuré par rubrique, manifeste |
| CE-02 | Le même | Chaque empreinte SHA-256 du manifeste égale celle recalculée sur le fichier reçu; l'empreinte de l'archive égale celle de ses octets | Intégrité vérifiable sans le logiciel |
| CE-03 | Le même | Le manifeste nomme la rubrique exclue et sa raison, et les pièces jointes non tenues | Exclusions dites, non tues |
| CE-04 | Le même | Le manifeste dit le format d'archivage « non confirmé »; il décrit le document lisible comme PDF/A-2b (ADR-0099, US-450), sans prétendre à FHIR ni CDA pour le contenu structuré | Aucune conformité prétendue au-delà de ce qui est vérifié (question 3.8 ouverte) |
| CE-05 | Le même | Le nom du fichier porte l'identifiant au registre et le jour de l'export, ni nom ni NAM | Minimisation du nom de fichier |
