# ADR-0130 — Export complet du dossier (sans plafond, pièces jointes, mémoire bornée) et lecture du registre des tentatives sur compte inconnu

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigences** : Devis **3.8** (export complet du dossier selon les droits, les formats et les règles d'archivage),
  **22.2** (formats documentés, exploitables, couramment utilisés), **3.7** (pièces jointes selon les droits),
  **18.13** et **16.13** (journalisation des authentifications et des actions de l'exploitation)
- **Stories** : US-507 (export complet), US-508 (registre des tentatives sur compte inconnu)
- **Migration** : Liquibase **174** (index de lecture du registre des tentatives)
- **S'appuie sur** : ADR-0042 (chronologie et ses plafonds), ADR-0054, ADR-0088, ADR-0099, ADR-0113 (export du
  dossier, FHIR R4, PDF/A-2b, sceau, plafonds levés pour les notes et les fiches), ADR-0061 (pièces jointes), ADR-0089
  (pièces des partenaires en quarantaine), ADR-0094 (antivirus), ADR-0031 (lectures journalisées), US-474 (registre des
  tentatives, Liquibase 155)
- **Questions ouvertes** : 3.8 et Q-22.2 (format d'archivage et format clinique normalisé attendus par l'organisme) —
  ⛔ inchangées

## Contexte et problème

**Export.** Après ADR-0113, l'export d'un dossier lisait les notes et les fiches entières, mais les volets du dossier de
santé gardaient les plafonds de l'écran (60 mesures, 30 alertes, 30 consultations, 10 synthèses) : un dossier suivi par
objets connectés depuis quelques mois sortait tronqué, sans que rien ne le dise. Les pièces jointes, tenues depuis le
lot B3 (ADR-0061), étaient encore dites « non tenues » par l'export. Enfin l'archive entière était produite dans un
tableau d'octets : avec des pièces jointes (jusqu'à 8 Mo chacune), la mémoire du serveur aurait suivi la taille du
dossier.

**Registre.** Les tentatives d'authentification sur un compte inconnu vont au registre d'exploitation de la plateforme
depuis US-474, sans établissement et par empreinte; ce registre ne se lisait qu'en base.

## Options considérées

### Lire les volets de santé entiers

1. **Méthode paginée par dépôt** (`duDossierParPage`, ordre total date + identifiant, page de 200) et lecture page après
   page par `LectureDUneRubrique.parPages` (retenue) : chaque requête est bornée, l'écran garde ses plafonds.
2. Appeler les méthodes existantes avec une limite « infinie » : une seule requête sans borne, contraire à la règle de
   `Pagination` (plafond de disponibilité).
3. Pagination par curseur (date, identifiant) : plus robuste aux insertions concurrentes, mais un type de plus par
   dépôt; le décalage suffit ici, un doublon dû à une insertion pendant l'export étant éliminé par l'assemblage.

### Pièces jointes dans l'archive

1. **Un port de lecture propre à l'export** (`SourceDesPiecesJointes`, domaine `chronologie`), réalisé par le module des
   pièces jointes (`PiecesJointesAuDossier`) sous la garde de leur consultation — permission
   `dossier-sante.pieces-jointes.consulter`, portée d'équipe (retenue). Le contenu se lit **à la demande du
   producteur, une pièce à la fois** (`DossierExporte.PiecesJointes.contenu`), déchiffré et revérifié contre son
   empreinte comme au téléchargement.
2. Lire les tables `piece_jointe` depuis l'infrastructure de l'export (comme le paquet de l'établissement) : un module
   lirait les tables d'un autre, et la portée d'équipe serait à refaire.
3. Joindre les contenus au `DossierExporte` en mémoire : la mémoire suivrait le nombre de pièces.

### Pièces jointes en FHIR R4

1. **`DocumentReference` par pièce, contenu dans `attachment.data`** (Base64), avec `contentType`, `size`, `title`,
   `creation` et `hash` — SHA-1, seul algorithme que R4 admet pour ce champ (retenue pour l'export d'un dossier). Un
   seul fichier, autoportant; l'écriture se fait en flux (Jackson, sérialiseur dédié), le contenu de chaque pièce lu au
   moment de l'écrire.
2. Ressources `Binary` séparées, référencées par `DocumentReference` : équivalent, une ressource de plus par pièce, sans
   gain pour un Bundle `document` lu hors ligne.
3. Référence seule (`attachment.url` vers l'API) : l'export ne serait pas complet hors de Télésoin. **Retenue pour le
   paquet de l'établissement seulement** (`fhir/dossiers.ndjson`, ADR-0113) : le paquet porte déjà chaque pièce une
   fois (`pieces-jointes/<usager>/<pièce>-<nom>`), `attachment.url` désigne ce fichier au lieu de le copier.

### Mémoire bornée

1. **Archive écrite dans un fichier temporaire chiffré** (`ArchiveTemporaire` : AES-256 en mode compteur sous une clé
   éphémère gardée en mémoire, fichier `rw-------`, empreinte SHA-256 du clair calculée à l'écriture), remise en flux par
   le contrôleur puis effacée à la fermeture du flux (retenue). L'archive reste entièrement produite avant le premier
   octet : un refus ou une panne restent une réponse d'erreur lisible.
2. Écrire directement dans la réponse HTTP : plus simple, mais une panne au milieu livrerait une archive tronquée sous
   un statut 200.
3. Fichier temporaire en clair : des renseignements de santé resteraient lisibles sur disque après une panne.

### Ce que l'export dit d'une pièce retirée

Une pièce **retirée** (motivé, souvent « mauvais usager ») est **décrite sans son contenu** : titre, catégorie, fichier,
empreinte, dépôt, retrait et motif. Livrer son contenu dans l'archive d'un usager auquel elle n'appartient peut-être
pas serait une fuite. Les pièces **en quarantaine ou refusées** (déposées par un partenaire, ADR-0089) vivent dans une
autre table et n'appartiennent pas au dossier : l'export ne les voit pas. Une **menace** n'entre jamais au dossier
(ADR-0094); une pièce admise « non analysée » est livrée avec ce verdict dit.

### Lecture du registre des tentatives

1. **Cas d'utilisation réservé à l'exploitation** (`ROLE_TS_SUPER_ADMIN`, refus par défaut), **journalisé**
   (`CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU`, refus compris), période en jours civils au fuseau de la plateforme
   (30 derniers jours par défaut, 400 au plus — le registre n'en garde pas davantage), page de 25 (200 au plus), les plus
   récentes d'abord, chaque tentative avec le nombre de tentatives de la période sur la même empreinte (fenêtre SQL)
   (retenue).
2. Ouvrir le registre à l'administration de chaque établissement : impossible, aucune tentative n'y est imputée.
3. Montrer un extrait de l'identifiant saisi : contraire à US-474 (seule l'empreinte est conservée).

## Décision

- **Domaine** : `PieceDuDossier`, `SourceDesPiecesJointes`, `DossierExporte.PiecesJointes` (lecteur par pièce, pièces
  livrées, contenus joints ou portés ailleurs), `RubriqueExclue.piecesJointes(raison)`; `PaquetDuDossier.Contenu`
  (contenu en mémoire ou tenu par le producteur, `ouvrir`, `taille`, `liberer`); `duDossierParPage` sur
  `DepotMesures`, `DepotAlertes`, `DepotConsultations`, `DepotSyntheses`; `TentativeSurCompteInconnu`,
  `RegistreDesTentativesSurCompteInconnu`; acte `CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU`.
- **Application** : `ConsulterLaChronologie.toutesLesEntrees` et `SanteAuDossier.tousLesElements`;
  `LectureDUneRubrique.parPages`; `PiecesJointesAuDossier`; `ExporterLeDossier` lit les sources de pièces (exclues pour
  module inactif ou droit manquant), précise au journal le nombre de pièces livrées (jamais un titre ni un nom de
  fichier), désigne les pièces sans les lire pour le paquet; `ConsulterLesTentativesSurCompteInconnu`.
- **Infrastructure** : `ArchiveTemporaire`; `PaquetDuDossierZip` (`rubriques/pieces_jointes.json`,
  `pieces-jointes/<identifiant>-<nom>`, empreintes au manifeste); `DossierEnPdf` (section « Pièces jointes »);
  `DossierEnFhir` (`DocumentReference` des pièces, écriture en flux); `ExportDuDossierController` (remise en flux,
  `Content-Length`, libération); `RegistreDesTentativesInconnues.pendant`; `TentativesSurCompteInconnuController`
  (`GET /api/exploitation/tentatives-sur-compte-inconnu?du&au&page&taille`).
- **Interface** : écran « Tentatives sur compte inconnu » (`/exploitation/tentatives-sur-compte-inconnu`, menu
  Administration de l'exploitation), libellés par clé (fr, en), aide.
- **Liquibase 174** : index `(survenue_a desc, identifiant)` sur `tentative_sur_compte_inconnu`.

## Conséquences

- Positives : l'export d'un dossier est **complet** — aucun volet tronqué, les pièces versées livrées à l'identique,
  vérifiables par leur empreinte, dans les deux formats; la mémoire ne suit plus la taille de l'archive (une pièce à la
  fois, ≤ 8 Mo); aucun clair laissé sur disque. L'exploitation lit le registre sans accès à la base, et sa lecture est
  tracée.
- Négatives / limites : le **contenu textuel** du dossier (éléments de chronologie) reste tenu en mémoire pendant
  l'assemblage — proportionnel au dossier, non à ses pièces; le **paquet d'archivage** (ADR-0092,
  `ProducteurDuPaquetDArchive.PaquetEnClair`) relit l'archive en octets pour la chiffrer : il suit encore la taille du
  dossier, pièces comprises; la pagination par décalage peut, pendant un export, manquer une entrée détruite au même
  instant. Le Bundle FHIR R4 reste **sans profil ni terminologie normalisée** et le format d'archivage reste **non
  confirmé** par l'organisme (questions 3.8 et Q-22.2, ⛔). Les tentatives sur compte inconnu ne sont pas rattachées à
  un établissement : l'écran ne les filtre ni par voie ni par empreinte (période seulement).
- Preuves : `DossierExporteTest`, `TentativeSurCompteInconnuTest`, `ExporterLeDossierTest` (pièces, santé sans plafond),
  `PiecesJointesAuDossierTest`, `ConsulterLesTentativesSurCompteInconnuTest`, `ArchiveTemporaireTest`,
  `PaquetDuDossierZipTest`, `PaquetDuDossierFhirTest`, `DossierEnPdfAVeraPdfTest` › dossierAvecPieces (veraPDF),
  `ExportCompletDuDossierSurPostgresTest` (PostgreSQL et Azurite, 250 mesures, 45 alertes, 45 consultations, 15
  synthèses, trois pièces réelles dont une retirée, deux formats), `RegistreDesTentativesInconnuesSurPostgresTest` ›
  lectureParPeriode, `TentativesSurCompteInconnuSurPostgresTest` › lectureJournalisee, BDD US-507 (application,
  infrastructure) et US-508 (points d'entrée), Karma `tentatives-compte-inconnu.spec.ts`, e2e
  `tentatives-sur-compte-inconnu.spec.ts` (axe-core, quatre largeurs).
