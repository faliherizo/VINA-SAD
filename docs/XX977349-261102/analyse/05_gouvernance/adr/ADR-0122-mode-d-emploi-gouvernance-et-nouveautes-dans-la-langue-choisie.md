# ADR-0122 — Mode d'emploi, dictionnaire, gouvernance de l'IA, messages des formulaires et nouveautés dans la langue choisie

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigence** : Devis **1.2** (interface servie en français et en anglais); WCAG 2.2 / SGQRI 008 3.0, critères 3.1.1 et 3.1.2
- **S'appuie sur** : ADR-0108 (interface servie en anglais), ADR-0120 (langue au profil), ADR-0121 (refus et formats)
- **Migration** : Liquibase **163** (`note_de_version.titre_en`, `note_de_version_element.texte_en`); 164, réservé, n'a pas servi
- **Stories** : US-487 (mode d'emploi), US-488 (dictionnaire de données, gouvernance de l'IA, messages du langage
  d'expressions et de la validation des fiches), US-489 (nouveautés)

## Contexte et problème

Après ADR-0121, cinq écrans restaient servis tout entiers en français (`traduit: false`) parce que leur contenu
venait d'un document français : le mode d'emploi (24 fichiers, environ 27 000 mots), le dictionnaire de données, la
gouvernance de l'IA et les nouveautés; et les messages du langage d'expressions et de la validation d'une fiche
étaient écrits dans le code.

## Décision

### 1. Mode d'emploi traduit, repli français par page (US-487)

- Traduction anglaise livrée dans `aide/en/modules/<module>.json`, **même structure** que le français : mêmes
  rubriques dans le même ordre, mêmes écrans (`chemin`, qui sert d'ancre à l'aide contextuelle et au lien de retour),
  mêmes rôles, autant d'étapes, mêmes adresses et codes cités. `ModeDEmploiTraduitTest` en fait une règle de
  construction; `ModeDEmploiCouvreLaNavigationTest` vérifie la couverture de la navigation **dans chaque langue**;
  l'e2e `documentation.spec.ts` rejoue l'aide contextuelle (bouton, titre, focus, retour) en anglais.
- Port `DepotAide.articles(LangueDeLibelle)`; chaque `ArticleDAide` porte la langue de son texte. Une page (un
  module) sans traduction est servie en français; une langue non livrée aussi. Les langues traduites sont celles des
  libellés de l'interface (`CatalogueDesLibelles.langues()`), sans liste de plus. Une traduction illisible empêche
  le démarrage, comme le français.
- `GET /api/aide` suit `Accept-Language` et rend `langue` par section; l'écran est passé aux écrans traduits, se
  relit au changement de langue et annonce `lang="fr"` sur une section en repli (y compris son titre cité dans une
  phrase traduite, par `scinder`).
- **Restent en français** : le guide qui répond aux questions (moteur local à mots-clés et consignes françaises) —
  sa réponse et les sections citées s'annoncent `lang="fr"`; le guide du formateur (Contrat 10.03).
- La traduction a été produite par un modèle de langue (Claude), en reprenant les libellés anglais de l'interface;
  elle **n'a pas été relue par une personne de langue anglaise**. Terminologie inchangée : « usager » → « patient ».
  Points relevés pendant la traduction, à faire trancher par une personne anglophone : « établissement »
  (« establishment ») et « pilotage clinique » (« clinical management » / « clinical manager »), « agent
  d'inscription » (« enrolment agent »), libellés de l'application mobile qui n'a pas d'anglais (traduits librement),
  et quelques libellés anglais de l'interface qui paraissent eux-mêmes douteux (`ecran.exploitation.nom` « Last
  name » pour le nom d'un établissement, `ecran.services-declares.reconnaitre` « Grant »).

### 2. Dictionnaire de données et gouvernance de l'IA (US-488)

- Les deux écrans passent aux écrans traduits (leurs libellés avaient déjà leurs clés anglaises).
- **Dictionnaire** : portées (`établissement`, `commune`…) et natures des colonnes analytiques traduites par clé
  dans l'écran; les **descriptions des tables et des colonnes** et les **motifs d'exclusion** sont les commentaires
  de la base (`COMMENT ON`) et des chaînes de `PerimetreDeLExport`, rédigés en français et remis tels quels avec
  l'export : ils s'annoncent `lang="fr"`, et l'écran le dit. Les traduire exigerait un second jeu de commentaires
  pour plus de 200 tables — non fait.
- **Gouvernance de l'IA** : nom, finalité, sources et les cinq rubriques de la fiche de chaque système se lisent
  dans `i18n/libelles_en.properties` (`TraductionDesLibelles.traduire(cle, langue)`, sans repli implicite); une
  fiche n'est servie en anglais que si **toutes** ses rubriques le sont, sinon elle reste entière en français et le
  dit (`langue`). `GET /api/gouvernance-ia` et le registre de l'exploitation suivent `Accept-Language`; l'inventaire
  exporté pour l'organisme reste en français. Restent en français, annoncés `lang="fr"` : ce que des personnes ont
  saisi (rubriques et décisions des autorisations, motifs des choix de moteur) et les empêchements rédigés par le
  domaine.
- **Messages du langage d'expressions** (`partage/expressions.ts`) et **des anomalies d'une saisie**
  (`partage/evaluation-formulaire.ts`) : par clé (`ecran.expressions.*`, `ecran.evaluation-formulaire.*`, fr/en);
  `ExpressionInvalide` porte sa clé et ses paramètres; le formulaire dynamique rend les anomalies dans la langue de
  l'écran. Restent tels qu'écrits : les libellés des questions et les messages des validations croisées, rédigés
  par l'établissement; et les refus de l'évaluateur **du serveur** (domaine, ADR-0121).

### 3. Nouveautés : version anglaise facultative (US-489)

- Liquibase 163 : `titre_en` et `texte_en`, nuls par défaut. L'exploitation les saisit dans « Notes de version »
  (section repliée « Version anglaise (facultative) », une ligne anglaise par ligne française, refus si l'anglais en
  compte plus). **Rien n'est traduit automatiquement.**
- Une note se lit en anglais si son titre **et** chacun de ses éléments ont leur version anglaise; sinon elle
  s'affiche en français, `lang="fr"`, avec la mention « This note has no English version ». Les notes de livraison
  (messages de l'historique git) restent en français et s'annoncent ainsi. L'écran se relit au changement de langue.

## Options écartées

- **Traduction automatique à la volée** (notes de version, commentaires de la base) : un texte réglementaire ou
  clinique non relu, présenté comme officiel.
- **Mélanger les langues dans une fiche ou une note** (rubrique par rubrique) : la page ne pourrait plus annoncer
  sa langue sans découper chaque phrase; on sert l'ensemble dans une seule langue.
- **Repli section par section dans le mode d'emploi** : le module est l'unité de rédaction et de livraison; le
  test de structure garantit qu'une page traduite l'est entière.
- **Traduire le guide du formateur** : livrable contractuel en français (Contrat 10.03).

## Conséquences

- Tous les écrans de la navigation sont désormais déclarés traduits; ce qui reste en français y est annoncé
  `lang="fr"` élément par élément.
- Toute modification d'une page d'aide française doit être reportée dans sa page anglaise (même structure, sinon la
  construction échoue); le texte anglais lui-même n'est pas vérifié par une personne de langue anglaise.
- `libelles_en.properties` peut accueillir d'autres libellés serveur (modules, référentiels) sans code nouveau.
