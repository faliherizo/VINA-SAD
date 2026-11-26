# Propriété des données, changements de localisation, dépendances et plan de sortie

> Livrable documentaire du Devis, critères **20.1** (propriété, aucune utilisation secondaire),
> **20.2** (accès aux données pendant le contrat : méthodes, contrôles d'accès, chiffrement,
> journalisation, formats, limites de volume, délais et coûts), **20.5** (changement de localisation,
> de sous-traitant critique ou de chaîne de service), **20.6** (évaluation périodique des risques des
> tiers et dépendances), **22.1** (stratégie de sortie) et **22.3** (délais, efforts, coûts, volumes,
> canaux et assistance de sortie). Révision 2026-11-24 (§ 5 ajouté, § 4 complété : archive chiffrée,
> ADR-0083; § 5.5 : export du dossier en FHIR R4 et son exemple, ADR-0088). Ce qui relève de l'hébergeur est marqué « à confirmer par l'hébergeur »; les coûts,
> volumes et fréquences sont « à fixer » (§ 6), jamais estimés ici.

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 20.1 Propriété; aucune utilisation secondaire, analytique ou d'IA sans autorisation écrite | § 1 | Contrat 10.09; ADR-0016, ADR-0027 (`RegistreDesAutorisationsIa`, `AutorisationIaRequise`); export libre par l'établissement (`ExporterLesDonnees`, ADR-0014); extraction d'évaluation pseudonymisée réservée à un rôle de l'établissement (`ROLE_TS_EXTRACTION`, sel `TELESOIN_SEL_PSEUDONYMISATION`) |
| 20.5 Changement de localisation, sous-traitant ou chaîne de service communiqué au préalable | § 2 | Contrat 10.13.02 (liste et modifications préautorisées); `05_processus_de_changement.md` § 1 (changement d'hébergement ou de sous-traitant = majeur); région du contrat du tenant parmi des régions canadiennes configurées (`ContratDeLicence.regionDHebergement`, `telesoin.hebergement.regions`); verrou de lieu des moteurs d'IA (ADR-0027) |
| 20.6 Registre des dépendances, évaluation périodique | § 3 | [10](10_gouvernance_raci_tiers_et_composantes.md) §§ 3, 5; [02](02_nomenclature_logicielle_sbom.md) (nomenclature); [03](03_gestion_des_vulnerabilites_et_correctifs.md), [04](04_registre_des_correctifs.md); [01](01_hypotheses_decisions_risques.md) (registre des risques) |
| 22.1, 22.3 Stratégie et plan de sortie | § 4 | `domain/donnees/FinDeContrat`, `application/donnees/ConduireLaFinDeContrat` (échéance de 30 jours, paquet, remise, accusé sur empreinte); `ProducteurDePaquetZip` (CSV, JSON Lines, dictionnaire, manifeste SHA-256; ADR-0014, ADR-0038); archive chiffrée pour la clé du destinataire (`ProductionPourLeDestinataire`, `ChiffreurOpenPgp`; ADR-0083); `DetruireLesDonnees`, `AttestationEnPdf`; e2e `fin-de-contrat.spec.ts` |
| 20.2 Accès aux données pendant le contrat | § 5 | `ExporterLesDonnees`, `GererLesDemandesDeTransmission`, `GererLaCleDuDestinataire` (ADR-0083); vues analytiques (ADR-0079); journal `EXPORTER_LES_DONNEES` précisé de la clé; e2e `export-des-donnees.spec.ts`; `DechiffrementParGnuPgTest`; export du dossier d'un usager en FHIR R4 et son exemple (22.2, ADR-0088, § 5.5) |

---

## 1. Propriété et absence d'utilisation secondaire (20.1)

**Engagement (à signer — [dossier](24_dossier_a_signer.md), S-15)** : l'organisme public demeure propriétaire de ses données, documents,
configurations et métadonnées (Contrat 10.09). Le SOUMISSIONNAIRE n'en fait **aucune utilisation
secondaire, analytique ou d'intelligence artificielle** sans autorisation écrite de l'organisme.

Ce que la solution garantit par construction :

| Garantie | Mécanisme |
|---|---|
| Aucun traitement d'IA par défaut | Module `ia-assistance` inactif; règles locales; modèle sollicité seulement sous autorisation écrite en vigueur au registre (ADR-0016, ADR-0027) |
| Accès libre aux données, sans contrepartie | Export complet par l'administration de l'établissement, à tout moment, journalisé (`EXPORTER_LES_DONNEES`) |
| Configurations et métadonnées incluses | Le paramétrage (référentiels, rôles, formulaires, cycles de vie) est dans les tables de l'établissement et sort avec l'export; dictionnaire généré des commentaires PostgreSQL |
| Analyse statistique | Extraction pseudonymisée **par l'établissement** (rôle d'extraction), non par le fournisseur |
| Accès du fournisseur aux données | Seulement par un accès de soutien approuvé par l'établissement, borné et journalisé (ADR-0037) |

Ce que la solution ne garantit pas seule : les accès d'infrastructure (base, sauvegardes) relèvent
de la procédure des accès privilégiés ([13](13_acces_privilegies_comptes_et_avis_de_vulnerabilite.md) § 1)
et de l'hébergeur.

---

## 2. Procédure de changement de localisation, de sous-traitant critique ou de chaîne de service (20.5)

| # | Étape | Responsable | Référence |
|---:|---|---|---|
| 1 | Identifier le changement : nouvelle région ou nouveau centre d'hébergement, nouveau sous-traitant ou remplacement, nouveau fournisseur de modèle d'IA, nouvel outil de soutien recevant des données | Exploitation / RSI-F | — |
| 2 | Évaluer : lieu (Canada exigé, 20.3), sécurité, contrat (dont « sans entraînement » pour l'IA), RENA (Contrat 10.13.03), effet sur la matrice des responsabilités | RSI-F | [10](10_gouvernance_raci_tiers_et_composantes.md) |
| 3 | **Demande d'autorisation préalable** à l'organisme pour toute modification de la liste des sous-contractants (Contrat 10.13.02) et **avis préalable** pour tout changement de localisation ou de chaîne de service (20.5); délai de préavis *à fixer* (Q-20.5) | Gestionnaire de service | Contrat 10.13.02 |
| 4 | Traiter comme **changement majeur** : comité de changement, acceptation de l'organisme | SOUM, ORG | [05](05_processus_de_changement.md) §§ 1, 5 |
| 5 | Mettre à jour la configuration : régions offertes (`telesoin.hebergement.regions`), région du contrat du tenant, lieu déclaré des moteurs d'IA (le démarrage refuse un lieu hors du Canada) | Exploitation | ADR-0027 |
| 6 | Mettre à jour la liste des tiers, le registre des dépendances (§ 3) et la note de version | Exploitation | — |

Un changement de localisation qui sortirait du Canada est **refusé** : il contreviendrait à 20.3 et
au Contrat 10.23.04; la configuration des moteurs d'IA le refuse déjà au démarrage.

---

## 3. Registre des dépendances et des tiers; évaluation périodique (20.6)

### 3.1 Registre initial

Établi à partir du dépôt; aucune cote de risque n'est inventée : la colonne « Évaluation » se remplit
à la première revue.

| Dépendance | Catégorie | Criticité pour le service | Données reçues | Inventaire source | Évaluation |
|---|---|---|---|---|---|
| Microsoft Azure (Canada Central, Canada East) | Service infonuagique, sous-traitant | Critique | Toutes | ADR-0133; [`02_architecture/15`](../02_architecture/15_hebergement_de_production_azure.md) | À la souscription; dépendance à un seul fournisseur atténuée par l'export complet et l'architecture en ports; qualification Pb-E-M (QR-30) |
| PostgreSQL | Composant logiciel | Critique | Toutes (exécuté chez l'hébergeur) | Nomenclature, `docker-compose.yml` | Première revue |
| Spring Boot, Java | Composant logiciel | Critique | — | Nomenclature | Première revue (soutien de la branche 3.5 : [10](10_gouvernance_raci_tiers_et_composantes.md) § 5) |
| Angular, nginx | Composant logiciel | Critique | — | Nomenclature | Première revue |
| LiveKit, coturn | Composant logiciel | Élevée (appels) | Flux média chiffrés | `docker-compose*.yml` | Première revue |
| Expo, React Native; magasins d'applications | Composant logiciel, distribution | Élevée (application mobile) | Aucune | Nomenclature, `eas.json` | Première revue |
| Fournisseur d'identités de l'établissement | Service de l'organisme | Critique (connexion) | Identifiant, attributs | ADR-0025 | Hors périmètre du fournisseur; dépendance suivie |
| Relais SMTP de l'établissement | Service de l'organisme | Moyenne | Adresse | `PasserelleCourrielSmtp` | Idem |
| Fournisseur de modèle d'IA | Service tiers | Selon le système | Selon la fiche | [15](15_declaration_de_l_intelligence_artificielle.md) § 4 | Avant toute offre |
| GitHub (dépôt, CI, Dependabot) | Chaîne de livraison | Élevée (livraison) | Aucune | `.github/` | Première revue |
| Billetterie, téléphonie, supervision, coffre, CDN/WAF | Services tiers | À qualifier | Selon l'outil | Non choisis (Q-13.6) | À la sélection |

### 3.2 Évaluation périodique

| Critère d'évaluation | Source |
|---|---|
| Lieu de traitement et de stockage (Canada) | Contrat du tiers, déclaration de lieu |
| Vulnérabilités ouvertes et délais | Registre des correctifs, Dependency-Check, `npm audit`, Trivy |
| Fin de soutien annoncée | Veille des éditeurs ([10](10_gouvernance_raci_tiers_et_composantes.md) § 5) |
| Incidents du tiers ayant touché le service | Registres d'incidents et de sécurité |
| Certifications et attestations du tiers | À obtenir du tiers |
| Solution de remplacement | Ports et adaptateurs : un tiers est un adaptateur remplaçable (ex. moteurs d'IA, passerelle de courriel) |

Fréquence de la revue complète et forme du compte rendu à l'organisme : *à fixer* (Q-20.6). Toute
nouvelle dépendance livrée apparaît à la nomenclature (porte de la chaîne de livraison).

---

## 4. Stratégie et plan de sortie (22.1, 22.3)

La stratégie de sortie tient en trois engagements, chacun appliqué par le code : **tout restituer** (le
paquet emporte toutes les tables de l'établissement — données, métadonnées, paramétrage, journaux,
pièces jointes — avec le dictionnaire et le manifeste qui les rendent exploitables par une autre
solution, ADR-0014, ADR-0038), **le remettre de façon sûre** (archive chiffrée pour la clé publique du
destinataire désigné par l'organisme, ADR-0083; remise consignée, accusé sur empreinte), puis
**effacer** après confirmation (22.4).

| Élément (22.3) | Ce que le dépôt établit | À fixer |
|---|---|---|
| **Délais** | Paquet de fin de contrat dans les **30 jours** suivant l'expiration (Contrat 10.06), échéance fixée par le code à l'engagement de la clôture; clôture refusée sans remise consignée; destruction après confirmation de la récupération, attestation dans les **60 jours** (Contrat 10.23.06 b) iv)) | — |
| **Efforts** | Production automatisée du paquet (aucune opération manuelle sur les données); réimport vérifié sur PostgreSQL (ADR-0038) | Assistance humaine à la migration vers une autre solution (Q-22.3a) |
| **Coûts** | La stratégie de sortie prévue au Devis est incluse dans le montant total de la soumission; une assistance qui excède le Devis fait l'objet d'une offre de services (Contrat 10.05) | Ligne du bordereau de prix (Q-22.3b) |
| **Volumes** | Le manifeste de chaque paquet donne lignes et octets par fichier | Volumes prévisionnels par établissement (Q-22.3c) |
| **Formats** | ZIP : CSV UTF-8 (RFC 4180) et JSON Lines typé par table, dictionnaire (JSON, CSV), manifeste SHA-256 (ADR-0014, ADR-0038) | Profil FHIR R4 éventuel (Q-22.2, lot TI 16) |
| **Canaux sécurisés** | Paquet produit par l'exploitation; **archive chiffrée en OpenPGP (AES-256, intégrité) pour la clé publique du destinataire** que l'établissement enregistre — le paquet de fin de contrat comme l'export courant (ADR-0083), déchiffrable par GnuPG; remise consignée; accusé de réception de l'organisme sur l'empreinte SHA-256 de l'archive déchiffrée; export de l'établissement par session authentifiée et journalisée | Canal de remise du fichier chiffré convenu (Q-22.3d); signature de l'archive par le fournisseur (Q-20.2b); refus de l'export en clair (Q-20.2a) |
| **Services d'assistance** | Dictionnaire de données et modèle de données (`02_mcd.md`) remis avec le paquet | Durée et forme de l'assistance (Q-22.3a) |

Étapes : (1) l'organisme annonce la fin ou le non-renouvellement; (2) l'exploitation engage la
clôture, l'échéance de 30 jours est fixée; l'organisme s'assure que la clé publique de son
destinataire est enregistrée (§ 5.3); (3) paquet produit, chiffré pour cette clé, remis, accusé sur
empreinte; (4)
l'organisme confirme la récupération; (5) destruction sur instruction, journal d'effacement,
attestation (22.4, 🟡 tant que les sauvegardes et répliques de l'hébergeur ne sont pas couvertes).

---

## 5. Accès aux données pendant le contrat (20.2)

L'organisme accède à ses données à tout moment, sans intervention du fournisseur et sans contrepartie
(Contrat 10.09). Cette section décrit les méthodes offertes et, pour chacune, ses contrôles, son
chiffrement, sa journalisation, ses formats, ses limites, ses délais et ses coûts.

### 5.1 Méthodes disponibles

| Méthode | Ce qu'elle donne | Qui | Preuve |
|---|---|---|---|
| **Consultation directe autorisée** | Les écrans de la solution, selon les permissions de chaque rôle | Comptes de l'établissement | Navigation servie par permission (`NavigationParPermissionTest`) |
| **Extraction complète sécurisée** | L'archive de toutes les données de l'établissement, à la demande, à l'écran « Données de l'établissement » ou par `GET /api/administration/donnees/export` | Administration de l'établissement (`plateforme.donnees.exporter`) | `ExporterLesDonnees`, `DonneesDeLEtablissementSurPostgresTest`, e2e `export-des-donnees.spec.ts` |
| **Transmission sur demande de l'organisme** | La même archive, inscrite en réponse à une demande consignée avec le délai fixé par l'organisme (Contrat 10.23.03 d) vi)) | Administration de l'établissement | `GererLesDemandesDeTransmission` |
| **Interface documentée** | API REST décrite en OpenAPI (`/v3/api-docs`); vues analytiques pseudonymisées en lecture seule pour tout outil de BI (ADR-0079); extraction d'évaluation pseudonymisée (`ROLE_TS_EXTRACTION`) | Comptes habilités; rôle de lecture de l'organisme pour les vues | ADR-0079 |
| **Journal sur demande** | Le journal d'utilisation exporté en CSV sur une période (Contrat 10.12.02) | Administration, pilotage | `ExporterLeJournal` |
| **Export du dossier d'un usager** | Le dossier d'un usager, rubriques lisibles et exclusions dites, en archive ZIP (PDF lisible, JSON par rubrique, manifeste) ou en Bundle FHIR R4 de type `document`, depuis la fiche de l'usager ou par `GET /api/registre-usagers/{id}/dossier/export?format=ARCHIVE\|FHIR_R4` (ADR-0054, ADR-0088) | Pilotage clinique (`usager.dossier.exporter`), portée d'équipe | `ExporterLeDossier`, `ExportDuDossierSurPostgresTest`, e2e `export-du-dossier.spec.ts` |
| **Paquet de fin de contrat** | La même archive, produite par l'exploitation au terme (§ 4) | Exploitation (`ROLE_TS_SUPER_ADMIN`) | `ConduireLaFinDeContrat` |

### 5.2 Contrôles d'accès

- Permission résolue `plateforme.donnees.exporter` (par défaut, rôle d'administration de l'établissement),
  exigée **deux fois** : avant le premier octet (un refus reste une réponse 403 lisible) et à l'écriture.
- Cloisonnement : l'archive ne contient que les lignes de l'établissement du compte, ou communes à tous; une
  table que rien ne classe fait refuser l'export (`PerimetreDeLExport`).
- Secrets d'authentification (mots de passe, seconds facteurs, codes de secours) exclus, avec le motif écrit au
  dictionnaire.
- La clé du destinataire s'enregistre sous la même permission que l'export : qui peut emporter les données décide
  pour qui elles sont chiffrées.

### 5.3 Chiffrement

- **En transit** : TLS entre le poste et la plateforme (relais nginx, hébergeur).
- **De l'archive** (ADR-0083) : si l'établissement a enregistré la **clé publique OpenPGP du destinataire** que
  l'organisme désigne, l'archive est chiffrée pour elle, en flux — OpenPGP (RFC 4880), AES-256 avec paquet
  d'intégrité, clé de session chiffrée pour la sous-clé RSA (≥ 3072 bits) ou ECDH (≥ 256 bits) du destinataire.
  Fichier `.zip.gpg`, déchiffré par GnuPG ou tout outil OpenPGP :
  `gpg --output donnees.zip --decrypt donnees-<établissement>-<date>.zip.gpg`. Seul le détenteur de la clé privée
  peut l'ouvrir; la plateforme ne la détient jamais. Une clé trop faible, révoquée, expirée, privée ou sans
  sous-clé de chiffrement est refusée à l'écran, avec ce qu'il faut corriger.
- **Sans clé enregistrée**, l'archive est remise **en clair**, comme avant ADR-0083. L'organisme peut exiger que
  l'export soit alors refusé (Q-20.2a).
- **Au repos sur la plateforme** : le paquet n'est **jamais conservé**; seule sa preuve l'est (empreintes,
  volumes, auteur, date, clé du destinataire).

### 5.4 Journalisation

- Chaque export et chaque paquet de fin de contrat : acte `EXPORTER_LES_DONNEES` au journal scellé (ADR-0013),
  avec l'auteur, l'établissement, l'issue (accordé ou refusé) et la **précision** de la forme de l'archive —
  « Archive chiffrée OpenPGP pour la clé <empreinte> » ou « Archive en clair ».
- Chaque clé enregistrée ou remplacée : acte `ENREGISTRER_LA_CLE_DU_DESTINATAIRE`, précisé de l'empreinte, de
  l'algorithme et de la taille; registre des clés en ajout seul.
- Preuve de chaque paquet consultable à l'écran : empreinte SHA-256 de l'archive et de chaque fichier, empreinte
  et taille du fichier chiffré, clé du destinataire, demande servie.
- Demandes de transmission et remises consignées au registre, avec le délai de l'organisme.

### 5.5 Formats

ZIP contenant, pour chaque table, un CSV UTF-8 (RFC 4180) et un JSON Lines typé (dates ISO 8601 UTC, binaires en
Base64), le dictionnaire des données (JSON et CSV, tiré des commentaires du schéma), les pièces jointes en clair
dans l'archive, et le manifeste (`telesoin-paquet-de-donnees/2`) donnant lignes, octets et empreinte SHA-256 de
chaque fichier (ADR-0014, ADR-0038). Enveloppe OpenPGP binaire quand une clé est enregistrée (ADR-0083). Réimport
éprouvé dans un schéma PostgreSQL vierge (`ReimportDuPaquet`).

**Format clinique normalisé — FHIR R4 (critère 22.2, ADR-0088).** Le dossier d'un usager s'exporte aussi en un
fichier JSON FHIR R4 (`application/fhir+json`, `dossier-<identifiant>-<jour>.fhir.json`, empreinte SHA-256 en
en-tête) : un `Bundle` de type `document` dont la `Composition` donne une section par rubrique — les rubriques
exclues avec leur raison, l'historique des modifications en narratif, les limites de l'export —, suivie du
`Patient` (sans NAM), de l'`Organization` et d'une ressource par élément : `Condition` (problèmes de santé),
`AllergyIntolerance`, `MedicationStatement`, et `DocumentReference` pour les autres rubriques. Les libellés restent
en texte libre : aucun code SNOMED CT, CIM-10, DIN ni LOINC n'est porté ni inventé. Les codes de Télésoin
(rubriques, raisons d'exclusion, type de document, identifiants des éléments) sont placés dans `coding` sous des
systèmes propres à l'établissement, `urn:telesoin:etablissement:<code>:…`, décrits par l'ADR-0088. La structure est
vérifiée à chaque construction par des règles minimales de FHIR R4 (types, `id`, renvois internes résolus,
cardinalités requises, contraintes du document).

**Exemple d'export** : [`16_exemple_export_dossier_fhir_r4.json`](16_exemple_export_dossier_fhir_r4.json), produit
par l'essai `ExportDuDossierSurPostgresTest` › exempleFhirSurLaDemonstration sur PostgreSQL réel et les données de
démonstration (dossier fictif de Louise Tremblay, établissement SQ-CN; ses dates suivent le jour de l'essai).
Régénération, depuis `telesoin/telesoin-api` : `mvn -o -q verify -pl telesoin-bootstrap -am
-Dtest=ExportDuDossierSurPostgresTest -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
-Dexemple-fhir.consigner=true`. Le format d'archivage de l'établissement reste **à confirmer** (questions 3.8 et
Q-22.2 : profil canadien ou québécois, terminologies, système de codes attribué); le PDF de l'archive n'est pas
validé PDF/A.

**Dossiers cliniques du paquet de l'établissement en FHIR R4 (critère 22.2, ADR-0113).** Le paquet ZIP contient
aussi `fhir/dossiers.ndjson` : une ligne par usager, chacune le `Bundle` FHIR R4 de type `document` de son dossier
entier, produit par le même producteur que l'export d'un dossier (ADR-0088), référencé au manifeste avec son
empreinte et son nombre de lignes. **Exemple** :
[`16_exemple_paquet_fhir_r4.ndjson`](16_exemple_paquet_fhir_r4.ndjson), produit par
`DonneesDeLEtablissementSurPostgresTest` › dossiersFhirDuPaquet sur les données de démonstration fictives
(`-Dexemple-fhir-paquet.consigner=true`).

**Export complet et pièces jointes (critères 3.8 et 22.2, ADR-0130).** L'export d'un dossier n'est plus tronqué :
chaque rubrique, dossier de santé compris, est lue entière, page après page. Les pièces jointes versées au dossier y
entrent selon le droit de les consulter : dans l'archive, `rubriques/pieces_jointes.json` les décrit (catégorie,
titre, fichier, type, taille, SHA-256, dépôt, verdict antivirus, retrait) et chaque contenu figure en clair sous
`pieces-jointes/<identifiant>-<nom>`, son empreinte au manifeste scellé; en FHIR R4, chaque pièce est un
`DocumentReference` dont `attachment.data` porte le contenu (Base64), avec `size` et `hash` (SHA-1, seul algorithme
admis par R4). Une pièce retirée du dossier est décrite sans son contenu (`entered-in-error`); les pièces déposées
par un partenaire, en quarantaine ou refusées, n'appartiennent pas au dossier. Au paquet de l'établissement, qui
porte déjà chaque fichier sous `pieces-jointes/<usager>/<pièce>-<nom>`, le Bundle de `fhir/dossiers.ndjson` désigne
ce fichier par `attachment.url` au lieu de le copier.

### 5.5.1 Sceau de l'archive et vérification hors ligne (Q-20.2b, ADR-0113)

Le **manifeste** de chaque archive — celle de l'établissement, celle de fin de contrat et celle d'un dossier — porte
l'empreinte SHA-256 de chaque autre fichier; il est **scellé** par le fournisseur de signature de l'établissement,
le même qui scelle les actes (ADR-0093) : `manifeste.sceau.json` (format `telesoin-sceau-du-manifeste/1` :
empreinte, fournisseur, instant, horodatage) et, si le fournisseur produit une signature, `manifeste.p7s` (CMS
détaché, DER, horodaté RFC 3161 avec VinaSign). Seule l'empreinte du manifeste part chez le fournisseur. Un
fournisseur injoignable fait échouer l'export : aucune archive n'est remise non scellée.

Vérification **sans Télésoin**, après déchiffrement éventuel (`gpg --decrypt`) et décompression :

1. `openssl cms -verify -binary -inform DER -in manifeste.p7s -content manifeste.json -CAfile chaine.pem -out
   /dev/null` — la chaîne de certification est celle du fournisseur (VinaSign : ICP publiée de Vina IT Solution);
   « Verification successful » atteste que le manifeste n'a pas changé depuis son scellement, par qui et quand;
2. pour chaque fichier, `sha256sum <fichier>` doit égaler son `sha256` au manifeste (`jq -r '.fichiers[] |
   "\(.sha256)  \(.nom)"' manifeste.json | sha256sum -c` sous Linux).

Avec le fournisseur `interne` (défaut), il n'y a pas de `manifeste.p7s` : `sha256sum manifeste.json` doit égaler
l'`empreinte` de `manifeste.sceau.json` et de la preuve du paquet consultable à l'écran — preuve interne, sans tiers.

### 5.6 Limites de volume

- **Côté serveur, aucune limite** : l'archive et son chiffrement sont écrits en flux (lots de 1 000 lignes,
  tampons OpenPGP de 64 Kio), sans copie en mémoire ni sur disque; une transaction en lecture répétable en
  fait une photographie cohérente.
- **Par l'écran**, le navigateur retient l'archive en mémoire avant de l'enregistrer : au-delà de quelques
  centaines de mégaoctets, appeler directement `GET /api/administration/donnees/export` (par exemple avec
  `curl`) avec une session de l'administration. Mesure sur les volumes réels : à faire avec les volumes
  prévisionnels de l'organisme (Q-22.3c).
- Le relais coupe une réponse **silencieuse** plus de 30 s (`proxy_read_timeout`); un export en flux ne l'est pas.

### 5.7 Délais de production

- Export à la demande : **immédiat**, produit pendant la requête; sa durée dépend du volume (à mesurer, Q-22.3c).
- Demande de transmission de l'organisme : remise dans le **délai qu'il fixe**, suivi au registre (en cours,
  dépassé, remis dans le délai ou en retard).
- Fin de contrat : **30 jours** suivant l'expiration (Contrat 10.06), échéance tenue par le code (§ 4).

### 5.8 Coûts

- Export par l'établissement, transmissions sur demande et paquet de fin de contrat prévus au Devis : **inclus**
  au montant de la soumission, sans contrepartie (Contrat 10.09, 10.05).
- Toute autre prestation — assistance humaine à l'extraction ou à la migration, format supplémentaire, remise
  sur support : **à préciser (Q-20.2c, Q-22.3a, Q-22.3b)**.

---

## 6. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-20.5 | Délai de préavis d'un changement de localisation ou de chaîne de service, et canal de l'avis | Organisme |
| Q-20.6 | Fréquence de l'évaluation des tiers et forme du compte rendu | Soumissionnaire (proposition), organisme |
| Q-22.3a | Nature et durée de l'assistance à la sortie incluse au Devis | Organisme, puis soumissionnaire |
| Q-22.3b | Ligne de prix de la sortie au bordereau | Soumissionnaire |
| Q-22.3c | Volumes prévisionnels de données par établissement | Organisme |
| Q-22.3d | Canal sécurisé de remise du fichier chiffré (téléversement chez l'organisme, support, autre) | Organisme |
| Q-20.2a | Refuser l'export lorsque aucune clé du destinataire n'est enregistrée (aujourd'hui : archive en clair) | Organisme |
| Q-20.2b | Signature de l'archive par le fournisseur (clé de signature de la plateforme, sa garde et sa publication) | Organisme, puis soumissionnaire |
| Q-20.2c | Coûts des prestations d'accès hors Devis (assistance à l'extraction, formats supplémentaires) | Soumissionnaire |
| — | Clé publique OpenPGP du destinataire désigné, et garde de sa clé privée | Organisme |
