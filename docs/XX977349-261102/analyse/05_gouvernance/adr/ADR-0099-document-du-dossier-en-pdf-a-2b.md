# ADR-0099 — Le document lisible du dossier en PDF/A-2b, validé par veraPDF

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **3.8** (export complet du dossier selon les formats et les règles d'archivage de
  l'établissement), **16.19** (archivage : le paquet scellé contient ce document) et **22.2** (formats documentés,
  exploitables et couramment utilisés dans l'industrie)
- **S'appuie sur** : ADR-0054 (export complet du dossier d'un usager), ADR-0088 (format derrière le même port),
  ADR-0092 (archivage semi-actif : paquet scellé par le port d'export)
- **Migration** : aucune
- **Story** : US-450
- **Dépendance externe** : E-07 (format d'archivage de l'établissement, question 3.8)

## Contexte et problème

L'archive de l'export d'un dossier (format `ARCHIVE`, adaptateur `PaquetDuDossierZip` du port
`ProducteurDuPaquetDuDossier`) contient `dossier.pdf`, un PDF lisible à police incorporée que le manifeste disait
« non validé PDF/A ». Le même producteur scelle le paquet de l'**archivage** à l'échéance (ADR-0092) : ce document
est donc aussi celui que l'établissement conserve et verse. La question 3.8 (PDF/A, FHIR ou CDA) n'est pas
tranchée par l'organisme; mais un PDF destiné à l'archivage qui n'est pas PDF/A n'a aucune garantie de rendu dans
vingt ans, quelle que soit la réponse. Trois contraintes : rester **derrière le port existant**, prouver la
conformité par un **validateur de référence** plutôt que par une déclaration, et construire **hors ligne**.

## Décision

1. **PDF/A-2b** (ISO 19005-2:2011, niveau B) pour le document lisible de l'archive, à l'export comme à
   l'archivage — un seul producteur, `DossierEnPdf`, écrit par `infrastructure.pdf.DocumentPdfA`. Le port, le
   format `ARCHIVE`, l'adresse et l'écran ne changent pas.
2. **Toujours OpenPDF 2.0.3** (déjà au dépôt), en mode de conformité PDF/A : il refuse à l'écriture ce que la
   norme interdit (transparence, police non incorporée, chiffrement). Les quatre conditions du niveau B :
   - **polices incorporées** : Liberation Sans Regular (licence **SIL Open Font License 1.1**, livrée dans l'archive
     d'OpenPDF, aucun téléchargement), incorporée **en entier**. Le sous-ensemble échoue à la règle 6.2.11.4.2 :
     OpenPDF lui joint un `CIDSet` qui ne recense que les glyphes employés, alors que PDF/A-2 l'exige exhaustif ou
     absent — constat de veraPDF sur le premier essai. Entière, la police reçoit d'OpenPDF un `CIDSet` complet, que veraPDF accepte. Coût : environ 200 Ko par document (la police compressée);
   - **profil de couleur** : `OutputIntent` `GTS_PDFA1`, profil ICC **sRGB IEC 61966-2.1** fourni par la JVM
     (`ICC_Profile.getInstance(CS_sRGB)`), aucun fichier ICC au dépôt;
   - **métadonnées XMP** : `pdfaid:part` 2, `pdfaid:conformance` B; titre, auteur, outil (`VINA TÉLÉSOIN`),
     producteur et dates repris **à l'identique** du dictionnaire d'information (règle 6.6.2.3);
   - **dates du fait, non de l'horloge** : création et modification sont l'instant de l'export, au fuseau de
     l'établissement, à la seconde — le même dossier exporté au même instant rend les mêmes métadonnées.
3. **Ce que le document et le manifeste disent** : « Le document lisible est un PDF/A-2b (ISO 19005-2:2011,
   niveau B) : police incorporée, profil de couleur sRGB, métadonnées XMP » — et toujours « non confirmé par
   l'établissement (question 3.8) » pour le format d'archivage. Le libellé du format `ARCHIVE` à l'écran
   (« document PDF lisible ») reste vrai et n'est pas modifié.
4. **Preuve par veraPDF**, validateur de référence de la PDF Association : `DossierEnPdfAVeraPdfTest` démarre
   l'image `verapdf/rest` (Testcontainers), lui soumet le `dossier.pdf` extrait de l'archive produite par
   l'adaptateur — dossier peuplé (éléments, signalements, compléments, historique, exclusions) et dossier vide —
   sous le profil **PDF/A-2b**, et exige **zéro règle enfreinte**; un témoin (PDF ordinaire) doit être refusé, pour
   que l'essai ne passe pas sur un validateur qui acquiescerait à tout. Les propriétés une à une (déclaration,
   concordance, intention de sortie, police entière, échappement XML) sont aussi vérifiées sans conteneur
   (`DocumentPdfATest`, BDD US-450).

## Options écartées

- **PDF/A-3b avec les JSON et le manifeste incorporés** : PDF/A-3 admet des pièces jointes de tout format. L'archive
  ZIP porte déjà ces fichiers sous un manifeste SHA-256; les incorporer aussi au PDF doublerait le contenu sous deux
  intégrités différentes, et un PDF/A-3 dont les pièces ne sont pas elles-mêmes archivables est souvent refusé par
  les services d'archives (BAnQ n'a pas confirmé l'accepter). Si l'organisme retient un PDF unique « document +
  données », le passage à la partie 3 se fait dans `DocumentPdfA` (déclaration `pdfaid:part` 3 et
  `AFRelationship` des pièces), sous le même essai veraPDF au profil `3b`.
- **PDF/A-1b** (ISO 19005-1) : le seul que le mode d'OpenPDF déclare de lui-même, mais fondé sur PDF 1.4; la
  partie 2 est la cible courante des services d'archives et n'impose rien de plus à ce document.
- **Niveau A ou U** (accessible, Unicode) : le niveau A exige un PDF balisé (structure logique, ordre de lecture),
  qu'OpenPDF ne produit pas; le niveau U exige une correspondance Unicode de chaque glyphe, que le document a de
  fait mais que veraPDF n'a pas été chargé d'établir. À reprendre si l'organisme l'exige (le document lisible
  n'est pas l'interface accessible : l'écran l'est, WCAG 2.2 AA).
- **Apache PDFBox 3 en post-traitement** (ajouter XMP et intention de sortie à un PDF écrit par OpenPDF, retirer le
  `CIDSet`) : PDFBox 3.0.8 est au dépôt local, mais pas `xmpbox` 3; une seconde bibliothèque PDF pour ce qu'OpenPDF
  fait seul n'apporte rien.
- **Conversion par un service externe** (Ghostscript, LibreOffice) : un processus de plus à exploiter, et un rendu
  qui ne serait plus celui qu'on essaie.
- **Valider à l'exécution** (veraPDF embarqué dans l'API) : 60 Mo de dépendances et des secondes par export, pour
  vérifier un document que le même code produit toujours de la même façon; la preuve à la construction suffit tant
  que le code ne change pas, et l'essai bloque tout changement qui la romprait.

## Conséquences

- Positives : le document lisible de l'export et de l'archivage est conforme PDF/A-2b, prouvé par le validateur de
  référence à chaque construction; aucune dépendance nouvelle à l'exécution; métadonnées reproductibles.
- Négatives : environ 200 Ko de plus par document (police entière); l'essai veraPDF exige Docker et démarre en une
  à deux minutes sur un poste ARM (image amd64 émulée); le niveau B garantit le rendu, non l'accessibilité du
  document (niveau A).
- Reste : la **confirmation du format d'archivage par l'organisme** (question 3.8 : PDF/A, FHIR ou CDA; partie et
  niveau de PDF/A; PDF unique ou paquet), les règles d'archivage de l'établissement (durée, lieu, signature de
  l'archive) et le versement réel à BAnQ. Le PDF/A-2b n'est pas la réponse de l'organisme : il rend le document
  archivable quelle qu'elle soit. Les critères 3.8, 16.19 et 22.2 restent 🟡.
- Hors portée : l'attestation de destruction (`AttestationEnPdf`, ADR-0036) reste un PDF ordinaire; elle peut
  passer par `DocumentPdfA` sans autre changement si l'organisme l'exige.
