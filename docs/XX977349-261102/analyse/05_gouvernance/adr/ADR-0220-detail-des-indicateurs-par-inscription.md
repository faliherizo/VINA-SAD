# ADR-0220 — Détail des indicateurs par inscription : huit rapports et les tuiles des tableaux de bord

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigence** : Devis **11.2**, « chaque indicateur s'ouvre sur les éléments qui le composent »
- **S'appuie sur** : ADR-0034 (rapports, vues et détail nominatif), ADR-0079 (vues analytiques pseudonymisées),
  ADR-0139 (tableaux de bord graphiques), ADR-0198 (pagination de tout tableau)
- **Story** : US-618
- **Attente externe** : aucune

## Contexte et problème

La revue finale du 2026-12-10 a classé le critère 11.2 comme **partiel**. Deux rapports sur huit offraient le détail
d'une ligne : « Délais des demandes » et « Usagers en attente ». Les six autres n'en avaient pas, ni les tuiles des
tableaux de bord.

Le détail existant passait par un seul port, `DepotDetailDesRapports`. Une condition `switch` sur le type de rapport
choisissait la requête. Le droit des données était fixé à `demandes.demandes.consulter` pour tous les rapports. Pour
étendre ce mécanisme aux six autres rapports, il aurait fallu modifier ce `switch` à chaque ajout, ce qui va contre
l'OCP. Il aurait aussi fallu montrer des alertes, des notes cliniques, des appareils ou le journal sous le droit des
demandes, ce qui viole le refus par défaut.

Le détail d'une tuile pose une autre question. Une tuile agrège une vue analytique pseudonymisée. Son détail ne doit
ni lever la pseudonymisation, ni franchir l'établissement.

## Options considérées

1. **Agrandir le `switch`** du port unique, avec une branche par rapport.
2. **Une source par rapport, inscrite dans un catalogue.** Chaque rapport a son port `SourceDuDetail`. Celui-ci
   déclare son `DetailOffert` : dimensions, colonnes, caractère nominatif, lien, et droit des données avec sa portée
   d'équipe. Le domaine bâtit un `CatalogueDesDetails` à partir des sources que Spring lui remet.
3. **Pour les tuiles, ouvrir le dossier nominatif** derrière chaque point, à partir des identifiants internes des
   lignes agrégées.
4. **Pour les tuiles, relire la vue analytique elle-même**, filtrée sur le point choisi, avec toutes ses colonnes.

## Décision

L'option 2 est retenue pour les rapports, et l'option 4 pour les tuiles.

**Rapports.**
- `DetailsDesRapports` déclare les huit détails offerts. Chaque source d'infrastructure (`@Repository` ou
  `@Component`) rend le sien. Le catalogue refuse une inscription en double. Un rapport sans source « n'offre pas de
  détail ». Ajouter un rapport, c'est ajouter une source, sans modifier de code existant.
- **Le droit des données** est porté par le détail (`DroitDesDonnees`) : alertes, cohorte, dossier, parc, journal.
  `ForerUnIndicateur` exige d'abord `rapports.detail.consulter`, puis ce droit.
  - Si le détail a une portée d'équipe, la portée suit celle de **ce droit** (`PorteeDesEquipes`).
  - Le parc et le journal se lisent sur tout l'établissement.
- **Le caractère nominatif** est déclaré, lui aussi.
  - Un détail nominatif commence par `usager`, puis `equipe`. Ces cellules sont remplies par les dépôts de
    l'organisation et des usagers.
  - Un détail anonyme (parc, journal) n'a ni colonne usager, ni lien, ni lecture du registre.
- **La portée en SQL** s'écrit toujours de la même façon : `(:limitee = false or equipe_id in (:equipes))`, avec des
  paramètres liés. Un élément sans équipe responsable n'est montré qu'à qui lit tout l'établissement.
- `ProduireUnRapport` n'annonce les dimensions détaillables que si l'appelant a les deux droits.

**Tuiles.**
- `PointAForer` (domaine) transforme un point en `RequeteAnalytique` sur toutes les colonnes de la vue. Il garde les
  filtres de la tuile et ajoute :
  - pour un regroupement par valeur, l'égalité au groupe;
  - pour un regroupement par jour, mois ou année, les bornes `AU_MOINS` et `AU_PLUS` de la période.
- Quatre points sont refusés par une exception typée :
  - la part « autres », qui réunit plusieurs groupes;
  - le groupe sans valeur;
  - un instant exact regroupé par valeur;
  - une étiquette qui n'est pas un jour.
- `ForerUneTuile` reprend les droits de la tuile : permission de construire, activation du constructeur, validation
  par le catalogue. Il lit au plus 500 lignes, et l'acte est journalisé (`CONSULTER_LE_DETAIL_D_UN_INDICATEUR`).
- Le point d'entrée est `POST /api/rapports/analytique/graphique/detail`.

**Interface.**
- Un graphique `forable` porte un bouton « Détail » par groupe, et « Voir le détail » pour un indicateur. Les parts
  « autres » et les groupes vides affichent « Sans détail », sans bouton.
- Le détail s'ouvre sous le tableau de bord et reçoit le focus. Ses lignes passent par `ts-pagination`. Une note
  rappelle que les usagers y sont pseudonymisés.
- Le détail des rapports pagine aussi ses éléments, et n'affiche un lien que si l'élément en a un.

## Conséquences

- Le critère 11.2 est couvert pour les huit rapports et pour toutes les tuiles. Aucun changement de schéma n'est
  nécessaire : pas de changeset Liquibase, et les permissions existantes suffisent.
- La pseudonymisation et le cloisonnement des tuiles restent assurés par la base (vues `analytique.*`). Le détail n'y
  ajoute aucun chemin vers une table nominative.
- La clé de refus `refus.infrastructure.persistance.rapport-offre-detail` disparaît. Le refus vient désormais du
  domaine, et le message est conservé.
- Les preuves :
  - domaine : `CatalogueDesDetailsTest`, `PointAForerTest`;
  - application : `VuesEtDetailDesRapportsTest`, `TableauxDeBordTest`;
  - BDD : `detail-des-indicateurs.feature`, CE-01 à CE-07;
  - PostgreSQL réel : `DetailDesIndicateursSurPostgresTest` (portée d'équipe, cloisonnement, pseudonymisation);
  - Karma : graphique, tableaux de bord, rapports.

## Options écartées

- **Option 1** : chaque rapport ajouté modifierait le `switch`. Le droit unique des demandes montrerait des données
  cliniques sous un droit qui ne les couvre pas.
- **Option 3** : remonter du point agrégé au dossier nominatif lèverait la pseudonymisation que la vue analytique
  garantit (ADR-0079), et ouvrirait une table hors du dictionnaire. Qui doit voir des personnes nommées passe par les
  rapports, sous leur droit et leur portée d'équipe.
