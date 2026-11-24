# ADR-0061 — Pièces jointes au dossier, chiffrées par établissement

- **Statut** : Proposé
- **Date** : 2026-11-22
- **Exigences** : Devis **3.7** (joindre au dossier des documents, photos et autres médias autorisés, selon les droits
  et règles de conservation de l'établissement); premier usage du chiffrement au repos (**16.8**, ADR-0060);
  prolonge **8.2** (documents) et **20.2** (export)
- **Story** : US-418 (lot B3)
- **Dépend de** : ADR-0060 (service de clés et chiffrement en enveloppe)
- **Migration** : Liquibase 105
- **Question ouverte** : QR-19 (compte de stockage, région, redondance)

## Contexte et problème

Seule la photo de profil d'un compte se téléversait. Le critère 3.7 demande de joindre au dossier des documents,
photos et médias, selon des droits et des règles de conservation établis par l'établissement. Rien ne pouvait être
stocké hors de la base de façon sûre avant le chiffrement par établissement (ADR-0060).

## Facteurs de décision

- Un contenu clinique hors de la base ne se lit qu'avec la clé de son établissement, et disparaît avec elle.
- Le format se vérifie au contenu, à la frontière : un fichier renommé ne passe pas.
- L'établissement décide des catégories, des formats et des tailles, sans développement (référentiel, ADR-0004).
- Les pièces suivent le dossier : export, conservation, destruction.

## Options considérées

1. **Description en base, contenu chiffré par établissement dans Azure Blob Storage (région Canada), éprouvé sur
   Azurite** (retenue).
2. Contenu en `bytea` dans PostgreSQL : écartée; il grossirait la base, ses sauvegardes et l'export de requêtes, et
   la destruction par clé (ADR-0060) n'en ferait pas disparaître les copies de sauvegarde sans réécriture.
3. Stockage S3 (MinIO en bac à sable) : écartée pour l'instant; l'image MinIO n'est plus publiée librement, et le
   port admet un adaptateur de plus.

## Décision

Option 1.

- **Domaine** (`D/piecejointe/`) : `PieceJointe` (description, fichier — nom nettoyé de tout chemin, format reconnu,
  taille, empreinte SHA-256 —, dépôt, retrait motivé une fois), `FormatDeFichier` (PDF, JPEG, PNG, MP3, MP4 reconnus
  à leurs premiers octets), `CategorieDePieceJointe` (référentiel `categorie-de-piece-jointe` : attributs `formats`
  et `tailleMaximaleMo`, bornée à 8 Mo sous le plafond de téléversement de la plateforme); ports
  `DepotPiecesJointes`, `EntrepotDeDocuments` (qui étend `EffacementDesContenus`).
- **Application** : `JoindreAuDossier` — permissions `dossier-sante.pieces-jointes.consulter` (intervenant,
  pilotage clinique) et `…deposer` (intervenant), portée d'équipe sur l'usager; contenu chiffré avant l'entrepôt,
  empreinte revérifiée au téléchargement; quatre actes journalisés.
- **Destruction** : après l'effacement validé de la base, les contenus de l'usager (destruction ciblée, épuration
  approuvée) ou de l'établissement (fin de contrat, avant l'effacement cryptographique) sont effacés à l'entrepôt.
- **Export** : le paquet de l'établissement verse chaque pièce **en clair** sous `pieces-jointes/{usager}/…`, à côté
  de la table qui la décrit — l'organisme reçoit des documents lisibles.
- **Infrastructure** : `EntrepotDeDocumentsAzureBlob` (un conteneur par établissement, un préfixe par usager),
  `EntrepotDeDocumentsIndisponible` (sans entrepôt, dépôt et lecture refusés nommément), `DepotPiecesJointesJdbc`
  (Liquibase 105, en ajout seul; le retrait dans sa propre table); point d'entrée
  `/api/dossier-sante/usagers/{usager}/pieces-jointes` (téléchargement en pièce jointe, `no-store`, `nosniff`).
- **Interface** : section « Pièces jointes » du dossier de santé (liste, dépôt, téléchargement, retrait motivé).

### Conservation

Les pièces jointes suivent la conservation **du dossier** de l'usager, établie par l'établissement à son calendrier
(ADR-0036) : elles sont détruites avec lui. Une durée propre à une catégorie de pièce (par exemple, des photos
gardées moins longtemps que le dossier) n'est pas réalisée : décision à valider.

### Bac à sable

L'émulateur **Azurite** de Microsoft (`mcr.microsoft.com/azure-storage/azurite`) parle l'API Blob. La suite
`ContratDeLEntrepotDeDocuments` s'exécute contre lui et contre le double en mémoire; l'essai de bout en bout
`PiecesJointesSurPostgresTest` dépose par l'API réelle, vérifie que le contenu arrive chiffré (`TSC1`) à Azurite, le
télécharge, l'exporte en clair et le retire. La clé du compte d'émulation est publiée par Microsoft (non secrète) et
ne sert jamais contre un compte réel, atteint par l'identité gérée.

## Conséquences

- Positives : 3.7 démontrable de bout en bout; premier contenu chiffré au repos par établissement (16.8); les
  documents des partenaires (8.2) pourront suivre le même chemin.
- Négatives : 8 Mo par fichier (plafond de la plateforme, nginx compris); un aller-retour à l'entrepôt et au coffre
  par téléchargement.
- Hors portée : analyse antivirus des contenus (à brancher sur l'entrepôt de l'hébergeur), aperçu en ligne des
  images, durée de conservation propre à une catégorie. **Précisé par ADR-0094** : l'analyse antivirus se fait à la
  réception, sur le clair et avant le chiffrement (un entrepôt qui ne voit que du chiffré ne peut rien analyser), par
  un adaptateur ClamAV derrière le port `AnalyseurDeFichiers`.

## Décisions à faire valider

1. Catégories semées et leurs formats (document clinique, photo clinique, formulaire signé, enregistrement).
2. Plafond de 8 Mo par fichier, ou relèvement de la chaîne de téléversement pour des vidéos plus longues.
3. Durée de conservation propre aux pièces, ou celle du dossier.
4. Analyse antivirus à l'entrepôt (service de l'hébergeur). → Réalisée à la réception (ADR-0094); reste le produit
   retenu par l'organisme et sa mise à jour des signatures (D-11).
