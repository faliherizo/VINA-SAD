# Cas d'essai — US-439 : le dossier exporté en FHIR R4 (infrastructure)

- **Exigences** : Devis 3.8 — « La SOLUTION permet l'export complet du dossier selon les droits, les formats et
  les règles d'archivage de l'ÉTABLISSEMENT. » ; Devis 22.2 — données restituées « dans des formats documentés et
  exploitables et couramment utilisés dans l'industrie ».
- **Objets essayés** : `PaquetDuDossierFhir` et `DossierEnFhir` (paquet `infrastructure.chronologie`, ADR-0088),
  sur un `DossierExporte` construit en mémoire; structure vérifiée par `ReglesMinimalesFhirR4`.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/chronologie/dossier-exporte-en-fhir-r4.feature`.
- **Autres preuves** : `PaquetDuDossierFhirTest`, `ReglesMinimalesFhirR4Test`, `ProducteursDuDossierContratTest`,
  `ExporterLeDossierTest` › formatChoisi, `ExportDuDossierControllerTest` › fhir, `ExportDuDossierSurPostgresTest`
  › exempleFhirSurLaDemonstration (exemple d'export déposé dans
  `docs/XX977349-261102/analyse/05_gouvernance/16_exemple_export_dossier_fhir_r4.json`), e2e
  `export-du-dossier.spec.ts`.

| Cas | Dossier confié | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un problème de santé, une allergie, un médicament, une note incluses; les fiches de formulaire exclues faute de droit | Le dossier est produit en FHIR R4 | Un `Bundle` de type `document`, une `Composition` en première entrée, aucune violation des règles minimales de FHIR R4 (id, renvois résolus, cardinalités requises) | Format normalisé, structure valide |
| CE-02 | Le même | Le même | Le problème est une `Condition`, l'allergie une `AllergyIntolerance`, le médicament un `MedicationStatement` au statut `unknown`, chacun en texte libre, sans `coding` | Seulement ce que le dossier contient; aucun code ni statut inventé |
| CE-03 | Le même | Le même | La note est un `DocumentReference` dont le type est codé sous le système `urn:telesoin:etablissement:SQ-CN:rubrique-du-dossier` | Code local dans `coding`, système propre à l'établissement |
| CE-04 | Le même | Le même | La section « Fiche de formulaire » n'a aucune entrée et dit `DROIT_MANQUANT`; « Pièces jointes » dit `NON_TENUE` | Exclusions dites, non tues |
| CE-05 | Le même | Le même | Aucun codage ne se réclame de SNOMED CT ni de LOINC | Aucune conformité terminologique prétendue |
| CE-06 | Le même | Le même | Le fichier se nomme `dossier-<identifiant>-2026-11-20.fhir.json`, sans nom; son empreinte est celle de ses octets | Minimisation, intégrité vérifiable |
| CE-07 | Le même | Le dossier est produit deux fois | Les deux fichiers ont les mêmes octets | Identifiants stables d'un export à l'autre |
