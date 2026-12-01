# ADR-0172 — Milieu de vie au dossier, historisé, et lieu d'intervention par défaut à la planification

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 3.2, 5.2 et 8.3, précisés par l'addenda 1 (Q15); story US-558
- **S'appuie sur** : ADR-0004 et ADR-0006 (référentiels déclarés par le code), ADR-0026 (fiche usager), ADR-0040
  (planification), ADR-0047 et ADR-0141 (partenaires et règles par type), ADR-0090 (cloisonnement), ADR-0169 (complément
  de la semence)

## Contexte et problème

L'addenda 1 (Q15) répond : « les usagers en RI-RTF ou en RPA sont suivis par la solution. Le **milieu de vie** est
idéalement indiqué au dossier et **considéré dans la planification, notamment comme lieu d'intervention**. »

L'existant : « milieu de vie » n'est qu'un titre de **consentement** (le correspondant « personnel d'un milieu de vie »,
ADR-0028). La fiche (ADR-0026) porte des adresses et une marque « lieu de prestation », mais ne dit pas **où vit**
l'usager — à domicile, en RPA, en RI, en RTF, en CHSLD —, ni depuis quand, ni chez quelle ressource. La planification
(ADR-0040) exige un lieu saisi à la main à chaque intervention.

## Facteurs de décision

- Tout dynamique : la liste des milieux est celle de l'établissement, avec des valeurs de départ, aucune inventée.
- Historisé : un déménagement ou une admission en ressource ne réécrit pas le passé; on doit pouvoir dire où vivait
  l'usager à une date (une visite passée, une occurrence future).
- Le module « usager » ne requiert pas celui des partenaires; la planification ne lit aucune table du module « usager ».
- Lectures du dossier journalisées; droits existants de la fiche; cloisonnement par établissement.

## Options envisagées

### A. Où porter le milieu de vie

1. **Objet propre `MilieuDeVie` au domaine `usager`, déclaré depuis un jour, en ajout seul (table `milieu_de_vie`)**
   (retenue).
2. Un type d'adresse « milieu de vie » de plus dans la fiche (ADR-0026).
3. Un formulaire dynamique (ADR-0010) rempli au dossier.

### B. Historisation

1. **Une déclaration par changement, valable depuis son jour jusqu'à la veille de la suivante; une déclaration du
   même jour corrige la précédente, qui reste à l'historique, remplacée** (retenue).
2. Une période explicite (début et fin saisis), modifiable.
3. L'historique de la fiche (ADR-0026, champ par champ).

### C. Lien avec la ressource

1. **Identifiant facultatif d'un partenaire du répertoire, lu par un port (`RessourcesDesMilieuxDeVie`) que la racine
   de composition sert depuis le module des partenaires s'il est actif; l'adresse est figée dans la déclaration**
   (retenue).
2. Clé étrangère vers `partenaire` et adresse lue au répertoire à chaque lecture.
3. Nom de la ressource en texte libre seulement.

### D. Lieu par défaut à la planification

1. **Sans lieu saisi, une intervention auprès d'un usager se fait à l'adresse de son milieu de vie au premier jour;
   l'écran propose ce lieu dès qu'on choisit l'usager, et le lieu saisi l'emporte** (retenue).
2. Lieu recalculé à chaque occurrence, au jour de l'occurrence.
3. Lieu toujours saisi, le milieu seulement affiché à côté.

## Décision

**A1.** `MilieuDeVie` (domaine `usager`) : `Lieu` — type (référentiel `milieu-de-vie`), ressource facultative (identifiant
d'un partenaire), précision facultative (200 caractères : chambre, résidence hors répertoire), **adresse où l'on
intervient** (obligatoire, 300 caractères, celle d'un lieu de planification) —, jour `depuis`, et `Declaration` (auteur,
instant). Refus à clés traduits (`refus_fr`/`refus_en`). Le référentiel `milieu-de-vie` est déclaré au domaine
(`ReferentielsDeLaFiche.milieuDeVie()`), au module `usager` : **Domicile, RPA, RI, RTF, CHSLD, Autre milieu de vie** —
les milieux que nomment Q15 et le continuum du critère 8.3. Ajouté à une version, il rejoint les établissements existants
à la lecture (ADR-0169). Option A2 écartée : une adresse n'a ni ressource ni période, et la fiche s'enregistre entière.
Option A3 écartée : un formulaire ne porte ni période ni lecture « au jour » pour la planification.

**B1.** `HistoriqueDesMilieuxDeVie.de(déclarations)` ordonne par jour, puis instant de déclaration : chaque période vaut
`depuis` → veille de la suivante; deux déclarations du même jour, la plus récente corrige l'autre (marquée
**remplacée**, jamais en vigueur, toujours lisible). `enVigueurLe(jour)` rend le milieu d'un jour, rien avant la première
déclaration; un jour futur **annonce** un changement. Table `milieu_de_vie` (Liquibase **210**) : en ajout seul par
déclencheur (`historique_de_la_fiche_en_ajout_seul()`, sauf destruction sur instruction), cloisonnée
(`telesoin_cloisonner`), commentée colonne par colonne; export complet et destruction ciblée sans classement particulier
(colonnes `etablissement`, `usager_id`). Option B2 écartée : une période modifiable réécrit le passé. Option B3 écartée :
l'historique de la fiche dit quelle valeur a changé, pas laquelle valait tel jour.

**C1.** Port `RessourcesDesMilieuxDeVie` (domaine `usager`) : `proposees` (partenaires **actifs**, par nom) et
`ressource` (actif ou non : un milieu passé la nomme encore). Adaptateur `RessourcesDesMilieuxDeVieAuRepertoire`
(racine de composition) sur `PartenairesPourLesAutresModules`, gardé par le module « partenaires » : sans lui, aucune
ressource, et le milieu se déclare sans elle. Une ressource nommée doit être au répertoire de l'établissement; sans
adresse saisie, le milieu prend **celle de la ressource**. La liste des ressources n'est rendue qu'à qui peut modifier la
fiche (minimum nécessaire). Option C2 écartée : le module des partenaires est facultatif, et une ressource qui déménage
changerait après coup où vivait l'usager. Option C3 écartée : ni lien au répertoire ni adresse proposée.

**D1.** Port `MilieuxDeVieEnVigueur` (domaine `usager`) → `MilieuxDeVieEnVigueurDeLaFiche` (application `usager`), passé
à la planification par `SourcesDeLaPlanification.Dossiers`. `PlanifierLesInterventions.planifier` : lieu vide et usager
nommé → adresse du milieu au **premier jour**; sinon, le refus existant (« Une intervention a un lieu… »).
`PlanifierLesInterventions.lieuParDefaut` (`GET /api/planification/usagers/{usager}/lieu-par-defaut?jour=`, permission
de planifier et portée sur l'usager) rend le milieu en clair, l'adresse et le jour depuis lequel il vaut; l'agenda le
propose dans le champ « Lieu », avec son origine, et le laisse modifier. Option D2 écartée : l'occurrence ne porte pas
de lieu propre (ADR-0040); une série qui traverse un déménagement s'annule et se replanifie, comme toute série.
Option D3 écartée : la réponse à Q15 demande que la planification en tienne compte.

**Accès et journal.** Droits existants de la fiche (ADR-0026) : lire `usager.fiches.consulter`, déclarer
`usager.fiches.modifier`. Actes `CONSULTER_LE_MILIEU_DE_VIE` (dossier et lieu par défaut) et
`DECLARER_UN_MILIEU_DE_VIE`, l'usager nommé. Adresses : `GET|POST /api/registre-usagers/{usager}/milieux-de-vie`,
`GET /api/planification/usagers/{usager}/lieu-par-defaut`. Écran : carte « Milieu de vie » de la fiche
(`/usagers/:id/fiche`), champ « Lieu » de l'agenda (`/agenda`).

## Conséquences

- Positives : Q15 démontrable — le dossier dit où vit l'usager, chez quelle ressource, depuis quand, avec son historique;
  la planification en tire le lieu par défaut, modifiable. 3.2 (coordonnées), 5.2 (lieu) et 8.3 (RPA, RI, RTF reliées
  au répertoire) s'en trouvent précisés.
- Négatives : le lieu se fixe au premier jour d'une série (pas de recalcul par occurrence). L'adresse du milieu est un
  texte, non géocodé ici (les routes géocodent le lieu, ADR-0062). Une ressource qui change d'adresse demande une
  nouvelle déclaration pour ses résidents. L'accès du personnel du milieu (partenaire) au dossier reste celui des
  mandats et des règles par type (ADR-0047, ADR-0141) : le milieu de vie n'ouvre aucun accès.

## Preuves

- Domaine (100 %) : `MilieuDeVieTest`; BDD `usager/milieu-de-vie-au-dossier.feature` (CE-01 à CE-07).
- Application : `MilieuDeVieApplicationTest`, `PlanificationApplicationTest` › Lieu par défaut,
  `PartenairesApplicationTest` › ressourcesDesMilieuxDeVie; contrat `ContratDuDepotDesMilieuxDeVie` (mémoire et JDBC).
- PostgreSQL : `MilieuDeVieSurPostgresTest` (contrat, déménagement en RPA, lieu par défaut, ajout seul, RLS, commentaires,
  cloisonnement, refus); `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`, `ModelesSurPostgresTest`
  (197 valeurs). Points d'entrée : BDD `points-d-entree/usager/points-d-entree-du-milieu-de-vie.feature` (CE-01 à CE-11).
- Interface : Karma `milieu-de-vie.spec.ts`, `service-milieu-de-vie.spec.ts`, `service-planification.spec.ts`; e2e
  EF-3.2-5, EF-5.2-4 et EF-5.2-5 (axe-core et recouvrement dans chaque état).
