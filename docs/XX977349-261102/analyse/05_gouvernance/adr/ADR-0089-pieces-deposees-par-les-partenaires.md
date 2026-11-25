# ADR-0089 — Les pièces déposées par les partenaires, en quarantaine

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **8.4** (échanges bidirectionnels avec les partenaires autorisés, pièces jointes comprises)
- **S'appuie sur** : ADR-0047 (partenaires, portail, mandats), ADR-0061 (pièces jointes du dossier), ADR-0080 (pièces
  ouvertes aux partenaires), ADR-0083 (précision au journal)
- **Migration** : Liquibase 129

## Contexte et problème

L'établissement ouvrait déjà des pièces du dossier au partenaire mandaté (ADR-0080), mais l'échange ne se faisait que
dans un sens : un rapport de visite ou une photo du partenaire devait passer par un autre canal. Recevoir un fichier
d'un tiers expose le dossier à deux risques : un contenu malveillant ou trompeur (un exécutable renommé « .pdf »), et
une pièce versée au dossier sans que l'équipe l'ait vue. Deux décisions restent à l'organisme : la règle
d'intégration au dossier, et l'antivirus à brancher.

## Décision

**Le partenaire dépose; rien n'entre seul au dossier.** Depuis son portail, sur un mandat en cours et si l'usager admet
le partage avec les partenaires, le partenaire dépose un fichier avec un titre. À la réception
(`PieceDeposeeParLePartenaire.Fichier.recu`) :

- taille bornée à 8 Mo (le plafond des pièces du dossier);
- formats en **liste blanche** — PDF, JPEG, PNG — reconnus à leurs **premiers octets** (`FormatDeFichier`); le type
  déclaré par le navigateur doit correspondre au format reconnu, mais ne suffit jamais;
- nom **assaini** : dernier segment seul, sans caractère de commande, sans point en tête, tronqué par le début;
- empreinte **SHA-256** du contenu, revérifiée à chaque lecture.

Le fichier est soumis au port **`AnalyseurDeFichiers`**. L'implémentation livrée par défaut
(`AnalyseurDeFichiersNonBranche`) répond `NON_ANALYSE` et n'invente aucun verdict; l'écran affiche « Antivirus : non
analysé ». Un verdict `MENACE` interdirait l'acceptation. **Précisé par ADR-0094** : le port est devenu transversal
(contexte `antivirus`), un adaptateur ClamAV le réalise sur configuration, et une menace — ou un fichier non analysé
si la règle de la plateforme le refuse — est refusée dès la réception au lieu d'entrer en quarantaine.

Le contenu va **en quarantaine** : chiffré par la clé de l'établissement, rangé à l'entrepôt des documents de l'usager
sous l'identifiant du dépôt (il part donc avec lui à sa destruction), sans aucune pièce du dossier qui le désigne.

L'équipe qui suit le mandat (permission de gestion des mandats) voit la file des dépôts du mandat, **télécharge** le
contenu (`Content-Disposition: attachment`, `X-Content-Type-Options: nosniff`, `Cache-Control: no-store`), puis :

- l'**accepte** en choisissant une catégorie : la pièce est **versée au dossier** par le mécanisme des pièces jointes
  (ADR-0061, `PieceJointe.deposer` : catégorie active qui accepte le format, taille permise, contenu chiffré sous un
  nouvel identifiant). L'acceptation reste possible sans analyse, mais l'entrée de journal
  (`ACCEPTER_UNE_PIECE_DEPOSEE`) est **précisée** de l'état de l'analyse (`PrecisionAuJournal`, ADR-0083);
- ou la **refuse** avec un motif, que le partenaire lit à son portail.

Une seule décision par dépôt. Dépôts et décisions sont en ajout seul (`piece_deposee_partenaire`,
`decision_piece_deposee`, déclencheurs `partenaires_en_ajout_seul`), journalisés, et effacés avec l'usager ou
l'établissement par les destructions consignées.

Le module « partenaires » ne touche pas aux agrégats des pièces jointes : il passe par le port
`DossierPourLesPiecesDeposees` (quarantaine, catégories, versement), dont l'adaptateur
(`DossierPourLesPiecesDeposeesParLesPartenaires`) vit à la racine de composition.

Adresses : `GET /api/portail-partenaire/pieces-deposees`, `POST /api/portail-partenaire/mandats/{mandat}/pieces-deposees`
(multipart), `GET /api/mandats-partenaires/{mandat}/pieces-deposees`,
`GET /api/mandats-partenaires/{mandat}/pieces-deposees/{depot}/contenu`,
`POST /api/mandats-partenaires/{mandat}/pieces-deposees/{depot}/acceptation`,
`POST /api/mandats-partenaires/{mandat}/pieces-deposees/{depot}/refus`.

## Options écartées

- **Verser directement au dossier** à la réception : un tiers écrirait au dossier sans contrôle de l'équipe; contraire
  au principe que rien n'entre seul au dossier.
- **Se fier au type déclaré ou à l'extension** : un exécutable renommé passerait; seule la signature binaire décide.
- **Répondre « sain » sans antivirus**, ou bloquer tout dépôt tant qu'aucun antivirus n'est choisi : le premier
  inventerait un verdict; le second priverait l'échange de toute base. L'état « non analysé » est dit et journalisé.
- **Garder la quarantaine dans la base** (colonne binaire) : le contenu échapperait au chiffrement par établissement
  et à l'effacement de l'entrepôt; la quarantaine réutilise donc l'entrepôt des documents.
- **Accepter les médias (MP3, MP4)** : plus lourds et moins utiles à l'exécution d'un mandat; ajoutables à la liste
  blanche si l'organisme le demande.

## Conséquences

- Positives : l'échange de pièces devient bidirectionnel; aucun fichier du partenaire n'atteint le dossier sans la
  décision motivée de l'équipe; brancher un antivirus revient à remplacer un seul bean
  (`PieceDeposeeParLePartenaireTest`, `PartenairesApplicationTest` › pièces déposées par le partenaire,
  `DossierPourLesPiecesDeposeesParLesPartenairesTest`, `PiecesDeposeesSurPostgresTest`, `DestructionSurPostgresTest`,
  `PiecesDeposeesControllerTest`, `AnalyseurDeFichiersNonBrancheTest`, BDD US-440, Karma `pieces-deposees.spec.ts`,
  e2e `partenaires.spec.ts`).
- Négatives : tant que l'organisme n'a pas branché d'antivirus, chaque pièce acceptée l'est « non analysée » (consigné
  au journal). La règle d'intégration (qui accepte, dans quelles catégories) reste à valider (D-11). Un contenu refusé
  reste chiffré à l'entrepôt jusqu'à la destruction de l'usager.
