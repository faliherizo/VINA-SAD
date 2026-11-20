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
- **Écarts restants à 3.6** : pas de filtre par service ni par acte réalisé (les notes ne portent pas de
  service; les actes réalisés relèvent du lot des services rendus, G). Le critère reste partiel.
- Le coût de lecture croît avec le nombre de sources; l'index ajouté couvre la seule source qui n'en avait
  pas par usager.
