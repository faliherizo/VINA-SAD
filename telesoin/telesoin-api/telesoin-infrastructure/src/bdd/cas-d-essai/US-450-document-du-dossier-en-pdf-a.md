# Cas d'essai — US-450 : le document lisible du dossier en PDF/A-2b (infrastructure)

- **Exigences** : Devis 3.8 — export complet du dossier « selon les droits, les formats et les règles d'archivage
  de l'ÉTABLISSEMENT »; 16.19 — archivage (le paquet scellé contient le même document, ADR-0092); 22.2 — formats
  « documentés et exploitables et couramment utilisés dans l'industrie ».
- **Décision** : [ADR-0099](../../../../../docs/XX977349-261102/analyse/05_gouvernance/adr/ADR-0099-document-du-dossier-en-pdf-a-2b.md).
- **Objets essayés** : `DocumentPdfA` (paquet `infrastructure.pdf`) et `DossierEnPdf`, par l'archive que produit
  `PaquetDuDossierZip` — l'adaptateur du port `ProducteurDuPaquetDuDossier`, au format `ARCHIVE`.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/chronologie/document-du-dossier-en-pdf-a.feature`.
- **Autres preuves** : `DocumentPdfATest` (déclaration, échappement, intention de sortie, police entière, panne de
  police); **`DossierEnPdfAVeraPdfTest`** — le document soumis à **veraPDF** (image `verapdf/rest`, Testcontainers)
  sous le profil PDF/A-2b : **zéro règle enfreinte** exigée, pour un dossier peuplé comme pour un dossier vide, et
  un témoin non conforme refusé (le validateur n'acquiesce pas à tout).

| Cas | Dossier confié | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une note incluse, exportée le 20 novembre 2026 à 9 h 30 (Toronto) par `pilote.essai` | L'archive est produite et son `dossier.pdf` lu | Les métadonnées XMP déclarent `pdfaid:part` 2 et `pdfaid:conformance` B | Le document se déclare PDF/A-2b (ISO 19005-2, 6.6.4) |
| CE-02 | Le même | Le même | Le titre, l'auteur, l'outil, le producteur et les dates du dictionnaire d'information sont repris à l'identique dans le XMP; les dates sont celles de l'export, au fuseau de l'établissement, à la seconde | Concordance des métadonnées (6.6.2.3); aucune date tirée de l'horloge du serveur |
| CE-03 | Le même | Le même | Une seule intention de sortie, `GTS_PDFA1`, profil ICC sRGB IEC 61966-2.1 à trois composantes | Couleurs indépendantes du périphérique (6.2.3, 6.2.4.3) |
| CE-04 | Le même | Le même | Chaque police est incorporée (`FontFile2`), entière : sans préfixe de sous-ensemble (son `CIDSet` est alors complet, ce que veraPDF vérifie en CE-06) | Polices incorporées (6.2.11.4.1); `CIDSet` complet (6.2.11.4.2) |
| CE-05 | Le même | Le même | Le document dit lui-même son profil et que le format d'archivage de l'établissement n'est pas confirmé | Honnêteté du format (question 3.8 ouverte) |
| CE-06 | Le même, puis un dossier sans rubrique lisible | Le document est soumis à veraPDF, profil PDF/A-2b | Conforme, aucune règle enfreinte (essai `DossierEnPdfAVeraPdfTest`, hors Cucumber : il exige un conteneur) | Conformité à la norme entière, établie par le validateur de référence |
