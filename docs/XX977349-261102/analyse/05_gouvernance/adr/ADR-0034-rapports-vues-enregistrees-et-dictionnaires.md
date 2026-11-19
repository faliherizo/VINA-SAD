# ADR-0034 — Rapports : filtres et tri sur colonnes déclarées, vues enregistrées sans résultat, détail sous la portée de la donnée, dictionnaires des données et des interventions

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **11.2**, **11.4** (lot K1); **11.3** en partie (dictionnaire consultable; l'exploitation autonome reste une question ouverte)
- **Questions liées** : 11.3 au registre des points ambigus (« exploitation autonome » : accès direct, connecteur BI ou exports ?), QR-06 (accès par territoire)

## Contexte et problème

Le Devis exige que « les utilisateurs autorisés [puissent] filtrer, trier, enregistrer des vues et
accéder au détail soutenant un indicateur » (11.2); que la solution fournisse « un dictionnaire de
données documenté et permet[te] l'exploitation autonome des données par l'établissement pour la création
de rapports et tableaux de bord » (11.3); et qu'elle permette « la gestion d'un dictionnaire configurable
des interventions et services pouvant être harmonisé avec les nomenclatures applicables de
l'établissement » (11.4).

L'existant : un catalogue de rapports codés (`TypeRapport`, AD-26) recalculés à chaque demande, filtrés
par période et territoire (`PortefeuilleRapport`); l'écran `/rapports` sans tri, sans vue ni détail. Un
dictionnaire de données complet, tiré des commentaires PostgreSQL, remis seulement dans le paquet de
l'export (FONC-T07, `SchemaDeLaBase`, `PerimetreDeLExport`). Les référentiels « type d'intervention »
et « service offert » (ADR-0004/0006/0024) avec **un seul** code externe par valeur, sans définition,
unité, durée ni période de validité.

## Facteurs de décision

- Aucun SQL composé avec un nom de colonne ou une valeur venant du client; liste blanche des colonnes.
- Une vue partagée ne donne jamais accès à plus que les droits de celui qui l'ouvre.
- Le détail nominatif suit la même permission et la même portée d'équipe que la liste d'origine, et sa
  lecture est journalisée.
- Ne pas dupliquer les référentiels existants; aucune donnée ni code ministériel inventé.
- Aucune liste métier nouvelle en dur (`ListesMetierArchitectureTest`, plafond inchangé).
- Aucun magasin d'agrégats parallèle (AD-26).

## Options envisagées

### A. Filtres et tri (11.2)

1. **Appliqués dans le domaine aux lignes déjà calculées, sur les colonnes déclarées du type**
   (`AffichageDuRapport`) (retenue).
2. Traduits en clauses SQL par rapport (ORDER BY / WHERE dynamiques).
3. Appliqués dans le navigateur seulement.

### B. Vues enregistrées (11.2)

1. **Paramètres seulement (rapport, période glissante en jours, territoire, filtres, tri), rejoués sous
   les droits du lecteur; partage personnel, à une équipe dont l'auteur est membre, ou à
   l'établissement, sous permission** (retenue).
2. Instantanés du résultat enregistrés avec la vue.
3. Vues dans le stockage local du navigateur.

### C. Accès au détail (11.2)

1. **Détail déclaré par rapport (`DetailOffert` : colonnes de dimension, colonnes du détail, écran de
   l'élément), exigeant le droit au détail, le droit de lire la donnée détaillée et sa portée d'équipe,
   journalisé** (retenue).
2. Lien de chaque ligne vers l'écran de liste d'origine pré-filtré.
3. Détail générique « toutes les lignes sources » pour tout rapport.

### D. Dictionnaire des interventions et des services (11.4)

1. **Fiche du dictionnaire rattachée à une valeur de référentiel existante (définition, unité, durée
   normée, validité) et correspondances datées vers des nomenclatures elles-mêmes en référentiel**
   (retenue).
2. Nouveau référentiel « intervention-ou-service » qui recopierait les valeurs.
3. Attributs supplémentaires sur les deux référentiels (définition, unité, code I-CLSC…).

### E. Dictionnaire de données et exploitation autonome (11.3)

1. **Rendre consultable à l'écran et téléchargeable le dictionnaire de l'export, même source; documenter
   l'exploitation autonome comme question ouverte** (retenue).
2. Livrer des vues analytiques en lecture et un compte d'accès direct pour un outil de BI.
3. Construire un constructeur de rapports dans la solution.

## Décision

**Filtres et tri.** `FiltreDeColonne` (colonne, `OperateurDeFiltre` — contient, égal, au moins, au plus —,
valeur ≤ 200 caractères), `TriDeColonne` (colonne, `SensDuTri`), réunis dans `AffichageDuRapport` (au
plus 10 filtres). Chaque colonne est vérifiée contre `TypeRapport.colonnes()` **avant** toute lecture;
les comparaisons « au moins / au plus » n'acceptent qu'une colonne entière ou décimale, et y comparent
des nombres; le tri des nombres est numérique, celui des textes suit l'ordre alphabétique français. La
requête du rapport ne change pas : le domaine retire et ordonne des lignes déjà agrégées. Adresse :
`GET /api/rapports/{code}?filtre=colonne:OPERATEUR:valeur&tri=colonne&sens=CROISSANT|DECROISSANT&territoire=`,
et le même pour `…/csv` (l'export dit ce que l'écran montre). Les trois énumérations sont classées
techniques : chaque valeur est une règle que le code applique.

**Vues enregistrées.** Tables `vue_de_rapport` et `vue_de_rapport_filtre` (Liquibase 081) : nom unique
par auteur, rapport, période glissante de 1 à 460 jours, territoire, tri, partage (`PERSONNELLE`,
`EQUIPE` avec l'équipe, `ETABLISSEMENT`). Aucune donnée de résultat. L'ouvrir, c'est produire le rapport
avec ses paramètres sous les permissions du lecteur : le partage ne transmet aucun droit. Enregistrer
exige `rapports.rapports.produire`; partager exige en plus `rapports.vues.partager`, et une vue ne se
partage qu'à une équipe active dont l'auteur est membre. Seul l'auteur la modifie ou la supprime; une
vue que la personne ne voit pas est « introuvable ». Une vue appartient au compte de son auteur
(`compte_utilisateur.identifiant`) : la destruction de ce compte l'efface (rattachement déclaré dans
`PerimetreDeLaDestruction`), filtres compris. Adresses : `GET|POST /api/rapports/vues`,
`PUT|DELETE /api/rapports/vues/{id}`.

**Détail.** Le rapport des délais des demandes (2.3) est le premier à offrir son détail : une ligne
(service, territoire, intervalle) s'ouvre sur les demandes qu'elle compte — usager, équipe, réception,
jalon atteint, délai —, chacune liée à sa fiche `/demandes/{id}`. `ForerUnIndicateur` exige
`rapports.detail.consulter` (pilotage seulement : l'extraction travaille sur des données pseudonymisées),
puis `demandes.demandes.consulter`, et passe au dépôt la **portée d'équipe** de cette dernière, traduite
en clause : le détail ne montre jamais une demande que la file aurait cachée. La requête est fixe : les
valeurs de la ligne sont des paramètres liés, l'intervalle choisit l'une de trois expressions écrites
dans l'adaptateur. Au plus 500 éléments, avec l'indication qu'il y en a d'autres. La consultation est
journalisée (`CONSULTER_LE_DETAIL_D_UN_INDICATEUR`), sans nom d'usager dans les journaux techniques. Le
catalogue n'annonce le détail (`dimensionsDuDetail`) qu'à qui peut l'ouvrir. Adresse :
`GET /api/rapports/{code}/detail?ligne.<colonne>=valeur…`.

**Dictionnaire des interventions et des services.** Tables `dictionnaire_entree` (une fiche par valeur
de `type-d-intervention` ou `service-offert` : définition ≤ 2000 caractères, unité de mesure, durée
normée de 1 à 1440 minutes, validité du/au) et `dictionnaire_correspondance` (nomenclature, code ≤ 60,
libellé facultatif, validité du/au). Le code, les libellés, l'ordre, l'activation et le code externe
restent au référentiel : la fiche le complète, elle ne le recopie pas. Deux référentiels nouveaux, du
module socle `referentiel` : `unite-de-mesure` (Intervention à l'acte, Visite, Heure de service) et
`nomenclature-externe` (I-CLSC, nomenclature locale) — semences génériques que l'établissement renomme ou
complète; **aucun code ni durée n'est semé**. Une nomenclature n'a qu'un code en vigueur à la fois pour
une valeur : une correspondance qui en chevaucherait une autre est refusée, il faut fermer l'ancienne à
une date — elle reste lisible pour le passé. Consultation : `referentiel.dictionnaire.consulter`
(pilotage, extraction, administration); modification : `referentiel.dictionnaire.administrer`
(administration), journalisée (`ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS`). Adresses :
`GET /api/dictionnaire-des-interventions`, `…/csv`, `PUT …/{type}/{valeur}`,
`POST …/{type}/{valeur}/correspondances`, `POST …/correspondances/{id}/fermeture`. Le CSV (une ligne
par correspondance) neutralise les cellules qui commencent par `= + - @`.

**Dictionnaire de données.** `DictionnaireDeDonneesDuSchema` lit le catalogue de la base avec le même
périmètre que l'export (`PerimetreDeLExport`) : tables exportées, colonnes, types, obligations,
significations, portée, puis ce que l'export laisse et pourquoi. Écran `/dictionnaire-de-donnees`
(recherche, tables dépliables) et `GET /api/rapports/dictionnaire-de-donnees` (+ `/csv`, même format que
le `dictionnaire.csv` du paquet), sous `rapports.dictionnaire.consulter` (pilotage, extraction,
administration). Le dictionnaire ne contient aucune donnée; sa lecture n'est pas journalisée.

**Contextes et modules.** Nouveau paquet `domain.dictionnaire` / `application.dictionnaire`, déclaré par
le module socle `referentiel` (il documente des valeurs de tout module). Les vues, le détail et le
dictionnaire de données vivent dans `rapport` (module `rapports`). Ni l'un ni l'autre n'est un contexte
de santé; seul le détail désigne des usagers, et il est journalisé.

## Conséquences

- Positives : 11.2 démontrable (filtres, tri accessible, vues personnelles et partagées, détail nominatif
  sous permission et portée); 11.4 démontrable (définitions, unités, durées, validité, correspondances
  multiples et datées, export CSV pour l'harmonisation); 11.3 avance (dictionnaire consultable et
  téléchargeable sans produire de paquet). Export complet et destructions couvrent les quatre tables
  (Liquibase 081), éprouvés sur PostgreSQL.
- Négatives : un seul rapport offre son détail; les autres (activité, alertes, adhésion) l'attendent,
  chacun avec le droit de sa donnée. Le filtre porte sur les lignes agrégées : on ne filtre pas sur une
  dimension que le rapport n'affiche pas (programme, équipe). Le territoire d'une vue n'est pas encore
  choisi à l'écran (paramètre accepté par l'adresse). Le dictionnaire des interventions n'est pas encore
  joint aux lignes des rapports (code I-CLSC par ligne) : le rapprochement se fait par le CSV. L'
  « exploitation autonome » (11.3) reste ouverte : ni vue analytique en lecture, ni connecteur BI, ni
  constructeur de rapports — à trancher avec l'organisme (registre des points ambigus, 11.3).
- Option A2 écartée : composer ORDER BY / WHERE avec des noms venus du client est la porte de l'injection,
  et chaque rapport aurait sa traduction. Option A3 écartée : l'export CSV ne dirait pas ce que l'écran
  montre, et le tri d'une page partielle mentirait.
- Option B2 écartée : un instantané partagé montrerait des chiffres que le lecteur n'a peut-être pas le
  droit de voir, et vieillirait sans le dire. Option B3 écartée : ni partage, ni survie à un changement
  de poste.
- Option C2 écartée : les listes d'origine ne filtrent ni par intervalle atteint ni par période de
  réception; le lien montrerait autre chose que ce que compte la ligne. Option C3 écartée : un détail
  générique ignorerait la permission propre à chaque donnée détaillée.
- Option D2 écartée : deux listes à tenir synchrones, et des données existantes rattachées à l'une
  seulement. Option D3 écartée : un attribut porte une valeur scalaire, ni plusieurs codes datés, ni
  l'historique d'une correspondance fermée.
- Option E2 écartée pour l'instant : un accès direct change l'architecture de sécurité (rôle de lecture,
  vues filtrées par établissement, journal) et dépend de la réponse de l'organisme. Option E3 écartée :
  hors de proportion avant de savoir ce que l'organisme attend.
