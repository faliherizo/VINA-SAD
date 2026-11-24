# ADR-0088 — L'export du dossier d'un usager en FHIR R4

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **3.8** (export complet du dossier selon les droits, les formats et les règles d'archivage de
  l'établissement) et **22.2** (formats documentés, exploitables et couramment utilisés dans l'industrie; exemple
  d'export)
- **S'appuie sur** : ADR-0054 (export complet du dossier d'un usager), ADR-0042 (chronologie et historique du
  dossier), ADR-0083 (précision de l'entrée au journal)
- **Migration** : aucune (la précision au journal existe depuis la Liquibase 124)
- **Story** : US-439

## Contexte et problème

L'export du dossier (ADR-0054) produit une archive ZIP : un PDF lisible, non validé PDF/A, et un JSON propre à
Télésoin par rubrique. Le format clinique attendu par l'organisme n'est pas confirmé (question 3.8 : PDF/A, FHIR ou
CDA; Q-22.2). FHIR R4 est le format d'échange clinique le plus couramment utilisé et le seul des trois que l'on peut
produire sans hypothèse sur un gabarit d'établissement : il fournit une base toujours valable, sans préjuger de la
réponse. Trois contraintes : rester **derrière le même port** que l'archive, n'**inventer** aucun champ ni code, et
construire **hors ligne** — HAPI FHIR n'est pas dans le dépôt Maven local.

## Décision

1. **Même port, un producteur par format.** `ProducteurDuPaquetDuDossier` déclare son format
   (`FormatDuDossierExporte` : `ARCHIVE`, `FHIR_R4`). `ExporterLeDossier` reçoit toutes les réalisations, exige
   un producteur et un seul par format au démarrage, et choisit celui du format demandé — sans connaître aucune
   réalisation. Droits, portée, rubriques incluses et exclues ne dépendent pas du format.
2. **Adresse et écran.** `GET /api/registre-usagers/{id}/dossier/export?format=FHIR_R4` rend
   `application/fhir+json`, `dossier-<identifiant>-<jour>.fhir.json`, empreinte SHA-256 en en-tête; sans
   `format`, l'archive (l'adresse garde son sens); un format inconnu, 400. La fiche de l'usager propose la liste
   « Format de l'export » à côté du bouton.
3. **Journal.** L'entrée `EXPORTER_LE_DOSSIER_D_UN_USAGER` d'un export réussi est précisée du format
   (« Format d'export : FHIR R4 : Bundle de type document, en JSON »), par `PrecisionAuJournal` (ADR-0083).
4. **Bundle de type `document`**, non `collection` : l'export est un instantané attribué — un auteur, une date, un
   établissement gardien — qui doit dire ce qu'il **ne** contient **pas**. Seule la `Composition` d'un document le
   permet en FHIR standard : une section par rubrique, une `emptyReason` pour chaque rubrique exclue,
   l'historique des modifications en narratif, une section « Limites de l'export ». Un `collection` n'aurait ni
   en-tête, ni lieu pour les exclusions, sauf à inventer une ressource ou une extension. Le document exige en
   retour un `identifier` et un `timestamp` au Bundle, une `Composition` en tête, et des renvois tous résolus
   dans le Bundle : c'est ce que l'essai vérifie.
5. **Correspondance — seulement ce que le dossier contient.** L'export lit la vue de la chronologie (ADR-0042) :
   titre, détail, auteur, date d'effet, date de consignation, compléments, signalements, lien.
   | Rubrique | Ressource | Champs remplis |
   |---|---|---|
   | (usager) | `Patient` | identifiant au registre, nom, prénom, date de naissance — jamais le NAM |
   | (établissement) | `Organization` | code au registre des établissements |
   | Problème de santé | `Condition` | `code.text`, `subject`, `onsetDateTime` (effet), `recordedDate`, `recorder.display`, `note` |
   | Allergie | `AllergyIntolerance` | `code.text`, `patient`, `recordedDate`, `recorder.display`, `note` (la date d'effet de cette source est celle de la consignation : pas d'`onset`) |
   | Médication | `MedicationStatement` | `status` = `unknown`, `medicationCodeableConcept.text`, `subject`, `effectiveDateTime`, `dateAsserted`, `informationSource.display`, `note` |
   | Toute autre | `DocumentReference` | `status` = `current`, `type` (rubrique, code local), `subject`, `date`, `author.display`, `description`, pièce `text/plain` (titre, détail, signalements, compléments, lien), `context.period.start` |

   Aucun statut clinique, aucune criticité, aucun code SNOMED CT, CIM-10, DIN ni LOINC : la vue ne les porte pas.
   Le seul code imposé sans donnée source est `MedicationStatement.status` (1..1, jeu `required`) : `unknown`,
   valeur prévue par FHIR R4 pour ce cas. `Encounter` n'est pas employé : sa `class` (1..1) exigerait un code
   d'acte que la vue ne porte pas — les consultations sont des `DocumentReference`.
6. **Codes locaux, système propre à l'établissement.** Rubriques, raisons d'exclusion, type de document et
   identifiants d'éléments sont des codes de Télésoin, placés dans `coding` sous :
   | Système | Contenu |
   |---|---|
   | `urn:telesoin:etablissement:<code>:usager` | identifiant de l'usager au registre (`Patient.identifier`) |
   | `urn:telesoin:etablissement:<code>:rubrique-du-dossier` | codes de `RubriqueDuDossier` et `PIECES_JOINTES` (type des `DocumentReference`, code des sections) |
   | `urn:telesoin:etablissement:<code>:raison-d-exclusion` | `MODULE_INACTIF`, `DROIT_MANQUANT`, `NON_TENUE` (`emptyReason`) |
   | `urn:telesoin:etablissement:<code>:type-de-document` | `EXPORT_DU_DOSSIER` (`Composition.type`) |
   | `urn:telesoin:etablissement:<code>:element:<rubrique>` | identifiant de l'élément dans sa source (`identifier` de chaque ressource) |
   | `urn:telesoin:registre-des-etablissements` | code de l'établissement (`Organization.identifier`) |
   | `urn:ietf:rfc:3986` | identifiant `urn:uuid:` du Bundle et de la `Composition` (norme FHIR) |

   Ces URN ne sont pas enregistrées : elles seront remplacées par l'OID ou l'URL que l'organisme attribuera, si le
   format est retenu.
7. **Identifiants stables.** Chaque `id` est un UUID dérivé du contenu (usager, rubrique, identifiant source;
   `UUID.nameUUIDFromBytes`) : le même dossier donne les mêmes octets, un élément garde son identifiant d'un export à
   l'autre. Les renvois sont des `urn:uuid:` résolus par le `fullUrl` d'une entrée.
8. **Sans HAPI FHIR.** Le Bundle est produit par Jackson, déjà présent, sur des enregistrements typés
   (`DossierEnFhir`), en JSON FHIR (aucune valeur nulle ni vide). Sa structure est vérifiée par
   `ReglesMinimalesFhirR4` (essais) : `resourceType` et `id` conformes, `fullUrl` uniques, Composition en tête
   (bdl-11), `identifier` et `timestamp` (bdl-9, bdl-10), renvois résolus, cardinalités requises de chaque type,
   jeux de valeurs `required` des statuts et du narratif, cmp-1 et cmp-2, formats de date, aucun système SNOMED CT
   ni LOINC — chaque règle éprouvée par une altération qui doit la faire échouer.
9. **Exemple d'export (22.2).** `ExportDuDossierSurPostgresTest` › exempleFhirSurLaDemonstration exporte en FHIR le
   dossier de démonstration de Louise Tremblay (SQ-CN) sur PostgreSQL réel; avec `-Dexemple-fhir.consigner=true`, il
   dépose le Bundle dans `05_gouvernance/16_exemple_export_dossier_fhir_r4.json`, à côté de la description de 20.2.

## Options écartées

- **Bundle `collection`** : plus simple, mais sans en-tête ni moyen standard de dire les rubriques exclues; l'export
  se lirait comme complet là où il ne l'est pas.
- **HAPI FHIR** (modèle et validateur) : absent du dépôt local, la construction est hors ligne; il serait la voie
  d'une validation complète (profils, terminologies, FHIRPath) si le format est retenu.
- **Coder les libellés** (SNOMED CT, CIM-10, DIN, LOINC) : la vue exportée ne porte pas ces codes; les déduire d'un
  libellé serait inventer. Les codes CIM-10 des problèmes existent dans le volet de santé : les porter suppose
  d'élargir la vue de la chronologie, une fois le format confirmé.
- **Déduire un statut clinique** (actif, résolu, arrêté) du texte du détail : même raison.
- **Encounter pour les consultations** : `class` est obligatoire et la vue n'a pas de code d'acte.
- **Un JSON FHIR dans l'archive ZIP** : mêlerait deux formats sous un manifeste qui dit « ni FHIR ni CDA »; un
  fichier par format garde chaque promesse simple.
- **Un nouveau point d'entrée** : un paramètre `format` sur l'adresse existante garde un seul cas d'utilisation,
  une seule permission et une seule trace au journal.

## Conséquences

- Positives : un format clinique normalisé derrière le même port, sans dépendance nouvelle; chaque export dit son
  format au journal; exemple d'export reproductible sur la démonstration (`FormatDuDossierExporteTest`,
  `ExporterLeDossierTest`, `ExportDuDossierControllerTest`, `PaquetDuDossierFhirTest`, `ReglesMinimalesFhirR4Test`,
  `ProducteursDuDossierContratTest`, `ExportDuDossierSurPostgresTest`, BDD US-439, Karma `export-du-dossier.spec.ts`
  et `service-export-du-dossier.spec.ts`, e2e `export-du-dossier.spec.ts`).
- Négatives : le Bundle reflète la vue de la chronologie — une résolution de problème ou un arrêt de médicament y
  est une ressource distincte dont le texte le dit (« Résolution — … », « Arrêt — … »), non un statut; les plafonds
  de lecture d'ADR-0042 s'appliquent; la validation est minimale, non celle d'un validateur FHIR complet.
- Reste : confirmation du format par l'organisme (questions 3.8 et Q-22.2) — profil (canadien, québécois),
  terminologies, système de codes attribué; PDF/A non validé; règles d'archivage de l'établissement. Les critères
  3.8 et 22.2 restent 🟡.
