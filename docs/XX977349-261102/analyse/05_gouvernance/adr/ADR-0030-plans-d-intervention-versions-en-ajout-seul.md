# ADR-0030 — Plans d'intervention SAD : agrégat typé par référentiel, versions complètes en ajout seul, comparaison calculée

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **4.2** et **4.11** (lot D1); voisins : 4.1, 4.8, 4.9, 2.1 (lien à la demande), 3.6
- **Questions liées** : point ambigu 4.2 de `10_exigences_du_devis.md` (formats normés attendus pour le PTI —
  OIIQ — et les PI/PII/PSI; le PSI implique-t-il les partenaires au portail?)

## Contexte et problème

Le critère 4.2 demande de « produire et de suivre les plans requis au SAD, notamment le PTI, les plans de
soins, PI, PII, PSI et autres plans propres aux professions », en suivant « les problématiques, moyens,
échéanciers, les résultats, les mises à jour tout en conservant l'historique ». Le critère 4.11 demande de
« consulter l'évolution des plans dans le temps, incluant les ajouts, modifications, cessations, dates
d'entrée en vigueur et auteurs ».

L'existant n'avait aucun plan. Il offrait des briques voisines : la liste des problèmes du dossier de santé
(`domain/sante/ProblemeDeSante`), un moteur de formulaires versionnés (ADR-0010), l'historique clinique en
ajout seul (ADR-0018, Liquibase 062), l'historique des tâches (067) et celui de la fiche usager (073), les
référentiels à attributs sémantiques (ADR-0004/0006), et la portée d'équipe sur le dossier (FONC-T01).

## Facteurs de décision

- Types de plan administrables par l'établissement, sans liste métier en dur
  (`ListesMetierArchitectureTest`, plafond inchangé); le code décide par attributs, jamais par le code de
  la valeur (ADR-0004).
- Historique complet et inaltérable : qui a arrêté quelle version, quand, à compter de quand elle
  s'applique, et pourquoi.
- Lecture directe de la version en vigueur à une date, et comparaison de deux versions **quelconques**.
- Un objectif ne disparaît pas : il est atteint ou il cesse, avec la raison.
- Ni signature, ni approbation (4.8), ni moteur de formulaires (4.3 à 4.5), ni addenda (4.6) dans ce lot :
  aucun faux « signé ».
- Ne pas construire la demande de services (lot C, ADR-0029, en parallèle) ni le portail partenaire (lot I).
- Domaine sans dépendance, horloge et identifiants injectés, refus par défaut, journalisation des lectures.

## Options envisagées

### A. Support des plans

1. **Agrégat `PlanDIntervention` spécialisé, typé par le référentiel `type-de-plan`** (retenue).
2. Formulaires configurables du moteur existant (un formulaire « PTI », un formulaire « PII »…).
3. Une classe par sorte de plan (`PlanTherapeutiqueInfirmier`, `PlanDeServicesIndividualise`…).

### B. Historique

1. **Versions complètes en ajout seul** : chaque révision enregistre le plan entier (retenue).
2. Différentiels (ajout, modification, cessation d'un élément) rejoués pour reconstituer un état.
3. État courant mis à jour en place et journal des changements à côté.

### C. Ce que le type décide

1. **Trois attributs du référentiel** : `interdisciplinaire`, `intersectoriel`, `professionResponsable`
   (retenue).
2. Règles codées par sigle (« si PSI alors… »).

## Décision

**A1.** Un plan (`domain/plan/PlanDIntervention`) a un en-tête immuable — identifiant, établissement,
usager, type (valeur du référentiel `type-de-plan`), titre, et l'identifiant **opaque** de la demande de
services d'où il découle, facultatif et non vérifié (lot C) — et une suite de versions. Une version
(`VersionDuPlan`) porte son numéro, sa **date d'entrée en vigueur**, son **auteur** et l'**instant**
d'enregistrement (session et horloge, jamais saisis), le **motif** de la révision (exigé à partir de la
version 2) et ses **éléments**. Un élément (`ElementDuPlan`) porte une clé stable d'une version à l'autre,
une intention (problématique, lien facultatif à un problème de la liste des problèmes du dossier,
objectif, moyens), ses **responsables** et son suivi (échéance, résultat attendu, résultat atteint, état
`ACTIF`/`ATTEINT`/`CESSE`, motif de cessation).

Le lien à la liste des problèmes passe par un port propre aux plans, `ProblemesDuDossier` (un identifiant
et un libellé par problème), implanté dans le contexte « santé » (`ProblemesPourLesPlans`) : aucun agrégat
du dossier de santé ne sort de son contexte (AD-36, `ReglesArchitectureTest`).

Responsables : un **intervenant** (compte actif de l'établissement), une **équipe** (active, de
l'établissement) ou un **partenaire** nommé en texte libre (aucun compte, aucun portail). Le libellé est
conservé tel qu'on le lisait à la version; un responsable déjà nommé se reconduit même si son compte a été
désactivé depuis.

Règles du domaine : au moins un élément, au plus 50; un élément cessé exige son motif, et seul un élément
cessé en porte un; un élément atteint exige le résultat atteint; une révision part de la **version lue**,
qui doit être la plus récente (sinon refus : une autre version a été enregistrée); **aucun élément de la
version précédente ne peut manquer** à la suivante; la date d'entrée en vigueur ne recule pas; une version
identique à la précédente (contenu et date) n'est pas ajoutée.

**B1.** Persistance (Liquibase **077**, PostgreSQL et H2, `COMMENT ON` sur chaque table, colonne et
fonction) : `plan_intervention`, `plan_intervention_version` (numéro unique par plan : deux révisions
concurrentes ne passent pas toutes deux), `plan_intervention_element`, `plan_intervention_responsable`.
Chaque ligne porte l'établissement et l'usager; aucune clé vers `usager` ni vers `sante_probleme`, comme
073. Déclencheur PostgreSQL `plans_d_intervention_en_ajout_seul` sur les quatre tables : ni modification,
ni suppression, ni troncature, sauf la suppression par une destruction sur instruction en cours (fin de
contrat de l'établissement, ou usager visé), comme 062, 067, 073 et 075. Export complet et destructions
l'emportent sans classement particulier.

La **situation** d'une version se calcule au calendrier de l'établissement (DYN-05) : *en vigueur* (la plus
récente dont la date est arrivée), *à venir*, *remplacée*. « En vigueur » ne veut dire ni signée ni
approuvée.

La **comparaison** (`ComparaisonDeVersions`) se calcule entre deux versions quelconques, de la plus ancienne
à la plus récente : par élément, *ajouté*, *modifié*, *atteint* ou *cessé*, avec chaque champ avant et
après, en clair; la date d'entrée en vigueur changée est signalée. La chronologie dit, pour chaque version,
ce qu'elle a apporté par rapport à la précédente.

**C1.** Le référentiel `type-de-plan` (module `dossier-sante`) est semé à la première lecture de cinq
valeurs génériques : PTI (`professionResponsable = INFIRMIERE`), plan de soins, PI, PII
(`interdisciplinaire`) et PSI (`interdisciplinaire`, `intersectoriel`). Un plan **intersectoriel** seul
admet un partenaire; un plan **interdisciplinaire** nomme un responsable pour chaque élément actif. La
profession responsable se montre avec le plan, **sans effet sur les droits** : les champs d'exercice
relèvent du critère 4.1. Ces semences reprennent le sens courant des sigles au réseau; elles ne reproduisent
aucun gabarit officiel et l'établissement les ajuste.

### Adresses, écran, droits

| Adresse | Permission | Acte journalisé |
|---|---|---|
| `GET /api/plans-d-intervention/types` | `dossier-sante.plans.consulter` | — (liste de choix) |
| `GET /api/plans-d-intervention/responsables` | `dossier-sante.plans.rediger` | — (annuaire) |
| `GET /api/plans-d-intervention/usagers/{usager}` | `dossier-sante.plans.consulter` + portée | `CONSULTER_LES_PLANS_D_INTERVENTION` |
| `POST /api/plans-d-intervention/usagers/{usager}` | `dossier-sante.plans.rediger` + portée | `OUVRIR_UN_PLAN_D_INTERVENTION` |
| `GET …/usagers/{usager}/{plan}` | `dossier-sante.plans.consulter` + portée | `CONSULTER_LES_PLANS_D_INTERVENTION` |
| `POST …/usagers/{usager}/{plan}/versions` | `dossier-sante.plans.rediger` + portée | `REVISER_UN_PLAN_D_INTERVENTION` |
| `GET …/usagers/{usager}/{plan}/versions/{numero}` | `dossier-sante.plans.consulter` + portée | `CONSULTER_LES_PLANS_D_INTERVENTION` |
| `GET …/usagers/{usager}/{plan}/comparaison?de=&a=` | `dossier-sante.plans.consulter` + portée | `CONSULTER_LES_PLANS_D_INTERVENTION` |

Modèles de rôles : *consulter* pour l'intervenant et le pilotage clinique (ceux qui lisent le dossier de
santé), *rédiger* pour l'intervenant. La portée d'équipe (`PorteeDuDossier`) s'applique comme aux autres
lectures cliniques; le plan est cherché par l'établissement, puis revérifié (défense en profondeur). Écran
web `/plans-d-intervention` (module `dossier-sante`, navigation par `dossier-sante.plans.consulter`), aide
`aide/modules/dossier-sante.json`.

## Conséquences

- Positives : 4.2 et 4.11 démontrables (production, suivi, historique, chronologie, comparaison);
  historique opposable, imposé par la base; types administrables; lien au dossier de santé par la liste des
  problèmes; lien prêt pour la demande de services.
- Négatives : chaque version recopie tout le plan (volumétrie modeste — quelques dizaines d'éléments par
  plan, quelques versions par mois); une lecture charge toutes les versions d'un plan (quatre requêtes
  indexées). Aucune signature : un plan « en vigueur » n'est pas un plan signé (4.8 reste à réaliser).
- Le mobile ne lit pas encore les plans (lot F). Les règles d'applicabilité par profession, service,
  programme ou territoire (4.9) ne sont pas appliquées aux types de plan.
- Sous H2 (profil de développement), l'ajout seul n'est tenu que par le dépôt, qui n'offre ni modification
  ni suppression.

## Options écartées

- **A2** : un formulaire saisi ne connaît ni éléments stables d'une saisie à l'autre, ni états d'objectif,
  ni cessation motivée; la comparaison et la chronologie seraient à refaire au-dessus du moteur. Le moteur
  reste disponible pour les évaluations qui alimentent un plan.
- **A3** : une classe par sigle fige la liste que l'établissement doit pouvoir compléter (« autres plans
  propres aux professions ») et violerait ADR-0004.
- **B2** : rejouer des différentiels pour lire la version en vigueur à une date, et pour comparer deux
  versions éloignées, multiplie les chemins d'erreur pour un gain de place sans objet à cette volumétrie.
- **B3** : un état réécrit en place perd ce qui a été retiré, ou le déporte dans un journal qu'il faudrait
  réconcilier — l'opposé de 4.11.
- **C2** : lire le sigle viole ADR-0004 et empêche de renommer, dédoubler ou ajouter un type.
