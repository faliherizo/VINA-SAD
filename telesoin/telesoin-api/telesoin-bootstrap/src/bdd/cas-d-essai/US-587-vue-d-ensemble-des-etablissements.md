# Cas d'essai — US-587 : vue d'ensemble des établissements pour l'exploitation (points d'entrée)

- **Exigences** : Devis **13.8** (rapport opérationnel : capacité, incidents significatifs), **13.2** (exploitation
  et administration de la plateforme), DYN-SA-08 (licences au regard du plafond du contrat), DYN-SA-02 (cycle de vie
  d'un établissement), 13.9 (isolation entre locataires : seule l'exploitation passe d'un établissement à l'autre).
- **Décision** : ADR-0190. **Application démarrée, PostgreSQL réel**, sous la sécurité au niveau des lignes
  (ADR-0090). Aucune migration : la vue lit des ports de lecture, qui rendent des DTO.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/vue-d-ensemble-des-etablissements.feature`.
- **Autres preuves** : `FiltreDeLaVueDEnsembleTest`, `UsageDesLicencesTest`, `LigneDeLaVueDEnsembleTest` (domaine),
  `ConsulterLaVueDEnsembleDesEtablissementsTest` (application), `LecturesDeLaVueDEnsembleTest` (adaptateurs),
  `VueDEnsembleDesEtablissementsControllerTest` (web), `VueDEnsembleDesEtablissementsSurPostgresTest` (intégration,
  dont le refus d'un non-opérateur et l'étanchéité sous la portée d'un établissement), e2e
  `vue-d-ensemble-des-etablissements.spec.ts`.
- **Quotas** : aucun quota par établissement n'existe (envois, stockage). Les seuls quotas de la plateforme sont ceux
  du débit, par compte et par adresse (ADR-0049) : la vue ne montre donc pas de consommation de quota (ADR-0190).

| Cas | Point d'entrée | Situation | Résultat attendu |
|---|---|---|---|
| CE-01 | `GET /api/exploitation/vue-d-ensemble` | Un établissement inscrit, avec un contrat plafonné à 2 licences (seuil 50 %), un administrateur actif, et une demande de soutien « Incident de service » | 200; sa ligne montre l'état `ACTIF`, 1 licence utilisée sur 2, en alerte; 1 administrateur actif; le dernier incident porte son numéro, la catégorie `INCIDENT`, non résolu; la consultation est journalisée (`CONSULTER_LA_VUE_D_ENSEMBLE_DES_ETABLISSEMENTS`) |
| CE-02 | `GET /api/exploitation/vue-d-ensemble?etat=EN_PREPARATION&recherche={code}` | Un établissement inscrit en préparation, sans contrat ni administrateur | 200; une seule ligne retenue, la sienne : état `EN_PREPARATION`, licences sans plafond, aucun administrateur actif, aucun incident |
| CE-03 | `GET /api/exploitation/vue-d-ensemble/export?recherche={code}` | Le même établissement que CE-01 | 200, `text/csv`; en-tête de colonnes stable, puis une ligne par établissement retenu, celle-ci comprise |
| CE-04 | `GET /api/exploitation/vue-d-ensemble` | L'administration d'un établissement | 403, dès la chaîne de sécurité; rien n'est rendu |
| CE-05 | `GET /api/exploitation/vue-d-ensemble?etat=INCONNU` | État hors du cycle de vie | 400 |
| CE-06 | `GET /api/exploitation/vue-d-ensemble?recherche=` + 101 caractères | Recherche trop longue | 422, refus traduit |
