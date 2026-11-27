# ADR-0142 — Gabarits de plan administrables par type, importés et jamais semés

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigence** : Devis **4.2** (produire et suivre les plans requis au SAD : PTI, plans de soins, PI, PII, PSI et plans
  propres aux professions — problématiques, moyens, échéanciers, résultats, mises à jour, historique), **point ambigu
  4.2** de l'analyse (`01_analyse/10_exigences_du_devis.md`, section des points ambigus : formats normés du PTI de
  l'OIIQ et des PI/PII/PSI ministériels)
- **S'appuie sur** : ADR-0004 (le code ne lit pas le code d'une valeur), ADR-0009 (modèles de paramétrage), ADR-0018 et
  ADR-0030 (plans en versions complètes en ajout seul), ADR-0041 et ADR-0093 (signature et sceau des versions),
  ADR-0056 (ciblage des types de plan), ADR-0057 (gabarits de notes), ADR-0090 (cloisonnement), ADR-0123 (refus
  traduisibles), ADR-0124 (plan lié à sa demande)
- **Migrations** : Liquibase **193** (`gabarit_de_plan`, `gabarit_de_plan_activation`) et **194** (gabarit cité par la
  version de plan, `plan_intervention_inscription`), puis **197** (référence de gabarit entière ou absente : la
  contrainte « code et version ≥ 1 » de 193 et 194 laissait passer un code sans version, une contrainte CHECK
  évaluée à NULL étant satisfaite; relevé par `GabaritsDePlanSurPostgresTest.ajoutSeul`)
- **Stories** : US-536 (domaine, application, persistance, écrans), US-537 (points d'entrée de bout en bout)

## Contexte et problème

Depuis le lot D1, un plan d'intervention est fait d'**éléments** de forme fixe — problématique, objectif, moyens,
responsables, échéance, résultats attendu et atteint, état — et le type de plan (référentiel `type-de-plan`) n'en
décide que deux règles (interdisciplinaire, intersectoriel). La matrice laissait 4.2 en 🟡 : « gabarits normés non
confirmés (point ambigu 4.2 : constats et directives infirmières du PTI, PII/PSI ministériels) ».

Deux écarts :

1. **Le PTI ne se laisse pas écrire en éléments.** Sa norme de documentation tient deux registres distincts — les
   constats de l'évaluation et les directives infirmières du suivi clinique —, chaque inscription numérotée, datée,
   paraphée, puis close (résolu / satisfait, cessée / réalisée) sans s'effacer. Aucun champ d'élément n'y correspond.
2. **Les PII et PSI ministériels nomment autrement les mêmes champs** (besoin plutôt que problématique), en rendent
   d'autres obligatoires (responsables, échéances) et ajoutent des rubriques (révision prévue, coordination,
   participation de l'usager et de ses proches).

Le format exact que l'organisme retiendra n'est pas connu (point ambigu 4.2, question au client) : il ne doit pas être
codé, ni imposé, ni semé. L'organisme doit pouvoir l'adopter — ou le corriger — **sans développement**.

## Facteurs de décision

- Adoption sans développement; rien d'imposé, rien de semé en production (ADR-0009).
- Fidélité au versionnage du plan : chaque version se relit telle qu'elle a été arrêtée, et un changement de gabarit ne
  réécrit aucun plan (ADR-0030, comme les gabarits de notes, ADR-0057).
- Le domaine vérifie ce que le gabarit exige, à l'ouverture et à chaque révision — la validation n'est pas laissée à
  l'écran.
- Aucun texte protégé reproduit : seulement la structure publique (noms de rubriques et règles).
- Les plans existants ne changent pas.

## Options envisagées

1. **Gabarit de plan administrable par type** — sections typées (éléments ou registre), champs (texte, date, heure),
   obligations, ordre, libellés fr/en —, versionné en ajout seul, importé par l'écran d'administration depuis un
   fichier, activé par type; la version du plan cite la version du gabarit qui l'a structurée (**retenue**).
2. Des objets spécialisés codés (`PlanTherapeutiqueInfirmier`, `PlanDeServicesIndividualise`) : fige un format non
   confirmé dans le code; toute correction de l'organisme devient un développement.
3. Les plans comme formulaires enrichis (questionnaires, ADR-0032) : perd ce que le plan sait faire — versions
   complètes comparables, éléments atteints ou cessés, responsables vérifiés, transfert de charge (ADR-0058),
   signature par version (ADR-0041).
4. Semer les gabarits du PTI, du PII et du PSI à la création de l'établissement (Liquibase ou amorçage) : imposerait
   un format que l'organisme n'a pas confirmé, contraire au mandat « rien de semé » et à ADR-0009.
5. Livrer les gabarits de départ comme modèles de paramétrage (ADR-0009, volet de modèle) : le modèle s'applique par le
   super-administrateur à l'ouverture d'un tenant, sans aperçu ni relecture par le pilotage clinique de l'établissement;
   écartée pour ce lot — un volet « gabarits de plan » reste possible sans changer le modèle de données.

## Décision

1. **Modèle (domaine `plan`)** :
   - `GabaritDePlan` (code, version, `Presentation` : libellés fr/en, source publique, « à confirmer »), `sections`
     dans l'ordre, signature de l'import. Chaque import sous un même code ajoute une version (`definir`); la
     précédente reste.
   - `SectionDuGabarit` : code, libellés fr/en, nature, obligatoire, champs dans l'ordre, libellés de la clôture.
     - `ELEMENTS` (au plus une) **renomme** les champs que le modèle des éléments connaît (`problematique`,
       `objectif`, `moyens`, `responsables`, `echeance` en date, `resultat-attendu`, `resultat-atteint`) et peut rendre
       obligatoires les responsables, l'échéance et le résultat attendu; problématique, objectif et moyens restent
       toujours exigés. Elle n'invente pas de champ.
     - `REGISTRE` définit librement 1 à 20 champs (`TEXTE`, `DATE`, `HEURE`) et, s'il se clôt, le libellé de la
       clôture.
   - `EntreeDeRegistre` (inscription) : clé stable d'une version à l'autre, rubrique, **numéro** dans la rubrique,
     `Visa` d'inscription (date, initiales), valeurs par champ, `Visa` de clôture facultatif.
   - `RegistresDeLaVersion` : la référence du gabarit (`ReferenceDeGabarit`) et les inscriptions, portées par
     `VersionDuPlan`. Une version sans gabarit n'a aucune inscription — les plans existants sont inchangés.
   - `ActivationDeGabarit` : le gabarit (version précise) qu'un type suit, ou aucun; en ajout seul, la plus récente
     fait foi. Le type de plan reste une valeur de référentiel : l'activation se fait par son identifiant, jamais par
     son code (ADR-0004).
2. **Application du gabarit à la création et à la validation** (`PlanDIntervention.Cadre`) : à l'ouverture, le plan
   suit le gabarit que son type suit alors; à chaque révision et à chaque transfert de charge, celui que le plan cite
   déjà (un gabarit différent est refusé). `GabaritDePlan.exigerConforme` refuse, avec la rubrique ou le champ en
   clair (refus traduisibles, ADR-0123) : section obligatoire vide, rubrique ou champ inconnus, champ obligatoire
   absent ou mal formé, éléments dans un gabarit qui n'en prévoit pas, clôture dans un registre qui ne se clôt pas.
   La continuité du plan s'étend aux registres : **une inscription ne se retire ni ne se réécrit, et une clôture est
   définitive** — la modifier, c'est la clore et en inscrire une autre. Le numéro est donné par le serveur
   (`SaisieDesPlans`), jamais saisi.
3. **Historique** : chaque version recopie toutes ses inscriptions (comme les éléments); la comparaison de deux
   versions nomme en mots les inscriptions « Inscrite » et « Close » (`ComparaisonDeVersions.ChangementDInscription`),
   et une révision qui ne fait que clore une inscription n'est plus « sans changement ».
4. **Points d'entrée** (`GabaritsDePlanController`, permission `dossier-sante.plans.configurer`, comme le ciblage) :
   `GET /api/plans-d-intervention/gabarits`, `POST …/gabarits/apercu` (vérifie, n'écrit rien),
   `POST …/gabarits` (import, journalisé `IMPORTER_UN_GABARIT_DE_PLAN`), `PUT …/gabarits/activations/{type}`
   (journalisé `ACTIVER_UN_GABARIT_DE_PLAN`; sans code, le type revient à sa forme libre), et pour la rédaction
   `GET …/types/{type}/gabarit`. Le corps d'un import est le **fichier lui-même**, format
   `telesoin.gabarit-de-plan/1`, borné à la frontière. Les contenus de version acceptent des `inscriptions`; un
   contenu sans élément ni inscription reste refusé (400).
5. **Gabarits de départ importables** (`telesoin/gabarits-de-plan/`), versionnés dans le dépôt, **jamais semés** — aucune
   ligne insérée par Liquibase ni par l'amorçage —, chacun marqué `aConfirmer` et sa source finissant par « à
   confirmer par l'organisme » :
   - `pti-oiiq.json` — rubriques « Constats de l'évaluation » (heure, problème ou besoin prioritaire, professionnels
     ou services concernés; clôture « Résolu / satisfait ») et « Suivi clinique — directives infirmières » (heure, n°
     du constat visé, directive; clôture « Cessée / réalisée »), numérotées, datées, paraphées. Structure publique de
     la norme de documentation du PTI de l'Ordre des infirmières et infirmiers du Québec (OIIQ, *Le plan
     thérapeutique infirmier*, document d'encadrement publié sur oiiq.org).
   - `pii-msss.json` et `psi-msss.json` — besoins, objectifs, moyens, responsables et échéances obligatoires (section
     d'éléments renommée), participation de l'usager et de ses proches, révision prévue (obligatoire, close « Révision
     faite »); le PSI y ajoute la coordination des services. Structure publique : *Loi sur les services de santé et
     les services sociaux* (RLRQ, c. S-4.2), art. 102 (plan d'intervention : besoins, objectifs, moyens, échéancier de
     révision), 103 (plan de services individualisé, intervenant qui coordonne) et 104 (participation de l'usager), et
     les cadres de référence du ministère de la Santé et des Services sociaux sur les PI et les PSI.
   Aucun texte de ces sources n'est recopié : les fichiers ne nomment que des rubriques et des règles.
6. **Écrans** : sous le ciblage, la section « Gabarits de plan » (pilotage) liste les versions — à confirmer, source,
   auteur —, lit un fichier, en montre l'aperçu (rubriques, champs, obligations, clôtures; version remplacée), l'importe
   et l'active par type. L'écran du plan lit le gabarit du type choisi, en rend les rubriques en registre
   (`ts-registres-du-plan` : inscriptions reprises en lecture, clôture datée et paraphée, inscriptions nouvelles selon
   la nature et l'obligation de chaque champ), renomme les champs des éléments, retire les éléments d'un gabarit qui
   n'en prévoit pas, et lit les inscriptions d'une version (`ts-lecture-des-registres`) et leurs changements à la
   comparaison. Libellés fr/en aux fichiers `interface_*.properties`.
7. **Persistance** : `gabarit_de_plan` (structure en JSON écrit par le code, revérifiée par le domaine à la lecture),
   `gabarit_de_plan_activation` (rang croissant), colonnes `gabarit_code`/`gabarit_version` de
   `plan_intervention_version`, `plan_intervention_inscription`; toutes en ajout seul par déclencheur, cloisonnées
   (ADR-0090), classées à la destruction (configuration : avec l'établissement; inscriptions : avec l'usager ou
   l'établissement).

## Conséquences

**Positives**

- L'organisme adopte le PTI de l'OIIQ, le PII et le PSI ministériels — ou ses propres variantes, d'autres plans propres
  aux professions — par un import et une activation, sans développement; il corrige un gabarit par un nouvel import.
- Les règles du gabarit sont tenues par le domaine à chaque version, et l'historique des registres est garanti par le
  domaine et par la base.
- Les plans existants, la signature par version (ADR-0041, ADR-0093), le lien à la demande (ADR-0124) et le transfert
  de charge (ADR-0058) sont inchangés; un plan normé se signe et se confie comme les autres.

**Négatives / limites**

- Un plan garde la version du gabarit qui l'a ouvert : adopter une nouvelle version pour un plan en cours demande d'en
  ouvrir un autre (aucune migration de plan n'est offerte).
- La section des éléments ne fait que renommer des champs connus; un champ d'élément nouveau demanderait un
  développement (il peut vivre, à la place, dans un registre).
- La lecture mobile hors ligne des plans en vigueur (ADR-0118) ne montre que les éléments, pas encore les inscriptions
  en registre.
- **⛔ Externe** : la conformité des gabarits de départ au format que l'organisme exige n'est pas confirmée (point
  ambigu 4.2). Elle relève de l'organisme; les gabarits restent marqués « à confirmer » jusqu'à ce qu'il importe sa
  version confirmée.

## Conformité

- Domaine : `GabaritDePlanTest` (100 % lignes et branches des classes nouvelles), BDD `gabarits-de-plan.feature`
  (US-536, CE-01 à CE-13).
- Application : `GabaritsDePlanApplicationTest`, contrat `ContratDuDepotDesGabaritsDePlan` exécuté contre le double en
  mémoire (`GabaritsDePlanEnMemoireTest`) et contre PostgreSQL (`GabaritsDePlanSurPostgresTest` › Contrat).
- Frontière : `GabaritsDePlanControllerTest` (chaque gabarit de départ du dépôt passe la validation de la frontière et
  du domaine, marqué à confirmer), `PlansDInterventionControllerTest`.
- Bout en bout sur PostgreSQL : `GabaritsDePlanSurPostgresTest` (ajout seul, RLS, 400/403/404/422), BDD US-537
  (CE-01 à CE-07); `DestructionSurPostgresTest` (tables protégées classées).
- Architecture : `RefusDuDomaineArchitectureTest`, `LecturesJournaliseesArchitectureTest`,
  `ListesMetierArchitectureTest`; `LibellesDesEcransTest`.
- Écrans : Karma (`gabarits-de-plan.spec.ts`, `registres-du-plan.spec.ts`, `lecture-des-registres.spec.ts`,
  `service-gabarits-de-plan.spec.ts`, `plans-d-intervention.spec.ts`); e2e `scenarios/gabarits-de-plan.spec.ts`
  (axe-core à chaque état, quatre largeurs, aucun débordement ni recouvrement, cibles).
