# ADR-0024 — Structure organisationnelle SAD : entités pour les lieux, référentiels pour les listes, paramètres surchargés par lieu

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : Devis 1.2, **1.3**, **12.1**; fondations de 4.9, 5.9, 5.10, 8.1 (lot A1)
- **Questions liées** : QR-06 (limitation de l'accès par territoire), QR-02 (rôles), QR-05 (catégories d'intervenants)

## Contexte et problème

Le Devis exige des « paramètres distincts selon les territoires ou unités administratives » (1.3) et
l'intégration progressive « des professions, catégories d'intervenants, programmes et territoires, au
moyen de paramètres configurables » (12.1). Santé Québec Gaspésie compte 4 RLS et 5 équipes SAD (2 à la
Baie-des-Chaleurs); le Bas-Saint-Laurent, 8 RLS. L'existant offrait des territoires, des points de
service et des équipes (module `organisation`, AD-21) qui ne servaient qu'à filtrer : rien ne se
réglait par territoire, aucun usager ni intervenant n'y était rattaché, et la notion de programme
n'existait pas. Le territoire et l'unité serviront plus tard aux droits d'accès (QR-06), à la
planification (lot E) et aux rapports (lot K) : il faut pouvoir les joindre et les compter en base.

## Facteurs de décision

- Administrable sans développement (1.2), désactivation sans suppression, valeurs utilisées lisibles.
- Requêtes : décompter des milliers d'usagers par territoire et par programme sans les charger.
- Aucune donnée existante invalidée, aucune valeur inventée (rattachements facultatifs).
- Réutiliser les mécanismes existants : référentiels à attributs (ADR-0004/0006), paramètres datés en
  ajout seul (DYN-05), modules auto-déclarés (ADR-0005), journal (ADR-0013).
- Un réglage que rien ne lit ne doit pas être offert (principe déjà appliqué aux modules).

## Options envisagées

### A. Structure : référentiels hiérarchiques ou entités

1. **Territoires et unités en entités; programmes, services et types d'unité en référentiels**
   (retenue).
2. Tout en référentiels hiérarchiques (`territoire` → `unite` par listes dépendantes).
3. Tout en entités, programmes et services compris.

### B. Paramètres par lieu

1. **Historique distinct `parametre_localise` (niveau TERRITOIRE ou UNITE), résolution unité →
   territoire → établissement → défaut, seulement pour les paramètres que le module déclare
   « localisables »** (retenue).
2. Ajouter une portée à `parametre_etablissement` et rendre tout paramètre surchargeable.
3. Un niveau « équipe » en plus.

## Décision

**A1.** `territoire` et `point_de_service` restent des entités (009) et gagnent `actif`; l'unité
gagne un **type** (référentiel `type-d-unite-administrative` : CLSC, point de service, port
d'attache) et des **services offerts** (référentiel `service-offert`, table
`point_de_service_service`). Le **programme** est un référentiel (`programme` : SAPA, DP-DI-TSA,
santé physique, ceux que nomme le Devis). Les trois référentiels appartiennent au module
`organisation`; services et programmes sont des listes plates — les soins infirmiers servent plusieurs
programmes, les rattacher à un programme les dédoublerait. Le code garde le nom « point de service »
(adresses et extractions déjà livrées); l'interface dit « unité administrative ».

**Rattachements** (Liquibase 071) : équipe → unité (existant); intervenant → équipes (existant) et
**port d'attache** (`port_d_attache`, une unité au plus par établissement); usager → **territoire de
résidence** et **programmes** (`rattachement_usager`, `usager_programme`, module `usager`). Tous
facultatifs. Un territoire, une unité ou une valeur désactivés ne se choisissent plus; ce qui les
porte déjà les garde (seul un choix *nouveau* est validé).

**B1.** `parametre_localise` (ajout seul, valeur NULL = retour à la valeur héritée à partir de sa date).
`DescripteurDeModule.localisables(...)` déclare les paramètres surchargeables, qui doivent avoir un
défaut. `ParametresLocaux` (domaine) résout clé par clé; `ParametresDesLieux` (application) est le
pendant de `ParametresDEtablissement` pour un lieu. Premier paramètre localisable :
`usager.chargeDeCasCibleParIntervenant` (0 = aucune cible), lu par `ConsulterLaChargeDesTerritoires`
unité par unité (capacité = intervenants attachés × cible qui y vaut).

**Accès** : permissions `organisation.rattachements.gerer`, `usager.rattachements.gerer`,
`usager.charge-des-territoires.consulter` (pilotage et administration) et
`organisation.parametres-locaux.administrer` (administration). Le territoire **ne cloisonne toujours
rien** (AD-05) : la limitation de l'accès au dossier par territoire attend QR-06.

## Conséquences

- Positives : 1.3 démontrable (écran « Paramètres par territoire », provenance affichée); 12.1 :
  programmes, services et types d'unité s'ajoutent à l'écran Référentiels; les lots E et K peuvent
  joindre et compter par territoire, unité et programme (index de la migration 071). Export et
  destruction couvrent les nouvelles tables (colonne `etablissement`).
- Négatives : les rattachements d'usager ne sont pas historisés (remplacement journalisé
  `RATTACHER_UN_USAGER`); un historique daté sera nécessaire pour la charge de cas dans le temps
  (lot E). Pas de clé étrangère composite vers territoire et unité (comme en 009) : l'intégrité
  repose sur les cas d'utilisation. Deux suppressions écrites admises (port d'attache retiré,
  programmes remplacés), motivées dans `AucuneSuppressionPhysiqueArchitectureTest`.
- Option A2 écartée : un référentiel ne porte ni rattachement ni décompte indexé, et les droits, la
  planification et les rapports devraient joindre sur des valeurs génériques.
- Option A3 écartée : programmes et services n'ont pas de structure propre; en faire des entités
  dédoublerait l'administration des référentiels (libellés bilingues, import CSV, désactivation).
- Option B2 écartée : surcharger par lieu un paramètre que rien ne lit par lieu (longueur du mot de
  passe, fuseau) laisserait croire à un effet qui n'existe pas; et la clé primaire de la table
  existante aurait dû changer.
- Option B3 écartée : une équipe se recompose au gré des remplacements; un paramètre qui en
  dépendrait changerait sans décision.
