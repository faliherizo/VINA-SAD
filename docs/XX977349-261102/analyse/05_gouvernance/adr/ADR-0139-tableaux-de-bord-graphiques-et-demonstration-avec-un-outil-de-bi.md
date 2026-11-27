# ADR-0139 — Tableaux de bord graphiques composés par l'établissement, et démonstration de création autonome avec un outil de BI réel

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigence** : Devis **11.3** (dictionnaire de données documenté et exploitation autonome des données par
  l'établissement pour la création de rapports et **tableaux de bord**) — dépendance externe **D-08**
- **Complète** : ADR-0098 (comptes de lecture des vues analytiques, flux OData v4, constructeur de rapports),
  ADR-0079 (schéma `analytique`), ADR-0034 (dictionnaire de données, vues enregistrées) · **S'appuie sur** : ADR-0090
  (cloisonnement de la base), ADR-0123 (refus traduisibles), ADR-0108 (libellés des écrans)
- **Migration** : Liquibase 188 · **Stories** : US-530 (tableaux de bord), US-531 (démonstration avec un outil de BI)

## Contexte et problème

Après ADR-0098, deux restes tenaient le critère 11.3 en 🟡 :

1. **les tableaux de bord graphiques** « relevaient de l'outil de BI » : le constructeur rend des tableaux et des
   comptes, non des graphiques. Un établissement sans outil de BI — ou dont l'outil n'est pas encore branché — ne
   pouvait composer aucun tableau de bord;
2. **la création autonome avec un outil de BI** n'était tenue que par les protocoles (PostgreSQL, OData v4) :
   aucune preuve qu'un outil du marché s'y branche réellement et y crée questions et tableaux de bord sans
   développement.

Contraintes : mêmes droits, même cloisonnement et même journalisation que le constructeur (rien ne doit s'ouvrir à
qui le constructeur reste fermé); graphiques **accessibles** (WCAG 2.2 AA, SGQRI 008 3.0) — alternative textuelle,
couleur jamais seule porteuse de sens, contraste calculé ≥ 3:1 des éléments graphiques et ≥ 4,5:1 du texte, clavier,
thèmes clair et sombre; pas de dépendance lourde injustifiée; aucune adresse d'API orpheline.

## Décision

### 1. Tableaux de bord graphiques dans Télésoin (`/tableaux-de-bord`)

- **Domaine** (`domain.analytique`) : une tuile est un **graphique** sur une vue du dictionnaire — `TypeDeGraphique`
  (barres, lignes, anneau, indicateur), `MesureDeGraphique` (compte des lignes, ou somme, moyenne, minimum, maximum
  d'une colonne), `RegroupementDeGraphique` (par valeur, ou par jour, mois, année pour une colonne datée) et des filtres
  (ceux du constructeur). Les règles de forme sont dans le domaine : un indicateur ne regroupe pas, les autres types
  regroupent, un **anneau** ne montre que des parts qui s'additionnent (compte ou somme), une **courbe** suit un axe
  ordonné (colonne datée ou numérique), la colonne mesurée est numérique. `CatalogueAnalytique.validerGraphique`
  vérifie la définition contre la **liste blanche** du dictionnaire avant toute lecture.
- **Ce que montre un graphique** est décidé par le domaine (`DonneesDeGraphique.composer`), pour que le tableau de
  données équivalent montre exactement les mêmes points : un anneau range ses parts, garde les cinq plus grandes et
  réunit les autres en « autres » (refus au-delà de 1 000 groupes, et de toute part négative); barres et courbes
  s'arrêtent à 50 et 400 points et le disent.
- **Tableau de bord** (`TableauDeBord`, 1 à 12 tuiles) : mêmes règles qu'un rapport construit — définitions seulement,
  jamais un résultat; rafraîchi sous les droits de qui l'ouvre; auteur seul à le modifier ou le supprimer; personnel ou
  partagé à l'établissement sous `rapports.vues.partager`. Chaque tuile est vérifiée contre le dictionnaire à
  l'enregistrement.
- **Application** : `ComposerDesGraphiquesAnalytiques` et `GererLesTableauxDeBord`, derrière les droits communs
  (`DroitsDuConstructeur` : permission `rapports.analytique.construire`, puis paramètre `constructeurDeRapports` de
  l'établissement). Actes journalisés : `COMPOSER_UN_GRAPHIQUE_ANALYTIQUE`, `CONSULTER_LES_TABLEAUX_DE_BORD`,
  `ENREGISTRER_UN_TABLEAU_DE_BORD`.
- **Lecture agrégée** (`AgregateurAnalytiqueJdbc`, `RequeteSqlDeGraphique`) : SQL **paramétré** — seuls des
  identifiants de la liste blanche cités, des fonctions d'agrégat et des découpages du calendrier codés entrent dans le
  texte; valeurs et limite liées; même connexion, même rôle `telesoin_application`, même établissement de session et
  même délai de 30 s que le constructeur.
- **Persistance** : table `tableau_de_bord` (Liquibase 188), cloisonnée par `telesoin_cloisonner`, tuiles en JSON
  relues par les constructeurs du domaine.
- **Points d'entrée** : `POST /api/rapports/analytique/graphique` (composer ou rafraîchir une tuile),
  `GET|POST /api/rapports/analytique/tableaux-de-bord`, `PUT|DELETE …/tableaux-de-bord/{identifiant}`; tous appelés par
  l'écran. **Rafraîchir** un tableau, c'est rejouer chaque tuile par la même adresse — une tuile refusée (colonne
  retirée du dictionnaire) l'est seule, dans sa tuile, sans faire tomber le tableau.

### 2. Graphiques : SVG et HTML maison, sans bibliothèque

- Barres en HTML (largeurs proportionnelles), courbe et anneau en SVG, indicateur en texte. Aucun texte n'est dessiné
  dans un SVG mis à l'échelle : bornes, étiquettes et légende sont du HTML, lisible à toute largeur.
- **Alternative textuelle** : le graphique porte un **résumé** comme nom accessible (`role="img"` : titre, nombre de
  groupes, bornes), et son **tableau de données équivalent** (en-têtes de colonne et de ligne) s'ouvre sous chaque
  graphique, au clavier (`<details>`).
- **La couleur ne porte jamais seule le sens** : chaque série de l'anneau a son **motif** (plein, hachures, points,
  quadrillage…) en plus de sa couleur, sa légende écrite avec valeur et part; les barres sont étiquetées une à une.
- **Contraste calculé** : jetons `--ts-serie-1` à `--ts-serie-6`, ≥ 5,2:1 sur les trois surfaces claires et ≥ 5,5:1
  sur les trois surfaces sombres (au-delà des 3:1 de 1.4.11); les textes sont ceux de la page (≥ 4,5:1). L'essai de
  bout en bout **mesure** le contraste réel des barres, de la courbe et des parts sur la surface de la tuile, dans les
  deux thèmes.

### 3. Démonstration de création autonome avec un outil de BI réel (US-531)

`CreationAutonomeAvecMetabaseSurPostgresTest` démarre **Metabase** (`metabase/metabase:v0.64.9`, libre, AGPL-3.0) en
conteneur, le met en service par son API publique, y **branche la base par configuration seule** (hôte, base, compte
`bi_…` et mot de passe ouverts par l'application, ADR-0098), attend la synchronisation, puis crée par l'API de l'outil
— les gestes que son écran enregistre — une **question construite sans SQL** (nombre de demandes par état, en
barres) et un **tableau de bord** qui la porte. L'essai vérifie que l'outil ne découvre que les vues `analytique.*`
(aucune table source, aucune colonne identifiante), que la question et le tableau de bord ne rendent que
l'établissement du compte, et qu'une requête SQL libre sur une table source est refusée par la base.

## Options écartées

- **Laisser les graphiques à l'outil de BI seul** : un établissement sans outil branché n'aurait aucun tableau de
  bord; le Devis demande que la SOLUTION permette leur création.
- **Une bibliothèque de graphiques** (Chart.js — MIT, ≈ 200 ko; ECharts — Apache-2.0, ≈ 1 Mo; Apache Superset
  embarqué; D3 — ISC, ≈ 280 ko) : quatre formes simples ne justifient ni le poids ni la surface d'attaque, et un
  rendu en `<canvas>` (Chart.js, ECharts) n'est pas accessible en soi — il faudrait de toute façon écrire le résumé,
  le tableau équivalent, les motifs et le contraste. D3 n'apporte que des calculs que le domaine fait déjà. Le SVG
  maison est entièrement couvert par les essais (Karma, axe-core, contraste mesuré).
- **Graphiques rangés dans `rapport_analytique`** : un rapport construit est un tableau de lignes; une tuile est une
  agrégation à une mesure et un regroupement. Deux natures, deux tables.
- **Rafraîchissement par le serveur, en un appel pour tout le tableau** : une tuile refusée ferait échouer le tableau
  entier, ou il faudrait traduire les refus hors du gestionnaire d'erreurs. Une adresse par tuile garde le refus
  traduit, précis et localisé à sa tuile.
- **Démonstration avec Apache Superset** : même preuve, mais une mise en service plus lourde (Redis, initialisation
  de la base des métadonnées) pour un essai automatisé; Metabase démarre seul (base interne H2) et s'administre
  entièrement par API.
- **Client OData v4 de référence** (Apache Olingo) : non disponible dans le dépôt Maven hors ligne du poste; le flux
  reste éprouvé par ses propres essais (ADR-0098) et la démonstration passe par le compte PostgreSQL, que Power BI lit
  aussi (« Base de données PostgreSQL »).

## Conséquences

- Positives : l'établissement compose seul ses tableaux de bord dans Télésoin, accessibles, sous les mêmes droits et le
  même journal que le constructeur; et la création autonome est **démontrée avec un outil de BI réel**, branché par
  configuration, qui crée question et tableau de bord sans développement.
- La couverture des graphiques est faite d'essais : domaine (100 %), application, BDD US-530 (application et points
  d'entrée), PostgreSQL réel, Karma, Playwright (axe-core dans chaque état, quatre largeurs, contraste mesuré dans les
  deux thèmes).
- Négatives : les graphiques se limitent à quatre formes et une série; les filtres d'une tuile existent dans l'API mais
  ne se saisissent pas encore à l'écran des tableaux (le constructeur les offre); pas d'export d'image du graphique (le
  tableau de données s'exporte par le constructeur).
- L'essai Metabase télécharge une image d'environ 830 Mo et démarre en une à deux minutes : il tourne avec les essais
  sur PostgreSQL, ignoré sans démon Docker.
- **Reste externe (⛔)** : la démonstration avec **Power BI de l'organisme** (outil propriétaire, hors du poste) —
  la compatibilité est tenue par PostgreSQL et OData v4, et désormais éprouvée contre un outil réel du marché, non contre
  celui de l'organisme.
