# ADR-0173 — Circuit de signatures par groupes ordonnés, selon le type de plan : matrice de l'établissement

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : addenda 1, Q18 (QM-06, QM-07 : « approbation configurable selon le type de plan ») et Q25
  (QM-17 : « une matrice pourra être fournie par l'établissement pour les documents à signatures multiples : groupes
  requis et ordre des signatures par groupe »); devis 4.8 (signature, cosignature et approbation selon les règles
  configurées) et 4.2 (PI, PSI, PTI); story US-556
- **S'appuie sur** : ADR-0041 (règles versionnées et datées, empreinte du contenu, une preuve d'identité par acte),
  ADR-0030 (plans d'intervention en versions, référentiel `type-de-plan`), ADR-0093 (sceau de chaque acte),
  ADR-0126 (signature personnelle), ADR-0171 (note signée hors ligne — inchangée), ADR-0090 (cloisonnement RLS),
  ADR-0123 (refus sous clé)

## Contexte et problème

ADR-0041 décrivait, par **type de document**, une règle unique : signature de l'auteur requise ou non, puis **une**
cosignature par un rôle, puis **une** approbation par un rôle. L'addenda 1 en demande davantage :

- **Q18** : le Devis distingue PI, PSI et PTI, et l'approbation doit être **configurable selon le type de plan**. Or
  toutes les versions de plan partageaient la règle « version-de-plan ».
- **Q25** : l'établissement fournira une **matrice** pour les documents à signatures multiples : quels **groupes**
  signent, et dans quel **ordre**. Une étape peut donc exiger plusieurs signatures, et un circuit compter plus de deux
  étapes.

Il fallait le faire sans casser les circuits en cours, sans réécrire un document signé, et sans développement à chaque
établissement (mandat « tout dynamique »).

## Facteurs de décision

- Configurable par l'établissement, versionné, journalisé, jamais rétroactif (comme ADR-0041).
- Les règles et dossiers existants continuent de fonctionner **tels quels** : même parcours, mêmes adresses, mêmes
  actes.
- Aucun `switch` sur le type de plan : un type de plan ajouté au référentiel reçoit sa règle sans livraison.
- L'appartenance à un groupe se lit **au moment de l'acte**, comme le rôle dans ADR-0041.
- Deux décisions concurrentes ne passent pas toutes deux; un document signé ne se modifie pas.

## Options envisagées

### A. Où tenir la matrice

1. **Généraliser la règle versionnée d'ADR-0041** : une version de `regle_de_signature` devient une case de la
   matrice — un type de document **et une déclinaison** (le type de plan, `*` pour tout le type) — dont le circuit est
   une liste d'étapes (`etape_de_regle_de_signature`) (retenue).
2. Une table « matrice » distincte, à côté des règles. Écartée : deux sources de vérité pour la même question (« que
   faut-il pour ce document ? »), et deux écrans d'administration.
3. Un type de document par type de plan (`version-de-pti`, `version-de-psi`…). Écartée : chaque type de plan ajouté
   par l'établissement exigerait une source de plus, donc une livraison; et la file, les adresses et l'historique se
   scinderaient.

### B. Ce qu'est un groupe

1. **Un rôle d'établissement ou une équipe de la structure organisationnelle** (`GroupeDeSignataires` : `ROLE` +
   code, ou `EQUIPE` + identifiant), lus à l'acte (retenue).
2. Une liste nominative de personnes. Écartée : un départ ou une absence bloquerait le circuit; la matrice de Q25
   parle de groupes.
3. La profession déclarée. Écartée comme dans ADR-0041 : elle ne fonde aucun droit.

### C. Comment numéroter les actes d'un circuit

1. **Un ordre par dossier** (`acte_de_signature.ordre` : 0 pour l'auteur, puis 1, 2…), clé (dossier, ordre); l'étape
   de chaque acte se déduit du circuit figé et de l'ordre (retenue). Deux décisions concurrentes calculent le même
   ordre : la seconde heurte la clé et reçoit 409, comme avant.
2. Garder la clé (dossier, étape) et inventer des étapes « COSIGNATURE_2 »… Écartée : liste codée, bornée.
3. Stocker le rang de l'étape sur l'acte. Écartée : redondant avec le circuit figé, et n'empêche pas de dépasser le
   nombre de signatures d'une étape sous concurrence.

### D. Ce que remet à zéro un refus, un retour, une nouvelle version

1. **Le refus (c'est aussi le retour à l'auteur, motif à l'appui) interrompt le circuit de ce contenu; la correction
   est une nouvelle version, qui est un autre document et repart de la première étape** (retenue).
2. Rouvrir l'étape refusée sur le même contenu. Écartée : un contenu jugé à corriger ne doit plus recevoir de
   signatures; et le circuit d'ADR-0041 se clôt déjà ainsi.
3. Reporter sur la nouvelle version les signatures des étapes non touchées. Écartée : chaque signature atteste une
   empreinte; la reporter attesterait un contenu que le signataire n'a pas vu.

## Décision

**Matrice.** Une version de règle porte désormais sa **déclinaison** (`regle_de_signature.declinaison`, `*` par
défaut) et son **circuit** : de 1 à 10 étapes rangées de 1 à N, chacune avec sa nature (cosignature ou approbation),
son groupe (rôle ou équipe) et le nombre de signatures distinctes attendues (1 à 10) — `D/signature/EtapeDuCircuit`,
`GroupeDeSignataires`, `ExigencesDeSignature(signatureRequise, etapes)`. Pour une version de plan, la déclinaison
est l'identifiant de la valeur du référentiel `type-de-plan` (PI, PII, PSI, PTI, plan de soins, et tout type ajouté) :
la source le déclare (`SourceDeDocuments.declinaisons`, méthode par défaut vide pour les autres types) et le
document le porte (`DocumentSignable.declinaison`). Clé (établissement, type, déclinaison, rang).

**Règle applicable.** Le jour de la signature de l'auteur, la règle propre à la déclinaison en vigueur ce jour-là,
sinon la règle générale du type (`ReglesDeSignature.applicable`). Elle est **figée** sur le dossier
(`etape_de_document_signe`), comme les deux rôles l'étaient : une version publiée après coup ne change rien à un
circuit commencé.

**Parcours.** L'étape ouverte est la première qui n'a pas reçu toutes ses signatures (`DossierDeSignature
.etapeEnCours`); une étape ne s'ouvre que lorsque la précédente est complète. Peut décider l'étape ouverte toute
personne qui n'est pas l'auteur, **n'a pas déjà décidé sur ce dossier** (une personne ne compte qu'une fois dans un
circuit) et fait partie du groupe maintenant; sa qualité consignée est le rôle, ou l'équipe (identifiant et
libellé). Refus sous clé traduits : `refus.domaine.signature.circuit.*` (hors du rôle, hors de l'équipe, étape
précédente à compléter, étape non exigée…).

**Remise à zéro.** Un refus motivé, à n'importe quelle étape — c'est aussi le **retour** à l'auteur — interrompt le
circuit : aucune étape ne s'ouvre plus sur ce contenu, et les signatures déjà données restent à son dossier. Une
**nouvelle version** du plan remplace la précédente : la version remplacée (`DocumentSignable.estRemplace`) ne reçoit
plus de décision (409), sort de la file et montre son circuit « interrompu »; la nouvelle version se signe et repart
de l'étape 1, sous la règle en vigueur le jour de sa signature. Rien n'est reporté d'une version à l'autre.

**Reprise de l'existant (Liquibase 212).** Chaque règle publiée et chaque document signé avant la matrice reçoivent
le circuit **équivalent** : cosignature au rang 1 si un rôle cosignataire était exigé, approbation au rang suivant si
un rôle approbateur l'était, une signature chacune. Les colonnes `role_cosignataire` et `role_approbateur` restent
(ajout seul) mais ne sont plus écrites. Les actes d'avant gardent un ordre vide et se relisent par leur étape et leur
instant. Le constructeur `ExigencesDeSignature(signatureRequise, roleCosignataire, roleApprobateur)` et la forme
`POST /api/signatures/regles` sans `etapes` restent acceptés : ils décrivent ce même circuit.

**Administration.** `GET /api/signatures/regles` rend, par type de document, la règle générale et une case par
déclinaison, avec les rôles et les **équipes actives** qu'une étape peut nommer; `POST /api/signatures/regles`
accepte `declinaison` et `etapes`. Chaque groupe nommé doit être un rôle actif ou une équipe active (sinon 422 sous
`refus.application.signature.circuit.groupe-inactif`); la déclinaison, une déclinaison active de la source (sinon
422). Permission `dossier-sante.signatures.configurer`; actes journalisés (`CONSULTER_LES_REGLES_DE_SIGNATURE`,
`PUBLIER_UNE_REGLE_DE_SIGNATURE`). Écran `/signatures/regles` : la matrice et la publication d'un circuit (étapes
ajoutées, montées, descendues, retirées). Panneau de signature : le circuit étape par étape (groupe, signatures
obtenues sur requises, état en texte), « version remplacée » le cas échéant; la file indique l'étape.

## Conséquences

- Positives : Q18 et Q25 couverts sans liste codée; un type de plan ajouté au référentiel a sa case; les circuits en
  cours avant la migration se poursuivent sans changement; le circuit est lisible au panneau et dans la file.
- Négatives : deux décisions simultanées sur une même étape à plusieurs signatures se gênent (la seconde reçoit 409
  et la personne relit) — accepté, comme la course de deux cosignatures dans ADR-0041. La file relit le document de
  chaque dossier qui s'offre à la personne, pour écarter les versions remplacées : une lecture de plus par dossier
  ouvert à la personne.
- Les sceaux (ADR-0093), la signature personnelle (ADR-0126) et la note signée hors ligne (ADR-0171) sont inchangés :
  ils agissent sur l'acte accordé, quelle que soit son étape.
- À valider par l'organisme : la règle « une personne ne compte qu'une fois par circuit » et le traitement du retour
  comme un refus motivé.

## Preuves

- Domaine : `CircuitDeSignatureTest` (groupes, étapes, déclinaisons, parcours, remise à zéro; 100 % des lignes et
  branches des classes du circuit), `SignatureDesDocumentsTest` (inchangé, vert : la règle d'avant se parcourt comme
  avant); BDD domaine US-556 CE-01 à CE-07.
- Application : `CircuitDeSignatureApplicationTest` (matrice, parcours par type de plan, repli sur la règle générale,
  refus, nouvelle version, refus sous clé), `SignaturesApplicationTest`; BDD application US-556 CE-01 à CE-08.
- PostgreSQL réel : `CircuitDeSignatureSurPostgresTest` (matrice relue, circuit figé, concurrence par la clé d'ordre,
  ajout seul, RLS et commentaires, **reprise sur une base migrée jusqu'à la veille de 212**),
  `SignaturesSurPostgresTest`; BDD points d'entrée US-556 CE-01 à CE-09 (201, 200, 409, 400, 422, 403, 404).
- Interface : Karma (`regles-de-signature`, `panneau-de-signature`, `service-signatures`, `signatures`), e2e
  `scenarios/circuit-de-signatures.spec.ts` (cas `circuit-de-signatures.cas.md`, données
  `e2e/donnees/circuit-de-signatures.json`), `signatures.spec.ts`, exigence EF-4.8-7; axe-core sans violation dans
  chaque état, quatre largeurs.

## Liens

- Code : `telesoin-domain/…/signature/{EtapeDuCircuit,GroupeDeSignataires,Declinaison,ExigencesDeSignature,
  DossierDeSignature,ReglesDeSignature}.java`, `telesoin-application/…/signature/{ConfigurerLesSignatures,
  SignerLesDocuments,FileDesSignatures,EquipesDesSignataires,LectureDesSignatures}.java`,
  `telesoin-application/…/plan/VersionsDePlanSignables.java`, `telesoin-infrastructure/…/signature/
  {DepotReglesDeSignatureJdbc,DepotDossiersDeSignatureJdbc,EtapesDuCircuitJdbc}.java`.
- Migration : `telesoin-bootstrap/src/main/resources/db/changelog/212-circuit-de-signature-par-groupes.sql`.
