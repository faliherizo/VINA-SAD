# ADR-0093 — Le sceau électronique de chaque acte de signature, par VinaSign en mode « empreinte »

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **4.8** (signature électronique, approbation, cosignature), **4.2** (plans signés);
  **7.6** examiné et laissé hors du lot (voir « Conséquences »)
- **S'appuie sur** : ADR-0041 (signature, cosignature et approbation; empreinte SHA-256 de la forme canonique),
  ADR-0025 (preuve d'identité par acte), ADR-0090 (sécurité au niveau des lignes), VinaSign VS-ADR-004 (modes
  d'intégration), VS-ADR-005 (signature d'empreinte), VS-ADR-007 (authentification des signataires)
- **Migration** : Liquibase 134 · **Story** : US-444

## Contexte et problème

ADR-0041 livre une **signature authentifiée** : l'auteur est authentifié, confirme son identité à chaque acte, et
l'empreinte SHA-256 de la forme canonique fige le contenu. La preuve repose sur Télésoin seul : sa base, son journal,
son horloge. Le point ambigu 4.8 (niveau de signature au sens de la LCCJTI) reste ouvert (D-04), mais deux attentes
sont communes à toute réponse plausible de l'organisme : une **preuve vérifiable hors de Télésoin** (un tiers atteste
quand et sur quel contenu l'acte a été scellé) et un **horodatage par une autorité tierce**.

VinaSign, la plateforme de signature électronique de Vina IT Solution, offre précisément un mode « empreinte »
(VS-ADR-005) : l'application calcule l'empreinte, VinaSign la scelle (CMS/CAdES détaché, horodaté RFC 3161) et
consigne l'événement; le document — ici un renseignement de santé — ne quitte jamais l'application cliente.

## Options envisagées

1. **Garder la seule signature authentifiée interne** : aucune dépendance, mais aucune preuve tierce ni horodatage
   qualifié; la réponse à D-04 obligerait à tout reprendre.
2. **Confier le document à VinaSign** (mode « document », enveloppe PDF) : VinaSign deviendrait dépositaire de
   dossiers de santé (évaluation des facteurs relatifs à la vie privée, encadrement contractuel); les notes et fiches
   ne sont pas des PDF.
3. **Signature personnelle du signataire par VinaSign** (session intégrée, attestation `private_key_jwt` de
   l'utilisateur, VS-044) : la plus forte, mais elle exige l'iframe du signataire, un niveau « renforcé » à trancher
   (QM-16) et la réponse à D-04; prématurée.
4. **Sceau de la plateforme VinaSign sur l'empreinte, derrière un port, le fournisseur choisi par configuration
   (retenue).**

## Décision

**Un port, deux implémentations, un choix de configuration.**

- Port du domaine **`ServiceDeSignatureElectronique`** (`sceller(empreinte)`, `verifier(empreinte, sceau)`), objets
  valeur `SceauElectronique` (fournisseur, empreinte, signature CMS en base64, horodaté, instant) et
  `VerificationDuSceau` (valide, signataire du certificat, horodatage attesté, niveau). Exceptions typées
  `SignatureElectroniqueIndisponible` (503) et `SceauDUnAutreFournisseur`.
- **`SignatureAuthentifieeInterne`** (application), fournisseur `interne` **par défaut** : le comportement
  d'ADR-0041 conservé, son sceau consigne l'empreinte et l'instant, sans rien inventer (ni certificat ni niveau).
- **`SignatureElectroniqueVinaSign`** (infrastructure, `RestClient`), fournisseur `vinasign` :
  - jeton OAuth 2.0 *client credentials* obtenu par une **assertion RFC 7523 signée RS256** de la clé privée de
    Télésoin (`private_key_jwt`, aucun secret partagé), portée `empreintes-signer`, gardé jusqu'à 30 s de son
    échéance, oublié sur un 401 (`JetonsVinaSign`);
  - `POST /api/v1/empreintes/signature {sha256}` → CMS détaché, horodaté; `POST /api/v1/verifications {sha256, cms}`
    (public) → intégrité, signataire, horodatage, niveau (`CAdES-B-T`);
  - **seule l'empreinte part** : ni titre, ni usager, ni contenu;
  - aucune dépendance au SDK Java de VinaSign (absent du dépôt Maven hors ligne); le client est écrit sur le contrat.
- **Choix par configuration**, jamais par condition métier : `telesoin.signature-electronique.fournisseur`
  (défaut `interne`) et `…par-etablissement.<code>`; VinaSign n'est offert que si `…vinasign.serveur` est renseigné;
  un fournisseur nommé mais non configuré **fait refuser le démarrage** (`ConfigurationSignatureElectronique`).
- **Chaque acte accordé est scellé** (signature, cosignature, approbation) : l'empreinte est scellée *avant*
  d'écrire, puis l'acte et son sceau sont consignés dans **la même transaction** (`ScellementDesSignatures`). Un
  fournisseur injoignable fait échouer l'acte entier (503) : aucun acte sans sceau. Un refus n'est pas scellé.
- **Conservation** : table `sceau_de_signature` (Liquibase 134), une ligne par acte, à côté de
  `acte_de_signature`; en ajout seul (`signatures_en_ajout_seul`), cloisonnée (`telesoin_cloisonner`, ADR-0090);
  emportée par l'export complet, effacée par les destructions de l'usager et de fin de contrat.
- **Vérification** : `GET /api/signatures/usagers/{usager}/documents/{type}/{document}/verification` (permission de
  consulter, journalisée `VERIFIER_UNE_SIGNATURE`) recalcule l'empreinte du contenu relu et fait vérifier chaque
  sceau **par le fournisseur qui l'a apposé**, même si la configuration a changé depuis. Un acte antérieur à la 134
  est dit « sans sceau », jamais valide par défaut. Panneau « Signature » : bouton « Vérifier la signature », verdict
  en clair par acte, libellés renommables (ADR-0087, `signature.verification.*`).
- **Webhooks non utilisés** : le mode « empreinte » est synchrone; rien n'attend un événement de VinaSign.

## Options écartées

- **Le SDK Java de VinaSign** : non publié dans le dépôt Maven de la construction hors ligne, et il vise Java 17 avec
  son propre client HTTP; le contrat OpenAPI suffit, et le client tient en deux classes.
- **Choisir VinaSign par une condition dans `SignerLesDocuments`** : contraire au principe d'inversion; le registre
  `FournisseursDeSignatureElectronique` reçoit la liste déclarée à la composition.
- **Sceller après avoir consigné l'acte** : une panne de VinaSign laisserait un acte sans sceau, découvert seulement
  à la vérification.
- **Vérifier à chaque lecture de l'état** : un appel réseau par affichage; la vérification est un geste explicite.

## Conséquences

- Positives :
  - preuve tierce, horodatée RFC 3161, vérifiable hors de Télésoin par quiconque détient le contenu et le sceau;
  - aucune donnée de santé transmise; l'organisme choisit par établissement, sans livraison;
  - contrat du port éprouvé contre **chaque** implémentation par la même suite : signature interne, VinaSign simulé,
    et le **vrai serveur VinaSign en conteneurs** (PostgreSQL, ICP et autorité d'horodatage du bac à sable de
    VinaSign) — `SignatureAuthentifieeInterneContratTest`, `SignatureVinaSignSimuleeTest`,
    `SignatureVinaSignContratTest`; `ScellementApplicationTest`, `SceauElectroniqueTest`, `SignaturesSurPostgresTest`
    › sceaux, `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`,
    `ConfigurationSignatureElectroniqueTest`; BDD US-444 (application CE-01 à 06, points d'entrée CE-30 à 33);
    Karma `panneau-de-signature.spec.ts`; e2e `signatures.spec.ts` et EF-4.8-5.
- Négatives et restes :
  - **niveau LCCJTI** (D-04) toujours à l'organisme : le sceau VinaSign est le **cachet de la plateforme** sur
    l'empreinte, non une signature personnelle certifiée du professionnel; l'identité du signataire reste attestée
    par Télésoin (ADR-0025, ADR-0041). L'option 3 (session de signature VinaSign du professionnel) est le chemin si
    l'organisme exige davantage;
  - images du vrai serveur construites depuis les sources de VinaSign (`telesoin/outils/vinasign/preparer-images.sh`);
    sans elles, `SignatureVinaSignContratTest` est ignoré en le disant (`-Dvinasign.exige=true` le rend obligatoire);
  - deux écarts de VinaSign relevés par le harnais et signalés à son équipe : le jar ne déclare pas de
    `JdbcConnectionDetails` hors de spring-boot-docker-compose (le serveur ne démarre pas sur `VINASIGN_DB_URL`
    seul), et le jar déjà construit dans `serveur/target` était antérieur au point `/api/v1/empreintes/signature`;
  - enregistrement de Télésoin chez VinaSign (application cliente, JWKS, portée) et garde de la clé privée au coffre :
    exploitation;
  - **7.6** (signature de l'usager comme mécanisme de confirmation du service) : non livré dans ce lot. Il exigerait
    le parcours signataire de VinaSign (invité ou session intégrée, VS-ADR-007) et la réponse Q-7.6 de l'organisme;
    il reste nommé au registre (D-06).

> **Complété par ADR-0126** (2026-11-26) : l'option 3 — la signature personnelle du professionnel dans une session
> intégrée de VinaSign, identité attestée par Télésoin (`amr`, `auth_time`) — est livrée derrière un second port
> (`ServiceDeSignaturePersonnelle`), exigée par établissement et par configuration, niveau renforcé par défaut. Les
> établissements qui ne l'exigent pas gardent le sceau de cette décision. Les webhooks de VinaSign y sont reçus
> (signés HMAC, idempotents) pour tenir l'état des signatures personnelles. La signature de l'usager (7.6) reste non
> livrée : voir les défauts de VinaSign relevés par l'ADR-0126.

