# ADR-0113 — Archive d'export scellée, dossier lu entier, dossiers FHIR R4 du paquet de l'établissement

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **3.8** (export complet du dossier selon les règles d'archivage), **20.2** (extraction
  sécurisée et exploitable), **22.1** et **22.3** (restitution, canal sécurisé), **22.2** (formats documentés et
  couramment utilisés)
- **Story** : US-468
- **Migration** : aucune
- **S'appuie sur** : ADR-0042 (chronologie et ses plafonds), ADR-0054 et ADR-0088 (export du dossier, FHIR R4),
  ADR-0014, ADR-0038 et ADR-0083 (paquet de l'établissement, chiffrement), ADR-0093 (sceau électronique)
- **Questions ouvertes** : Q-20.2b (signature de l'archive par le fournisseur), Q-22.2 (profil FHIR), 3.8

## Contexte et problème

Les archives d'export portent un manifeste d'empreintes, mais rien ne prouvait hors de Télésoin que le manifeste
lui-même n'avait pas été changé. L'export d'un dossier héritait des plafonds de la chronologie (200 notes, 200
fiches). Le paquet de l'établissement n'avait pas de format clinique normalisé.

## Options considérées

1. **Sceller le manifeste par le port de signature existant** (retenue) : une empreinte, un sceau, la même
   configuration que les actes; le manifeste fige à son tour chaque fichier.
2. Signer l'archive ZIP entière : impossible en flux sans la relire, et le sceau ne pourrait pas y entrer.
3. Signer chaque fichier : autant d'appels au fournisseur que de fichiers, sans gain de preuve.

Pour les plafonds : une méthode par défaut `tousLesElements` sur le port des sources de la chronologie (les sources
sans plafond n'ont rien à faire), redéfinie par les notes (lecture page après page) et les fiches (sans limite) —
plutôt qu'un paramètre ajouté à toutes les sources. Pour FHIR : le paquet appelle, par un port du domaine, le même
producteur que l'export d'un dossier — plutôt qu'un second producteur FHIR qui lirait les tables.

## Décision

- **Domaine** : `ScellementDesArchives` (scelle un manifeste pour un établissement), `DossiersCliniquesDuPaquet`
  (Bundle FHIR R4 d'un usager), `SourceDeLaChronologie.tousLesElements`.
- **Application** : `ScellementDesArchivesParLeFournisseur` (fournisseur de l'établissement, `FournisseursDeSignature
  Electronique`); `ExporterLeDossier` lit chaque source par `tousLesElements` et offre `bundlePourLePaquet` (contexte
  d'export de l'établissement, déjà autorisé et journalisé); `NotesAuDossier`, `FichesAuDossier` sans plafond à
  l'export.
- **Infrastructure** : `SceauDuManifeste` (`manifeste.sceau.json`, `manifeste.p7s`), écrit après le manifeste par
  `ProducteurDePaquetZip` (établissement, fin de contrat) et `PaquetDuDossierZip` (dossier, archivage ADR-0092);
  `fhir/dossiers.ndjson` au paquet, une ligne par usager.
- **Vérification hors ligne** documentée au § 5.5.1 de `16_proprietes_souverainete_et_reversibilite.md`.

## Conséquences

- Positives : l'organisme vérifie seul l'intégrité et l'origine de toute archive (avec VinaSign : CMS horodaté);
  un dossier s'exporte entier; le paquet porte un format clinique normalisé.
- Négatives : le fournisseur `interne` ne produit pas de signature cryptographique (preuve interne); le Bundle FHIR
  du paquet n'a ni profil canadien ni terminologie normalisée (ADR-0088); les sources du dossier de santé gardent
  leur limite propre; le Bundle d'un dossier n'est pas lui-même signé (seule l'archive l'est).

## Décisions à faire valider

1. Fournisseur de signature des archives (VinaSign, Q-20.2b) et chaîne de certification remise à l'organisme.
2. Faut-il exporter aussi en entier les mesures, alertes et consultations du dossier de santé?
