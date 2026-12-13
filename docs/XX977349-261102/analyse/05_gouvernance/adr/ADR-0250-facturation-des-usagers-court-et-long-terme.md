# ADR-0250 — Facturation des usagers court terme et long terme : grille versionnée, relevé clos par empreinte, totaux seuls pour l'exploitation

- **Statut** : Accepté le 2026-12-13 (mise en œuvre par US-630)
- **Date** : 2026-12-13
- **Story** : US-630 (ligne 28 de `03_roadmap_stories/05_stories_restantes.md`)
- **Étude** : [`analyse/entra-id.md`](../../entra-id.md), partie B
- **Exigences** : bordereau de prix de l'addenda no 3, items 5 à 12; Devis 16.10 (pseudonymisation), loi 5
  (minimisation)
- **S'appuie sur** : ADR-0036 (calendrier de conservation), ADR-0090 et ADR-0223 (cloisonnement), ADR-0101 (sel de
  pseudonymisation par établissement), ADR-0123 (refus aux clés de traduction), ADR-0179 (documents PDF/A-2b),
  ADR-0204 (super-administration de l'établissement), ADR-0240 (administration du tenant sans accès clinique)
- **Migrations** : Liquibase 386 (PostgreSQL) et 387 (SQL Server), six tables cloisonnées par établissement
- **Attentes externes** : ⛔ prix réels du bordereau signé; ⛔ durée de conservation comptable des relevés chez
  l'organisme

## Contexte et problème

Le bordereau de l'addenda no 3 oblige le soumissionnaire à choisir **un** modèle de licence : par utilisateur, selon la
catégorie (items 5 à 10), ou par usager suivi (item 11 pour le long terme, item 12 pour le court terme). Chaque prix
est un coût unitaire **annuel** par année du contrat. La partie B de `entra-id.md` propose une règle de décompte :
un usager est facturable s'il a au moins un jour de suivi actif dans le mois. Il compte une seule fois. Il compte en
long terme s'il a eu les deux types dans le mois. Un court terme qui dépasse trois mois passe au long terme le mois
suivant.

La plateforme ne sait rien de cela. `ContratDeLicence` porte la période et le plafond des licences utilisateurs.
Aucun épisode ne porte de type de suivi. Aucun relevé n'existe.

Questions à trancher :

1. où vit la facturation, et comment elle lit les épisodes sans emprunter le module clinique;
2. comment porter le type de suivi sans réécrire l'épisode;
3. comment représenter et arrondir l'argent;
4. comment figer un mois et le corriger;
5. qui voit quoi : l'exploitation de la plateforme (VINA) et l'organisme.

## Options considérées

### Emplacement

1. **Étendre le module « facturation » existant.** Écartée : ce module rapproche les factures des **prestataires
   externes** (ADR-0067). C'est une autre activité, avec d'autres permissions.
2. **Ajouter des colonnes à `contrat_etablissement`.** Écartée : une grille a plusieurs versions et plusieurs prix par
   année. Elle n'entre pas dans une ligne de contrat.
3. **Nouveau contexte `facturationusagers` dans le module socle « plateforme » (retenue).** La facturation suit le
   contrat, comme les licences. Elle lit les épisodes par **son propre port** (`SuivisDuMois`), que l'infrastructure
   réalise. Le domaine de la facturation ne dépend donc pas du module « prise en charge »
   (`ModulesDeclaresArchitectureTest`).

### Type de suivi

1. **Colonne `type` sur `episode_suivi`.** Écartée : l'épisode serait réécrit à chaque reclassement, sans trace du
   motif, et l'agrégat clinique porterait une notion de facturation.
2. **Déclaration en ajout seul, `type_de_suivi_d_episode` (retenue).** La dernière déclaration fait foi.
   L'historique garde l'auteur, l'instant et le motif. Le type se **déduit** de la fin prévue (court terme si la durée
   va de 7 jours à 3 mois). Il peut être **imposé** avec un motif, et un motif est exigé pour tout changement. Un
   épisode sans déclaration est facturé en **long terme** : c'est le cas par défaut de la règle B.2 (« long terme
   sinon »). Le geste appartient à « prise en charge » (`DeclarerLeTypeDeSuivi`,
   permission `prise-en-charge.suivis.gerer`). Il est journalisé (`DECLARER_LE_TYPE_DE_SUIVI`).

### Argent et arrondi

1. **`double`.** Écartée : les montants ne seraient plus exacts.
2. **Montant en centimes `long`.** Écartée : la division par 12 oblige à arrondir à chaque usager.
3. **Objet valeur `Montant` sur `BigDecimal`, à deux décimales (retenue).** Il refuse un nombre négatif, plus de
   deux décimales, et toute valeur de mille milliards de dollars ou plus. Le montant d'un type pour le mois vaut
   `coût annuel × facturables ÷ 12`, arrondi **une seule fois**, demi supérieur, au cent. Le total est la somme des
   deux types. Les montants traversent l'API **en texte décimal** (`"125.75"`) : JavaScript ne perd ainsi aucun cent.

### Année du contrat et cumul au volume

- L'année du contrat se compte en **mois entiers**, à partir du mois de son début. Un mois appartient à une seule
  année. Un mois hors de la période effective, options exercées comprises, est refusé (`MoisHorsContrat`).
- Le cumul des usagers-mois de l'année ne s'appuie que sur les **mois clos** de cette année, plus le mois calculé.
  Un mois provisoire ne fausse donc jamais le cumul des suivants. Le relevé donne, par type : la consommation du
  volume annuel du bordereau en pour cent, l'écart au prorata (`usagers-mois − volume × rang du mois`; un volume annuel de N usagers vaut 12 N
  usagers-mois), et une
  alerte au seuil de la grille (50 à 100 %). Sans volume, ces trois valeurs sont nulles.
- Les prix sont saisis **pour chaque année**. La hausse de 3 % à partir de l'an 4 est saisie, et non calculée : le
  bordereau signé fait foi.

### Clôture et corrections

1. **Recalculer le relevé à chaque lecture.** Écartée : un épisode reclassé ou un usager détruit après la facture
   changerait un mois déjà facturé.
2. **Triggers de base interdisant la mise à jour.** Écartée : ils bloqueraient aussi la destruction de fin de contrat
   (FONC-S06), qui doit effacer les relevés avec l'établissement.
3. **Relevé clos figé par empreinte, en ajout seul (retenue).**
   - `ReleveClos` porte les totaux et les lignes pseudonymisées, triées.
   - Il porte une empreinte SHA-256 calculée sur un **texte canonique explicite**, versionné `telesoin-releve-v1`.
     Ce texte couvre les champs du relevé, la version du sel, l'instant de clôture et les lignes.
   - Les entités JPA sont `@Immutable`, et l'unicité `(établissement, mois)` refuse une deuxième clôture
     (`MoisDejaClos`).
   - À la lecture, `estIntegre()` recalcule l'empreinte et l'interface la montre. Toute réécriture faite hors de
     l'application devient ainsi visible.
   - Un mois ne se clôt qu'une fois échu, au calendrier de l'établissement (`MoisNonEchu`).
   - Une correction se fait par **avoir**, en ajout seul et numéroté dans le mois. Le total des avoirs d'un mois ne
     dépasse jamais son montant (`AvoirExcedentaire`). Deux émissions simultanées se départagent par l'unicité du
     numéro (`EmissionConcurrente`).

### Qui voit quoi

1. **Un seul écran filtré par rôle.** Écartée : le filtrage serait une condition dans une vue partagée.
2. **Deux cas d'utilisation, deux contrôleurs (retenue).**
   - **`FacturationParLExploitation`** sert `/api/exploitation/facturation-des-usagers/**`. Il est réservé au
     superadmin au transport et dans le cas d'utilisation. Ses vues ne portent **que des totaux** : aucune ligne, ni
     nominative ni pseudonymisée. Son export n'emploie que `ReleveARediger.auxTotaux`.
     `FacturationDesUsagersArchitectureTest` garde que ni ce cas ni son contrôleur n'appellent ce qui porte le détail.
   - **`FacturationDeLEtablissement`** sert `/api/facturation-des-usagers/**`.
     - Il **refuse d'abord le superadmin** (`exploitation-sans-detail`), puis exige la permission
       `plateforme.facturation-des-usagers.consulter`. Cette permission appartient au modèle « Administration de
       l'établissement » et elle est classée parmi l'administration (ADR-0240).
     - Il ne lit que l'établissement de la session.
     - Le détail est **pseudonymisé** : `sha256("facturation:" + sel + ":" + usager)`, tronqué à 16 chiffres. Le sel
       est celui de l'établissement (ADR-0101). Le préfixe de finalité rend ce pseudonyme différent de celui des
       extraits d'évaluation, ce qui empêche de rapprocher les deux jeux.
     - Un mois clos garde les pseudonymes calculés à la clôture, avec la version du sel.
3. **Mêmes données pour tous, détail masqué côté interface.** Écartée : ce serait un contrôle d'accès placé côté
   client.

### Exports

`RedactionDuReleve` est un port, et chaque format est un adaptateur : CSV (UTF-8 avec marque d'ordre, champs protégés
contre l'injection de formule), JSON (même forme que l'API) et PDF/A-2b (`DocumentPdfA`). Les libellés viennent de
`libelles*.properties`, en français et en anglais. Un nouveau format s'ajoute par une rédaction de plus dans
`ConfigurationFacturationDesUsagers`, sans modifier de `switch`.

## Décision

Les options retenues ci-dessus.

Points d'entrée :

- `GET/PUT …/etablissements/{code}/grille`
- `GET …/releves`
- `GET …/releves/{mois}`
- `POST …/releves/{mois}/cloture`
- `POST …/releves/{mois}/avoirs`
- `GET …/releves/{mois}/export?format=`
- `GET …/tableau-de-bord?mois=`
- côté établissement : `GET /api/facturation-des-usagers/releves[/{mois}[/lignes|/export]]`
- `GET/PUT /api/suivis/{usager}/type-de-suivi`

Actes journalisés : `DEFINIR_LA_GRILLE_DE_PRIX`, `CLORE_UN_RELEVE_MENSUEL`, `EMETTRE_UN_AVOIR`,
`CONSULTER_LA_FACTURATION_DES_USAGERS`, `EXPORTER_UN_RELEVE_MENSUEL` et `DECLARER_LE_TYPE_DE_SUIVI`.

## Conséquences

- **Aucun prix n'est semé.** Les cellules de prix du bordereau sont vides tant que le contrat n'est pas signé.
  L'exploitation saisit la grille de chaque établissement. Volumes connus du lot 1 :
  - item 11 : 3 715, 3 789, 3 865, 3 942, 4 021;
  - item 12 : 1 412, 1 440, 1 469, 1 498, 1 528.

  ⛔ Les prix réels viendront du bordereau signé.
- Un relevé du modèle par utilisateur, ou d'une année sans coût CT et LT, se consulte sans montant. Il ne se clôt pas
  (`ReleveNonFacturable`). La facturation des items 5 à 10 reste celle des licences (`ConsulterLesLicences`).
- Les relevés, lignes et avoirs ont une colonne `etablissement`. Ils entrent donc d'eux-mêmes dans l'export complet,
  puis dans la destruction de fin de contrat. ⛔ Si l'organisme doit conserver ses relevés au-delà, pour sa
  comptabilité, il les exporte avant la destruction. La durée de conservation comptable reste à confirmer.
- La destruction d'un usager en cours de contrat efface ses déclarations de type par la clé étrangère vers
  l'épisode. Les relevés clos ne contiennent que des pseudonymes et restent intacts.
- Le tableau de bord de l'exploitation parcourt les établissements actifs. Il calcule chaque relevé provisoire à la
  demande : c'est acceptable pour quelques dizaines d'établissements. Au-delà, un instantané nocturne sera à
  envisager.
