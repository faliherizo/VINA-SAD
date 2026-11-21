# ADR-0054 — Export complet du dossier d'un usager : sources de la chronologie, archive ZIP, exclusions dites

- **Statut** : Proposé
- **Date** : 2026-11-21
- **Exigences** : Devis **3.8** (« La SOLUTION permet l'export complet du dossier selon les droits, les formats
  et les règles d'archivage de l'ÉTABLISSEMENT »); 16.13 (extractions journalisées); FONC-T01 (portée
  d'équipe).
- **Story** : US-419 (lot B4)
- **Prolonge** : ADR-0042 (chronologie et historique du dossier, lus par sources), ADR-0014 et ADR-0038
  (paquet de l'établissement : ZIP, manifeste SHA-256), ADR-0031 (journalisation des lectures), ADR-0035 (BDD).
- **Question ouverte** : 3.8 — format d'archivage attendu (PDF/A, FHIR, CDA).
- **Liquibase** : aucune (aucune table; aucune copie conservée).

## Contexte et problème

L'établissement pouvait exporter **toutes** ses données (paquet de réversibilité, ADR-0014 et ADR-0038) et
l'usager pouvait obtenir un rapport de santé de son espace; rien ne produisait le dossier **d'un** usager,
toutes rubriques réunies, pour l'archiver ou le transmettre. Le critère 3.8 exige cet export « selon les
droits » — une personne ne doit pas emporter plus qu'elle ne peut lire — et « selon les formats et les règles
d'archivage de l'établissement », que l'organisme n'a pas encore précisés (question 3.8).

## Facteurs de décision

- **Jamais plus que les vues séparées** : chaque rubrique sous sa propre permission et sa portée d'équipe.
- **Modules indépendants** : un module ne lit jamais les tables d'un autre (règle d'architecture).
- **Rien de tu** : une rubrique absente doit dire pourquoi (module non offert, droit manquant, non tenue),
  sinon l'archive se lit comme complète alors qu'elle ne l'est pas.
- **Vérifiable sans le logiciel** : empreinte de chaque fichier, recalculable par l'organisme.
- **Honnêteté sur le format** : ne pas prétendre à PDF/A, FHIR ou CDA tant que ce n'est ni demandé ni vrai.
- **Pas de dépendance nouvelle** : le dépôt Maven est hors ligne; OpenPDF 2.0.3 est déjà présent.
- **Minimisation** : pas de copie conservée sur le serveur; pas de NAM ni de nom dans le nom du fichier.

## Options envisagées

### A. D'où lire les rubriques
1. **Requête par table** dans l'infrastructure, comme le paquet de l'établissement : complet, mais contourne
   les permissions applicatives et lit les tables de chaque module.
2. **Les sources de la chronologie et de l'historique (ADR-0042)** (retenue) : chaque module fournit déjà
   `SourceDeLaChronologie` et `SourceDeLHistorique` sous ses propres droits. Il manquait de pouvoir
   distinguer « vide » de « refusé » : les deux ports gagnent `estLisible(contexte, usager)`, la même garde
   que la lecture, sans rien lire.
3. **Appeler les cas d'utilisation de chaque écran** : chacun journaliserait sa propre lecture (une dizaine
   de traces pour un export) et renverrait des vues d'écran, non un contenu archivable.

### B. Document lisible
1. **PDF rendu par OpenPDF** (retenu) : bibliothèque déjà présente hors ligne (attestation de destruction,
   extraction); police Liberation Sans, livrée dans l'archive d'OpenPDF, **incorporée** — les polices
   standard du PDF ne savent écrire que Windows-1252 et perdraient les flèches et guillemets du dossier.
2. **HTML autonome imprimable** : aucune bibliothèque, mais un document dont le rendu dépend du navigateur;
   écarté puisqu'un PDF est possible sans dépendance nouvelle.
3. **PDF/A** : exigerait des profils de couleur, des métadonnées XMP et une validation (veraPDF) absents hors
   ligne; écarté tant que l'organisme ne l'a pas demandé.

### C. Contenu structuré
1. **FHIR R4 (`Bundle` de `Composition`, `Observation`…)** : à définir avec l'organisme (profils, codes);
   écarté sans réponse à la question 3.8.
2. **CDA** : même raison.
3. **JSON propre à Télésoin, un fichier par rubrique** (retenu) : les vues mêmes que la chronologie
   (élément : titre, détail, dates d'effet et de consignation, auteur, équipe, signalements, compléments,
   lien; modification : objet, changements, auteur, date), instants en UTC; format nommé et documenté par le
   manifeste.

### D. Production
1. **Synchrone, en mémoire** (retenu) : un dossier est borné par les plafonds de ses sources; l'archive est
   produite entière avant le premier octet, de sorte qu'un refus ou une panne reste une erreur lisible.
2. **Tâche différée et fichier temporaire** : une copie de plus des renseignements de santé à protéger et à
   détruire, sans besoin démontré.

## Décision

**A2, B1, C3, D1.**

- **Domaine** (`domain/chronologie`) : `DossierExporte` (en-tête : usager — identifiant, nom, prénom, date de
  naissance —, établissement, auteur, instant au fuseau de l'établissement), son `Assemblage`, `RubriqueExclue`,
  `RaisonDExclusion` (`MODULE_INACTIF`, `DROIT_MANQUANT`, `NON_TENUE`), `PaquetDuDossier` et le port
  `ProducteurDuPaquetDuDossier`. Règles : **tout ou rien par rubrique** (si sa chronologie ou son historique
  est exclu, la rubrique entière l'est); la première raison consignée l'emporte (le module avant le droit);
  rubriques dans l'ordre de `RubriqueDuDossier`, éléments et modifications du plus ancien au plus récent, sans
  doublon; les **pièces jointes** figurent toujours parmi les exclusions (`NON_TENUE`, lot B3 bloqué par le
  chiffrement au repos).
- **Application** : `ExporterLeDossier` (contexte `chronologie`), mêmes `Sources` et `Acces` que
  `ConsulterLeDossierChronologique`. Permission propre **`usager.dossier.exporter`** (déclarée par le module
  `usager`; modèle « Pilotage clinique » seul par défaut; repli de rôle `ROLE_TS_PILOTAGE`); usager de
  l'établissement, sinon introuvable (404); portée d'équipe de cette permission (403). Acte journalisé
  **`EXPORTER_LE_DOSSIER_D_UN_USAGER`** (clinique), ajouté en fin d'`ActeJournalise`, réussi ou refusé.
- **Infrastructure** : `PaquetDuDossierZip` — `dossier.pdf` (`DossierEnPdf`), `rubriques/<rubrique>.json`
  (`DossierEnJson`), `manifeste.json` (format `telesoin-dossier-usager/manifeste/1` : origine, format
  d'archivage « non confirmé », algorithme, conventions, chaque fichier avec sa taille et son SHA-256,
  rubriques incluses avec leurs nombres, rubriques exclues avec leur raison, limites connues). Nom :
  `dossier-<identifiant au registre>-<jour de l'export>.zip`.
- **Adresse** : `GET /api/registre-usagers/{id}/dossier/export` → `application/zip`, `Content-Disposition`,
  `Cache-Control: no-store`, en-tête `X-Telesoin-Empreinte-Sha256` (empreinte de l'archive, que le manifeste ne
  peut contenir).
- **Écran** : bouton « Exporter le dossier » dans l'en-tête de la fiche de l'usager, visible avec la
  permission; nom et empreinte annoncés (`role="status"`), échec dit en clair avec ce qu'il faut faire
  (`role="alert"`).

## Conséquences

- L'export ne montre jamais plus que les vues séparées; une rubrique ajoutée à la chronologie entre d'office
  dans l'export. Une réalisation de port qui oublierait d'aligner `estLisible` sur sa lecture ferait dire
  « incluse, vide » au lieu de « exclue » : le **test de contrat** `SourcesDuDossierContratTest` l'éprouve
  contre chaque réalisation.
- **Critère 3.8 reste 🟡** : le format d'archivage n'est pas confirmé; le PDF n'est **pas** PDF/A, le JSON
  n'est **ni FHIR ni CDA**, et le manifeste le dit. Passer à PDF/A ou FHIR se fera derrière le même port
  (`ProducteurDuPaquetDuDossier`), sans toucher au domaine ni au cas d'utilisation.
- **Plafonds hérités** (ADR-0042) : 200 notes et 200 fiches au plus par lecture, et les limites des sources
  de santé; le manifeste les énonce dans `limites`. Un export réellement exhaustif d'un dossier très long
  demandera de lever ces plafonds pour l'export seul.
- **Règles d'archivage de l'établissement** (durée, lieu, signature de l'archive) : non paramétrées; à
  préciser avec la question 3.8. L'empreinte permet la vérification, non la preuve d'origine (pas de
  signature électronique de l'archive).
- **Pièces jointes** : absentes tant que le lot B3 n'est pas livré; l'archive le dit.
- **Décisions à valider** : la permission confiée au seul pilotage clinique; l'absence du NAM dans l'archive
  (identité : nom, prénom, date de naissance, identifiant au registre).
