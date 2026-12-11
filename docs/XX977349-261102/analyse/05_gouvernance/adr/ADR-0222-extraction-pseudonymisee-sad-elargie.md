# ADR-0222 — Extraction pseudonymisée SAD élargie : six vues analytiques inscrites au schéma, clés sous le même pseudonyme salé

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigence** : Devis **11.1** (« permet l'extraction de rapports en fonction des données cliniques disponibles »),
  **11.3** (dictionnaire documenté, exploitation autonome par l'établissement)
- **S'appuie sur** : ADR-0079 (schéma `analytique`, comptes de lecture), ADR-0098 (pseudonyme salé, barrière de
  sécurité, `etablissement_lu()`, constructeur, flux OData), ADR-0139 (tableaux de bord), ADR-0090 (cloisonnement)
- **Story** : US-619 (revue finale du 2026-12-10, critère 11.1)
- **Migration** : Liquibase 266 (`266-extraction-pseudonymisee-sad-elargie.sql`)

## Contexte et problème

L'extraction pseudonymisée des données cliniques SAD passait par trois vues du schéma `analytique` : `demandes`,
`occurrences`, `services_rendus`. Les autres objets cliniques du SAD — plans d'intervention (PII, PSI, PTI…),
évaluations du RSIPA, notes d'intervention, orientations, mandats des partenaires, heures autorisées CES/AAD — ne
sortaient que par l'export complet nominatif de l'établissement. La revue finale classait 11.1 « partiel » pour cette
raison, et 11.3 en portait la limite.

Il faut élargir l'extraction sans exposer d'identité (ni identifiant brut, ni NAM, ni nom, ni texte libre qui puisse
désigner une personne) et sans sortir de l'établissement. Une contrainte s'ajoute : une story parallèle (US-618) lit
déjà les vues existantes pour le détail des indicateurs; leurs noms et leurs colonnes ne changent pas.

## Options considérées

1. **Six vues documentées ajoutées au schéma `analytique`**, sur le modèle des trois premières. Le catalogue du
   constructeur, les tableaux de bord, le flux OData, les comptes de lecture et le dictionnaire les découvrent sans code.
2. **Six jeux de plus dans l'énumération `JeuDeDonnees`** de l'extraction d'évaluation (`/api/extraction`), chacun avec
   sa branche dans `DepotExtractionJpa`.
3. **Une vue unique « objets cliniques »** à colonnes génériques (nature, date, valeur…).

## Décision

**Option 1.** Le schéma `analytique` est le registre : `LecteurAnalytiqueJdbc` lit ses vues et leurs commentaires dans
`information_schema`, une vue ou une colonne non documentée n'y entre pas. Ajouter une vue documentée suffit, sans
toucher au Java (ouvert à l'extension, fermé à la modification).

### Vues

| Vue | Grain | Champs structurés exposés |
|---|---|---|
| `plans` | une version de plan | type de plan, version, mise en vigueur, dernière version, objectifs par état, responsabilités de partenaires, gabarit |
| `evaluations` | une évaluation du RSIPA | jour, profil ISO-SMAF, score SMAF, nature, version du format, dernière évaluation |
| `notes` | une note d'intervention | type, service, durée, délai de consignation, rectification / rectifiée, liée à une alerte, nombre d'addenda |
| `orientations` | une orientation | destinataire, statut, délai de réponse, nombre de commentaires |
| `mandats` | un mandat de partenaire | type de partenaire, équipe, service, période, en cours, durée |
| `heures_autorisees` | une autorisation | service, heures, périodicité, équivalent hebdomadaire, validité, remplacement, en vigueur |

### Pseudonymisation

- L'usager passe par `analytique.pseudonyme(usager, établissement)`, la fonction salée des vues existantes (sel tiré à
  la migration, lisible du seul propriétaire) : le même usager porte le même pseudonyme dans les neuf vues.
- Les clés des objets cliniques (plan, évaluation, orientation, mandat, demande, partenaire, autorisation et celle
  qu'elle remplace) passent par **la même fonction**. Elles se recoupent d'une vue à l'autre (le mandat désigne son
  orientation, l'orientation sa demande, le plan sa demande) sans qu'aucun identifiant brut ne sorte.
- Les équipes restent en clair : ce sont des unités de l'organisation, déjà montrées par `occurrences` et
  `services_rendus`, et c'est par elles qu'on recoupe la charge.
- **Aucun texte libre** : titre, problématique, objectifs, moyens, résultats et motifs d'un plan; résumé, addenda et
  motif d'une note; motif et commentaires d'une orientation; motif de fin d'un mandat; besoins et numéro de décision
  des heures; numéro et sommaire OEMC d'une évaluation; nom du partenaire; comptes des auteurs. La liste des champs
  exposés et retenus, vue par vue, est tenue dans le cas d'essai `US-619-extraction-pseudonymisee-sad-elargie.md`.
- `type_evaluation` sort : c'est la valeur catégorielle que le RSIPA donne à la nature de l'évaluation, non un texte
  rédigé au dossier.

### Cloisonnement

Chaque vue est une barrière de sécurité (`security_barrier`) filtrée par `analytique.etablissement_lu()` :
l'établissement de la session de l'application (rôle `telesoin_application`), ou celui du compte de lecture — jamais
un réglage de session. Les droits de lecture sont accordés aux seuls rôles `telesoin_application` et
`telesoin_analytique`; les tables sources restent fermées aux comptes de lecture.

### Index

La vue des notes demande si une note a été rectifiée : un index partiel `ix_note_intervention_rectifiee` évite un
parcours complet par ligne.

## Conséquences

- 11.1 : les plans, évaluations, notes, orientations, mandats et heures autorisées s'extraient pseudonymisés, en
  aperçu ou en CSV par le constructeur de rapports, et en flux OData par l'outil de BI de l'établissement.
- 11.3 : l'exploitation autonome n'est plus bornée aux trois premières vues; le dictionnaire décrit chaque colonne
  nouvelle (commentaire PostgreSQL exigé par `ExploitationAutonomeSurPostgresTest`).
- Aucun point d'entrée nouveau : OpenAPI, `fonctions-offertes.txt` et l'inventaire JMeter ne changent pas.
- Aucun code Java de production ne change; la couverture n'en est pas touchée. Les preuves sont
  `ExtractionPseudonymiseeSadSurPostgresTest` (contenu, recoupement des pseudonymes, absence de toute marque
  identifiante et de tout identifiant brut, compte de lecture d'un seul établissement, architecture des vues) et les
  scénarios BDD US-619 (CE-01 à CE-07).
- Les vues sont propres à PostgreSQL (`dbms:postgresql`), comme les trois premières; leur portage vers un autre SGBD
  suivra celui du schéma `analytique` (ADR-0213).
- La vue `demandes` ne porte pas encore de pseudonyme de la demande : plans, orientations et mandats se recoupent
  entre eux; joindre la demande demandera d'ajouter une colonne en fin de vue, dans une story qui reprendra la
  définition en vigueur de `demandes` (US-618 la lit).

## Options écartées

- **Option 2 (jeux d'extraction)** : chaque objet demandait une constante, une branche de `switch` et une requête JPA
  (modification, non extension); ces jeux portent un pseudonyme sous le sel du coffre de chaque établissement
  (ADR-0101), distinct de celui des vues : les objets SAD n'auraient pas recoupé `demandes`, `occurrences` et
  `services_rendus`. Ils ne seraient pas non plus lus par le constructeur, les tableaux de bord ni le flux OData.
- **Option 3 (vue générique)** : un modèle entité-attribut-valeur perd les types (le flux OData et les filtres typés
  du constructeur s'appuient sur eux) et rend le dictionnaire illisible pour l'établissement.
