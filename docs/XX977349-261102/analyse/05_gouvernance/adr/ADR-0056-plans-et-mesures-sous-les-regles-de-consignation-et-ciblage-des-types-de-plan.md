# ADR-0056 — Plans et mesures sous les règles de consignation, références vérifiées contre leur catalogue, ciblage des types de plan

- **Statut** : Proposé
- **Date** : 2026-11-21
- **Exigences** : Devis, Conformité fonctionnelle **4.1** (chaque catégorie d'intervenants documente ce qui
  relève de son rôle et de son champ d'exercice — reste après le lot D2) et **4.9** (plans configurables selon
  la profession, le rôle, le service, le programme, le territoire et le contexte d'intervention — part
  « plans »)
- **Stories** : US-421 (consignation par champ d'exercice), US-404 (plans d'intervention) — lot D3
- **Prolonge** : ADR-0039 (règles de consignation), ADR-0030 (plans d'intervention), ADR-0032 (applicabilité
  des formulaires enrichis)
- **Migration** : Liquibase 099

## Contexte et problème

Après le lot D2 (ADR-0039), trois écarts restaient sur 4.1 et 4.9 :

- les **plans d'intervention** et les **mesures saisies par un intervenant** restaient sous leur seule
  permission (`dossier-sante.plans.rediger`, `telesurveillance.mesures.saisir-pour-autrui`) : aucune règle par
  type de plan ni par paramètre, alors que notes et formulaires en avaient une;
- le **code de formulaire** d'une règle n'était pas vérifié : ADR-0039 le notait comme conséquence négative
  (le module des comptes ne requiert pas celui des questionnaires); une faute de frappe faisait une règle qui
  ne visait rien;
- les **types de plan** étaient proposés à tous, alors que les formulaires se ciblent (ADR-0032).

## Facteurs de décision

- Réutiliser le mécanisme existant (règle, champs d'exercice, refus `ChampDExerciceNonAutorise`) sans en
  dupliquer la logique; étendre par ajout (OCP).
- Dépendances de modules (`ModulesDeclaresArchitectureTest`) : le contexte `exercice` (module `identite`) ne
  peut dépendre ni des questionnaires, ni des plans, ni des mesures.
- Ne rien semer : le partage des champs d'exercice et le ciblage sont des décisions de l'établissement; sans
  règle ni ciblage, le comportement est celui d'avant le lot.
- Refus en clair, dans le flux de l'écran.

## Options envisagées

**Catégories d'information nouvelles**

1. **Deux natures ajoutées à `NatureDeConsignation`** — `TYPE_DE_PLAN` (référence : valeur du référentiel
   `type-de-plan`) et `PARAMETRE_DE_MESURE` (référence : nom du paramètre) —, chaque nature portant le geste
   que son refus nomme (retenue).
2. Une table de règles propre aux plans et une autre aux mesures — écartée : dupliquerait la règle, le
   registre des champs, l'écran et les essais.

**Vérifier une référence contre son catalogue**

1. **Port `CatalogueDeConsignation` (contexte `exercice`), une implantation par nature apportée par le module
   qui la tient** (types d'un référentiel pour les notes et les plans, formulaires en vigueur destinés à
   l'intervenant, paramètres de la plateforme), reçus en liste par `AdministrerLaConsignation` (retenue) : une
   catégorie nouvelle s'ajoute par un catalogue de plus, sans modifier l'administration; aucune dépendance de
   module inversée.
2. Un `switch` sur la nature dans `AdministrerLaConsignation` — écartée : contraire à l'OCP, et impossible
   sans faire dépendre `identite` des questionnaires.
3. Faire requérir le module des questionnaires par celui des comptes — écartée : change le graphe des modules
   et l'activation par établissement.

**Ciblage des types de plan**

1. **Réutiliser `Applicabilite` et `SituationsDeSaisie` des formulaires enrichis** (même règle, même lecture
   de la situation, mêmes codes vérifiés par `DimensionsDeCiblage`, extrait de `CiblerUnFormulaire`), posée
   sur une valeur du référentiel `type-de-plan`, définitions en ajout seul (retenue). Le module
   `dossier-sante` requiert déjà, par `telesurveillance`, celui des questionnaires.
2. Des attributs du référentiel `type-de-plan` (texte « codes séparés par des virgules ») — écartée : ni
   auteur ni date, aucun registre, et une seconde syntaxe de ciblage.
3. Une règle d'applicabilité propre aux plans — écartée : duplication de la règle et de ses essais.

## Décision

- **Natures** : `TYPE_DE_PLAN`, `PARAMETRE_DE_MESURE` ajoutées en fin d'énumération; `NatureDeConsignation.geste()`
  dit ce que le refus réserve (« rédiger ce type de plan d'intervention », « saisir ce paramètre pour un
  usager »…). Contrainte `ck_regle_de_consignation_nature` élargie (Liquibase 099).
- **Catalogues** : `CatalogueDeConsignation` (`references`, `exigerConnue`), implanté par `TypesDUnReferentiel`
  (types de note, types de plan), `FormulairesConsignables` (formulaires **en vigueur** destinés à
  l'intervenant : un formulaire se publie avant de se réserver) et `ParametresConsignables`. Une référence
  inconnue, mal formée, ou d'une nature qu'aucun module n'offre est refusée en **422**, en clair. Un type de
  note inconnu, refusé jusqu'ici en 404, l'est désormais en 422 comme les autres. Une valeur de référentiel
  désactivée reste désignable. `GET /api/consignation/references` (permission `identite.exercice.administrer`)
  liste ce que chaque catégorie offre; l'écran ne fait plus saisir de code.
- **Plans (4.1)** : `RedigerLesPlansDIntervention` exige la règle du type à l'**ouverture** et à **chaque
  révision** (`TypesDePlanProposes`). Sans règle, la permission seule décide, comme avant.
- **Mesures (4.1)** : `SaisirMesureParUsager` exige la règle du paramètre quand la saisie est celle d'un
  **intervenant** (`ModeCollecte.SAISIE_INTERVENANT`); l'usager, ses proches et le milieu de vie, qui n'ont
  pas de champ d'exercice, n'y sont pas soumis; les appareils non plus.
- **Ciblage (4.9)** : `CiblageDuTypeDePlan` (domaine `plan`) porte une `Applicabilite`; vérifié à
  l'**ouverture** seulement — un plan déjà ouvert se poursuit, la pertinence ne retire pas un plan à l'équipe
  qui le tient. Situation lue par `SituationDepuisLeDossier` (profession au profil — règle de pertinence, non
  d'accès —, rôles, services du port d'attache, programmes et territoire de l'usager, contexte déclaré à
  l'ouverture). `CiblerLesTypesDePlan` : permission nouvelle `dossier-sante.plans.configurer` (modèle
  « Pilotage clinique », comme `questionnaires.questionnaires.configurer`), acte journalisé
  `CIBLER_UN_TYPE_DE_PLAN`.
- **Types proposés** : `GET /api/plans-d-intervention/usagers/{usager}/types-proposes?contexte=` rend chaque
  type actif, proposé ou non, avec ses motifs en clair (champ d'exercice, dimension du ciblage); acte
  `CONSULTER_LES_TYPES_DE_PLAN_PROPOSES` (lecture nominative : la situation de l'usager est lue).
- **Adresses** : `GET /api/consignation/references`, `GET /api/plans-d-intervention/ciblages`,
  `PUT /api/plans-d-intervention/ciblages/{type}`, `GET …/usagers/{usager}/types-proposes`; l'ouverture d'un
  plan accepte `contexteDIntervention`.
- **Persistance** (Liquibase 099, PostgreSQL et H2, `COMMENT ON` partout, établissement sur chaque ligne) :
  `type_de_plan_ciblage`, `type_de_plan_ciblage_code` (une ligne par dimension et par code), en ajout seul
  (déclencheur `ciblages_des_types_de_plan_en_ajout_seul()`, fin de contrat seule).
- **Écrans** : `/regles-de-consignation` — quatre catégories, référence choisie au catalogue, refus du serveur
  affiché sous le formulaire; `/plans-d-intervention` — contexte d'intervention facultatif, seuls les types
  permis et ciblés proposés, les autres nommés avec leur raison, refus d'enregistrement sous le formulaire,
  section « Ciblage des types de plan » pour le pilotage. Tout dans le flux, cibles de 44 px.

## Conséquences

- **Positives** : 4.1 couvre chaque catégorie d'information clinique tenue (notes, fiches, plans, mesures);
  plus aucune règle ne vise une référence inexistante; 4.9 couvre les plans; aucune règle ni aucun ciblage
  semé, comportement inchangé pour qui ne définit rien.
- **Négatives** : un formulaire non publié ne se réserve pas (le publier d'abord); une règle sur un formulaire
  retiré depuis se relit par son code. Le ciblage se fonde sur la profession **déclarée** au profil, comme
  les formulaires (ADR-0032) — règle de pertinence, à valider; l'autorisation, elle, repose sur les champs
  d'exercice reconnus par l'administration. Le mobile ne saisit pas de plan (lot F).
- **Hors portée** : gabarits de notes (lot de l'autre agent, ADR-0057); règle par élément d'un plan.

## Conformité

- Domaine : `ConsignationDesPlansEtDesMesuresTest`, `CiblageDuTypeDePlanTest`; BDD
  `consignation-des-plans-et-des-mesures.feature` (CP-01 à CP-07).
- Application : `ConsignationDesPlansEtDesMesuresApplicationTest`; BDD CP-01 à CP-08.
- PostgreSQL : `ConsignationDesPlansSurPostgresTest`, `DestructionSurPostgresTest`,
  `DonneesDeLEtablissementSurPostgresTest`; points d'entrée BDD CE-35 à CE-44.
- Interface : Karma (`regles-de-consignation`, `plans-d-intervention`, `ciblage-des-types-de-plan`,
  `refus-en-clair`); Playwright `consignation-par-champ-d-exercice.spec.ts`, `plans-d-intervention.spec.ts`
  (axe-core par état, quatre largeurs).

## Liens

ADR-0030 · ADR-0032 · ADR-0039 · Liquibase 099 · Devis 4.1, 4.9.
