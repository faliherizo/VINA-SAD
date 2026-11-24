# ADR-0080 — Les pièces jointes ouvertes aux partenaires

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **8.2** (portail partenaire sécurisé, accès aux seules informations nécessaires) et **8.4**
  (échanges bidirectionnels, pièces jointes comprises)
- **S'appuie sur** : ADR-0047 (partenaires, portail, mandats), ADR-0061 (pièces jointes), ADR-0077 (disponibilités)
- **Migration** : Liquibase 121

## Contexte et problème

Le portail partenaire montrait les orientations, les mandats, les messages et les signalements (ADR-0047), mais
aucune pièce du dossier : une ordonnance ou un plan de soins devait passer par un autre canal. À l'inverse, ouvrir au
partenaire tout le dossier, ou toutes les pièces de l'usager, dépasserait les « seules informations nécessaires ».

## Décision

**Rien n'est partagé par défaut.** Sur un mandat en cours, l'équipe qui suit le mandat (permission de gestion des
mandats) ouvre au partenaire mandaté **une pièce précise** du dossier, si l'usager admet le partage avec les
partenaires; elle peut **retirer** ce partage, motivé. Partage et retrait sont en ajout seul
(`partage_piece_partenaire`, `retrait_partage_piece`) et journalisés.

Le partenaire lit et télécharge depuis son portail les pièces ouvertes sur ses mandats, tant que
`PartageDePiece.lisiblePar` est vrai : partage actif, mandat en cours, bon partenaire, usager consentant — tout
manquement rend la pièce introuvable, sans dire pourquoi. Le contenu est déchiffré puis **revérifié contre son
empreinte** avant de sortir, comme au téléchargement depuis le dossier.

Le module « partenaires » ne lit pas les agrégats des pièces jointes : il passe par le port
`PiecesPourLesPartenaires`, dont l'adaptateur (`PiecesDuDossierPourLesPartenaires`) vit à la racine de composition.

Adresses : `GET/POST /api/mandats-partenaires/{mandat}/pieces`, `POST /api/mandats-partenaires/{mandat}/pieces/{partage}/retrait`,
`GET /api/portail-partenaire/pieces`, `GET /api/portail-partenaire/pieces/{partage}/contenu`.

## Options écartées

- Toutes les pièces de l'usager visibles par le partenaire mandaté : contraire au principe des seules informations
  nécessaires.
- Une catégorie de pièce « partageable » réglée au référentiel : partage implicite, que l'équipe ne voit pas faire;
  peut s'ajouter plus tard comme proposition, le geste restant explicite.
- Le dépôt de pièces par le partenaire : reste ouvert (voir `dependances-externes-pour-finaliser.md`); il demande une
  décision de l'organisme sur l'intégration au dossier et l'analyse antivirus des fichiers reçus.

## Conséquences

- Positives : l'équipe transmet le document utile au partenaire, sans autre canal, et peut le lui refermer; le
  partenaire n'en voit jamais davantage (`PartageDePieceTest`, `PartenairesApplicationTest` › pièces jointes ouvertes
  au partenaire, `PiecesDuDossierPourLesPartenairesTest`, `PartagesDePiecesSurPostgresTest`, `DestructionSurPostgresTest`,
  BDD US-432, Karma `pieces-partagees.spec.ts`, e2e `partenaires.spec.ts`).
- Négatives : un document téléchargé échappe ensuite à la plateforme; l'entente avec le partenaire doit en encadrer
  la conservation. Le partenaire ne dépose pas encore de pièce.
