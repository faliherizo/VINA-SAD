# ADR-0042 — Chronologie unifiée et historique du dossier de l'usager, assemblés à la lecture

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis, Conformité fonctionnelle 3.4 (historique des modifications au dossier, avec
  l'auteur, la date et l'heure), 3.6 (vue chronologique des notes d'évolution cliniques et administratives,
  recherche par date, titre, service, intervenant ou actes réalisés)
- **Story** : US-417 (lot B2)
- **Prolonge** : ADR-0018 (historique clinique en ajout seul), ADR-0026 (fiche de l'usager et son
  historique), ADR-0030 (plans versionnés), ADR-0031 (journalisation), ADR-0039 (addenda et corrections)

## Contexte et problème

Le dossier d'un usager était lisible par morceaux : la chronologie de santé (sept sources : problèmes,
allergies, médication, consultations, mesures, alertes, synthèses), les notes d'intervention paginées à
part, l'historique de la fiche à part, les plans, les fiches de formulaire, les demandes et les
interventions planifiées chacun sur leur écran. Aucune vue ne réunissait ce qui est arrivé à une personne,
et aucune ne disait, toutes rubriques confondues, qui a modifié quoi et quand.

## Facteurs de décision

- **Aucune donnée recopiée** : chaque fait a déjà sa table en ajout seul; une seconde copie divergerait.
- **Chaque rubrique sous ses propres droits** : la permission et la portée d'équipe de chaque module
  continuent de s'appliquer; la vue unifiée ne doit jamais montrer plus que la somme des vues séparées.
- **Modules indépendants** : un module ne lit jamais les tables d'un autre (règle d'architecture).
- **Lecture journalisée** : la chronologie désigne un usager et réunit des renseignements de santé.

## Options envisagées

1. **Table d'événements alimentée à l'écriture** (journal du dossier) : lecture rapide, mais chaque module
   doit écrire deux fois, et les droits de lecture de chaque rubrique se perdent dans une table commune.
2. **Assemblage à la lecture par sources déclarées** (retenue) : chaque module fournit une
   `SourceDeLaChronologie` et, s'il a un historique, une `SourceDeLHistorique`, dans son propre contexte et
   sous ses propres droits; l'application les réunit, trie et pagine.
3. **Vue SQL unique** sur toutes les tables : rapide, mais viole la règle « un module ne lit pas les tables
   d'un autre » et contourne les permissions applicatives.

## Décision

Option 2.

- **Domaine** (`domain/chronologie`, module `usager`) : `ElementDeChronologie` et `ModificationDuDossier`
  sont des vues construites à chaque lecture; `FiltreDuDossier` (rubriques, période — début compris, fin
  exclue —, auteur, équipe, texte cherché sans égard à la casse ni aux accents); `ChronologieDuDossier` trie
  par date d'effet, sans doublon, et pagine; `HistoriqueDuDossier` trie par date de consignation.
- **Sources** : notes (note tardive, rectification liée et son motif, addenda), fiches de formulaire et
  leurs corrections, versions de plans, pas des demandes, interventions planifiées (annulées visibles),
  consentements, santé (les sept sources existantes), fiche de l'usager (historique seulement).
- **Droits** : chaque source vérifie sa permission et sa portée d'équipe; ce qu'on ne peut pas lire rend
  une rubrique vide sans refuser le reste; un module inactif n'est pas lu. Hors portée d'équipe sur l'usager
  lui-même, la réponse est 403, comme les autres lectures du dossier.
- **Adresses** : `GET /api/registre-usagers/{id}/dossier/chronologie` et `…/dossier/historique`, permission
  `usager.chronologie.consulter` (modèles Intervenant et Pilotage clinique); actes journalisés
  `CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER` et `CONSULTER_L_HISTORIQUE_DU_DOSSIER`.
- **Filtres refusés** : une période inversée ou une rubrique inconnue est une règle métier non respectée
  (422).
- **Persistance** : aucune table; Liquibase 088 ajoute seulement un index sur
  `occurrence_intervention (etablissement, usager_id, debut)`.

## Conséquences

- La vue unifiée ne montre jamais plus que les vues séparées; la porter à une nouvelle rubrique revient à
  déclarer une source.
- **Plafonds par source** : 200 notes et 200 fiches au plus par lecture, et la limite propre aux sources de
  santé existantes; au-delà, les éléments les plus anciens n'apparaissent pas. À valider avec l'organisme.
- **Service et acte réalisé (complément du 2026-11-22)** : un élément porte une `Prestation` — le service
  (référentiel « service-offert ») et les actes réalisés — que seule sa source connaît : demande (service
  demandé), intervention planifiée (service prévu) et nouvelle rubrique **« Service rendu »**
  (`ServicesRendusAuDossier`, sous les droits de la consultation des services rendus : participant, ou
  équipe dans la portée; version en vigueur seule, correction approuvée signalée). Les filtres `service` et
  `acte` ne retiennent que les éléments qui les portent; l'écran ne propose que les services et actes
  présents au dossier (une valeur absente ne mènerait qu'à une page vide). L'historique les ignore : une
  modification n'en porte pas. Aucune table ni migration : l'index `ix_service_rendu_usager` existait.
- **Note d'intervention rattachée à un service (2026-11-22, Liquibase 101)** : la note et son brouillon
  portent un service facultatif du référentiel « service-offert » (`NoteIntervention.serviceOffert`,
  colonnes `note_intervention.service_valeur_id`, avec clé étrangère comme le type, et
  `note_brouillon.service_valeur_id`). Il est choisi à la rédaction (« Service », « Non précisé » par
  défaut), vérifié actif à l'inscription comme le type, et gardé par une rectification, qui documente la
  même intervention. `NotesAuDossier` le porte en `Prestation` : le filtre « service » retient désormais
  les notes qui en ont un. Les notes antérieures n'en ont pas et n'en reçoivent pas (ajout seul, AD-24).
  Option écartée : déduire le service de l'intervention planifiée la plus proche — une coïncidence
  d'horaire n'est pas un rattachement, et une note se consigne aussi hors de toute planification.
- Le coût de lecture croît avec le nombre de sources; l'index ajouté couvre la seule source qui n'en avait
  pas par usager.
