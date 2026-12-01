# ADR-0178 — PSI : partenaires externes nommés au plan et accès en lecture seule au portail partenaire

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 4.2 et 8.2, précisés par l'addenda 1 (Q18); story US-562
- **Migration** : Liquibase 222
- **S'appuie sur** : ADR-0004 (référentiels, attributs lus par le code), ADR-0028 (consentement au partage avec les
  partenaires), ADR-0030 (plans d'intervention, types, versions en ajout seul), ADR-0031 (lectures journalisées),
  ADR-0042 et ADR-0130 (chronologie, export complet du dossier), ADR-0047 (répertoire, comptes rattachés, portail),
  ADR-0080 (pièces partagées pièce par pièce : même forme), ADR-0090 (cloisonnement), ADR-0123 (refus à clés), ADR-0124
  (ports de lecture entre modules), ADR-0141 (règles par type de prestataire), ADR-0173 (approbation par type de plan)

## Contexte et problème

L'addenda 1 répond (Q18) : « Le Devis distingue notamment PI, PSI et PTI. […] Le **PSI peut inclure des partenaires
externes**, documentés au plan et, au besoin, dotés d'un **accès sécurisé en lecture seule**, limité selon leur rôle
et les règles de l'établissement. » L'approbation par type de plan est faite (ADR-0173).

L'existant : un plan (ADR-0030) est typé par le référentiel `type-de-plan`, dont l'attribut `intersectoriel` dit s'il
engage des partenaires hors de l'établissement (le PSI semé l'est). Un élément peut nommer un responsable de nature
`PARTENAIRE` — un **nom en texte libre**, sans lien au répertoire ni accès. Le portail partenaire (ADR-0047) ouvre au
compte rattaché à un partenaire actif les fonctions que les **règles de son type** ouvrent (ADR-0141), sous le
consentement de l'usager (ADR-0028); les pièces jointes s'y ouvrent pièce par pièce (ADR-0080). Il manquait : nommer au
plan un partenaire **du répertoire** avec son rôle, lui **ouvrir le plan en lecture seule** — borné dans le temps,
retirable, limité à ce qui le concerne —, le lui montrer **au portail sans aucune écriture possible**, et dire à
l'établissement qui l'a lu.

## Facteurs de décision

- **Aucun second portail, aucun second système de droits** : le portail, le rattachement des comptes, les règles par
  type et le consentement existants décident.
- Le choix des types de plan concernés est **paramétrable**, jamais un `switch` sur le code du type.
- **Refus par défaut** : sans partenaire nommé ni accès accordé, rien; l'existence d'un plan ne fuit pas (404).
- **Lecture seule vérifiée** : aucune adresse d'écriture au portail, et un essai d'architecture qui le maintient.
- Le module des partenaires et celui des plans s'activent séparément : aucun ne lit les tables de l'autre (ADR-0124).
- En ajout seul, journalisé, cloisonné; exporté avec le dossier.

## Options envisagées

### A. Où vivent la nomination et l'accès

1. **Au module des partenaires (`PartenaireAuPlan`, `AccesAuPlan`), qui lit les plans par un port
   (`PlansPourLesPartenaires`) implanté à la racine de composition sur une lecture offerte par le module des plans**
   (retenue).
2. Au module des plans, qui lirait le répertoire et les comptes par un port, et un second port pour le portail.
3. Lier le responsable `PARTENAIRE` d'un élément au répertoire (référence obligatoire) et dériver l'accès des éléments.

### B. Quels types de plan nomment des partenaires

1. **L'attribut `intersectoriel` du type de plan, déjà réglé par l'établissement (PSI semé à vrai)** (retenue).
2. Un nouvel attribut « ouvert aux partenaires ».
3. Le code « PSI ».

### C. Ce que le partenaire lit

1. **La version en vigueur seulement; portée choisie par l'équipe à l'accord — les éléments qui le concernent (défaut)
   ou le plan complet —, le plan complet n'étant permis que si les règles de son type montrent le renseignement
   `PLAN_COMPLET`; un élément le concerne quand il le nomme parmi ses responsables** (retenue).
2. Toujours le plan complet.
3. Un choix élément par élément à l'accord.

### D. L'ouverture au portail

1. **Une fonction du portail de plus, `PLANS_PARTAGES`, que les règles du type ouvrent ou non (ADR-0141); un accès
   borné par une date de fin (365 jours au plus), une personne-ressource facultative à qui seule il s'ouvre** (retenue).
2. Un accès sans fin, retiré à la main.
3. Un rôle « lecteur de plan » distinct du rôle Partenaire.

### E. Journal et visibilité pour l'établissement

1. **L'acte `CONSULTER_UN_PLAN_PARTAGE` au journal d'utilisation (auteur : le compte du partenaire), et une table de
   lectures (`consultation_plan_partenaire` : accès, plan, usager, compte, instant, version) que l'établissement lit avec
   le plan et que l'export du dossier emporte** (retenue).
2. Le seul journal d'utilisation.

## Décision

**A1.** Domaine `partenaire` : `PartenaireAuPlan` (plan visé, `Engagement` — partenaire, rôle au plan, personne-ressource
facultative —, inscription, retrait motivé une fois), `AccesAuPlan` (nomination, `Lecture` — portée et dernier jour —,
accord, retrait; `etatAu` : en vigueur, échu, retiré; `lisiblePar`; `elementsLisibles`), `ConsultationDuPlanPartage`,
ports `DepotPlansPartages` et `PlansPourLesPartenaires`. Application : `PartagerLesPlans` (équipe), `LireLesPlansPartages`
(portail), `PartenairesDesPlansAuDossier` (chronologie). Le port des plans a deux sortes de lectures : celles de
l'équipe passent par les droits des plans (rédiger pour nommer et ouvrir, consulter pour lire) dans le module des plans
(`PlansOuvertsAuxPartenaires`); celles du portail ne supposent aucun droit sur le dossier et ne s'appellent qu'après
l'accès vérifié — un essai d'architecture nomme leurs seuls appelants. L'adaptateur `PlansDuDossierPourLesPartenaires`
ne connaît aucun plan si le dossier de santé n'est pas actif. Option A2 écartée : deux ports au lieu d'un, et le
portail aurait dû lire le module des plans pour vérifier un accès qu'il ne tient pas. Option A3 écartée : elle réécrit
le format des versions (ADR-0030) et ne dit ni le rôle, ni la fin, ni la personne-ressource.

**B1.** Nommer et ouvrir exigent un plan dont le type est **intersectoriel** (`TypeDePlan.Caracteres
.estIntersectoriel`), attribut que l'établissement règle au référentiel : le PSI semé l'est; tout autre type le devient
sans livraison. Refus clair sinon (« seul un type de plan intersectoriel (le PSI, par exemple) en nomme »). Option B2
écartée : deux attributs diraient la même chose et pourraient se contredire (un partenaire responsable d'un élément
sans pouvoir être nommé). Option B3 écartée : un `switch` sur le code (ADR-0004).

**C1.** Seule la **version en vigueur** se lit; une version à venir n'est pas montrée, ni l'historique. La portée
effective est le plan complet si et seulement si l'accès le dit **et** que les règles du type montrent `PLAN_COMPLET`
(nouveau `RenseignementDuDossier`, fermé par défaut et absent des règles déjà publiées). Un élément concerne le
partenaire quand l'un de ses responsables de nature `PARTENAIRE` porte son nom au répertoire (sans égard à la casse ni
aux blancs) : un nom écrit autrement ne montre rien — refus par défaut, dit à l'aide. Le nom de l'usager suit la règle
`NOM_DE_L_USAGER` du type, comme le reste du portail. Option C2 écartée : le minimum nécessaire (8.3). Option C3 écartée :
un choix par élément à tenir à chaque révision.

**D1.** `FonctionDuPortail.PLANS_PARTAGES` : un type qui ne l'ouvre pas ne lit aucun plan (403) et l'équipe ne peut pas
lui accorder d'accès (refus qui renvoie aux règles par type). Les règles publiées avant ce lot ne l'ouvrent pas : rien
ne s'ouvre sans geste de l'administration. Un accès : dernier jour d'aujourd'hui à 365 jours (valeur de produit, à
valider par l'organisme), un seul en vigueur à la fois par nomination; retirer la nomination retire ses accès. Le
partenaire lit tant que l'accès est en vigueur, la nomination active et ouverte à son compte (personne-ressource), le
partenaire actif, les conditions de son type remplies (heures, second facteur) et l'usager consentant au partage
(ADR-0028, vérifié aussi à l'accord). Hors de là : « Plan partagé introuvable » (404), qu'il existe ou non. Le portail
n'a que deux adresses, en `GET`. Option D2 écartée : un accès oublié resterait ouvert. Option D3 écartée : un second
système de droits.

**E1.** Chaque lecture au portail consigne une `ConsultationDuPlanPartage` et l'acte `CONSULTER_UN_PLAN_PARTAGE`. Le
journal d'utilisation nomme l'auteur (le compte du partenaire) mais pas l'usager : l'aspect de journalisation lit
l'usager dans les arguments du cas d'utilisation, et le portail n'en passe aucun (il ne connaît que l'accès); la table
des lectures, elle, nomme l'usager, le plan, le compte et la version, et l'établissement la lit avec le plan (« Lectures
au portail ») et à la chronologie du dossier. Option E2 écartée : l'établissement ne lit pas le journal d'utilisation
d'un plan.

**Persistance.** Liquibase **222** : `partenaire_au_plan`, `retrait_partenaire_au_plan`, `acces_partenaire_au_plan`
(portée bornée par contrainte), `retrait_acces_partenaire_au_plan`, `consultation_plan_partenaire` (version > 0); en
ajout seul (`partenaires_en_ajout_seul()`), un retrait une fois (clé primaire), cloisonnées (`telesoin_cloisonner`),
commentées colonne par colonne; `plan_id` sans clé étrangère (modules séparés). Toutes portent l'établissement et
l'usager : destruction ciblée et de fin de contrat, export de l'établissement, sans classement particulier.

**Chronologie et export du dossier.** `PartenairesDesPlansAuDossier` (module des partenaires) verse nominations, accès,
retraits et lectures sous la rubrique des plans d'intervention, sous les droits de lecture des plans.

**Accès et journal.** Équipe : `GET|POST /api/partenaires-des-plans/usagers/{usager}/plans/{plan}`,
`POST …/nominations/{nomination}/retrait`, `POST …/nominations/{nomination}/acces`, `POST …/acces/{acces}/retrait` —
droits des plans (consulter; rédiger) et module des partenaires actif. Portail : `GET /api/portail-partenaire/plans`,
`GET /api/portail-partenaire/plans/{acces}`. Actes `CONSULTER_LES_PARTENAIRES_D_UN_PLAN`, `NOMMER_UN_PARTENAIRE_AU_PLAN`,
`RETIRER_UN_PARTENAIRE_DU_PLAN`, `OUVRIR_UN_PLAN_A_UN_PARTENAIRE`, `RETIRER_L_ACCES_D_UN_PARTENAIRE_AU_PLAN`,
`CONSULTER_UN_PLAN_PARTAGE`. Écrans : carte « Partenaires externes du plan » sous un plan intersectoriel
(`/plans-d-intervention`) et section « Plans partagés, en lecture seule » du portail (`/portail-partenaire`); les deux
nouvelles valeurs se règlent à l'écran des règles par type.

## Conséquences

- Positives : Q18 démontrable — le PSI nomme ses partenaires externes avec leur rôle, l'équipe leur ouvre la version en
  vigueur en lecture seule, jusqu'à une date, et voit chaque lecture; tout repose sur le portail, les comptes, les règles
  par type et le consentement existants.
- Négatives : le lien élément ↔ partenaire passe par le nom écrit au plan; un nom différent de celui du répertoire ne
  montre rien au partenaire tant qu'il n'est pas corrigé à la révision suivante (ou qu'on lui ouvre le plan complet si
  son type le permet). Le journal d'utilisation ne nomme pas l'usager pour cette lecture (la table des lectures le fait).
- À valider par l'organisme : quels types de prestataires lisent les plans et lesquels lisent le plan complet (règles
  par type, ADR-0141); la durée maximale d'un accès (365 jours); les types de plan intersectoriels au-delà du PSI.

## Preuves

- Domaine (100 % lignes et branches) : `PartenairesAuPlanTest`; BDD `partenaire/partenaires-au-plan.feature`
  (CE-01 à CE-10).
- Application (100 % des lignes des classes ajoutées) : `PlansPartagesApplicationTest`, `PlansDInterventionApplicationTest`
  › lecture offerte aux partenaires; contrat `ContratDuDepotDesPlansPartages` (mémoire et JDBC).
- PostgreSQL : `PlansPartagesSurPostgresTest` (contrat, ajout seul, retrait une fois, contraintes, RLS, commentaires);
  `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`, `ExportCompletDuDossierSurPostgresTest`.
  Points d'entrée : BDD `points-d-entree/partenaire/points-d-entree-des-plans-partages.feature` (CE-01 à CE-11 :
  écritures refusées au portail, rien d'autre du dossier, autre partenaire et autre établissement 404, lecture
  journalisée).
- Architecture : `IsolementDesPartenairesArchitectureTest` (lectures sans droit gardées, portail sans écriture),
  `ListesMetierArchitectureTest`, `RefusDuDomaineArchitectureTest`, `LecturesJournaliseesArchitectureTest`,
  `LectureSeuleDesArchivesArchitectureTest`; `PartenairesDesPlansControllerTest` (portail en `GET` seulement),
  `PlansDuDossierPourLesPartenairesTest`.
- Interface : Karma `partenaires-du-plan.spec.ts`, `plans-partages.spec.ts` (100 % des lignes); e2e EF-4.2-7 et
  EF-8.2-6 (cas .md, données JSON, axe-core et recouvrement dans chaque état) et `scenarios/plans-partages.spec.ts`
  (quatre largeurs, cibles de 24 px); doublure `plans-partages-simules.ts`.
