# ADR-0067 — Facturation des prestataires : tarifs, import et rapprochement

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigences** : Devis **9.1** (les services facturés concordent avec les services autorisés et réalisés lorsque les
  données de réalisation et de facturation sont disponibles), **7.4** (le facturé comparé à l'autorisé et au rendu)
- **Story** : US-422 (lot G, partie G2)
- **Migration** : Liquibase 111
- **Complété par** : ADR-0110 (format d'import configuré par l'établissement; TFP1 reste le format livré)
- **Questions ouvertes** : QR-24 / question 7.4-9.1 — format des factures des prestataires (EÉSAD, RI-RTF,
  fournisseurs), grilles tarifaires, système financier cible

## Contexte et problème

Les ententes avec les partenaires (ADR-0047) disaient ce qu'un prestataire pouvait rendre, sans tarif; aucune facture
n'était reçue, et le rapprochement des services (ADR-0043) s'arrêtait au rendu.

## Facteurs de décision

- Le rapprochement est une fonction pure, éprouvée ligne à ligne : chaque écart a un nom et se dit en clair.
- Une ligne fautive n'est jamais devinée : l'import est refusé en disant laquelle.
- Une approbation malgré des écarts est motivée; une facture se décide une fois.
- Le module ne lit pas les entités des autres modules : un port rend les faits.

## Options considérées

1. **Tarifs par entente, import d'un fichier au format d'hypothèse TFP1, rapprochement automatique** (retenue).
2. Saisie manuelle des factures ligne à ligne : écartée comme seul moyen; un import est requis au volume d'une EÉSAD.
3. Lecture directe du système financier : écartée faute de cible connue; un adaptateur d'import s'y substituerait.

## Décision

Option 1.

- **Domaine** (`D/facturation/`) : `Tarif` (entente, service, unité heure ou visite, prix en cents, période; montant
  arrondi au cent), `LigneDeFacture`, `LectureDeFacture` (format TFP1 : `nam;date;service;quantite;montant`, 10 000
  lignes au plus, chaque ligne fautive dite), `EcartDeFacture` (usager inconnu, service inconnu, hors entente, non
  autorisé, non réalisé, quantité excédentaire, sans tarif, montant hors tarif, en double), `FaitsDuPrestataire`,
  `RapprochementDeFacture` (pure; quantité réalisée en heures au centième ou en visites), `FactureDePrestataire`
  (totaux, décision unique et motivée); ports `DepotFactures`, `DepotTarifs`, `FaitsDeFacturation`.
- **Application** : `RapprocherLesFactures` — tarifs (l'entente doit couvrir le service), import (lecture, période,
  rapprochement, enregistrement), consultation et décision, sous la permission `facturation.factures.rapprocher`,
  journalisées.
- **Infrastructure** : `FaitsDeFacturationJdbc` (usagers par NAM, services par code ou code externe, couvertures et
  tarifs des ententes, mandats, version en vigueur des services rendus — première ou correction approuvée —, lignes
  déjà facturées), `DepotFacturationJdbc`, `FacturesDesPrestatairesController`; écran « Factures des prestataires ».

## Conséquences

- Positives : 9.1 démontrable (`FacturationSurPostgresTest`); 7.4 complété côté facturé, par facture.
- Négatives : le réalisé n'est pas distingué par prestataire (tout service réalisé pour l'usager, ce service et ce
  jour compte); le format TFP1 est une hypothèse; les lignes nomment l'usager par son NAM et ne sont effacées qu'avec
  l'établissement (pièces comptables).
- Hors portée : export vers le système financier, contestation transmise au prestataire, écarts de facturation dans la
  file des écarts de 7.4.

## Complément (2026-11-25, US-469, Liquibase 152) — grilles tarifaires importées

Les tarifs d'un prestataire s'importent aussi en **grille CSV** (`reference;service;unite;prix;du;au`). Options
considérées : (1) saisie un à un, seule offerte jusqu'ici — écartée comme unique voie pour les grilles réelles de
l'organisme; (2) import qui écrit ce qui se lit et ignore le reste — écartée : une grille partielle fausserait le
rapprochement sans le dire; (3) **retenue** : **essai à blanc** (chaque ligne acceptée ou refusée avec son numéro et sa
raison, rien n'est écrit), puis **mise en vigueur** avec un motif d'une grille **sans ligne refusée**, en une
transaction. Chaque mise en vigueur est une **version datée** (`grille_tarifaire` : numéro, empreinte SHA-256 du
fichier, nombre de tarifs, motif, auteur; `tarif_de_grille` relie ses tarifs; ajout seul, cloisonné). Les tarifs étant
immuables, une grille nouvelle ne ferme pas les anciens : pour un même service et un même jour, **le tarif inscrit le
plus récemment l'emporte** (`Tarif.enVigueur`, utilisé par le rapprochement) — au lieu du premier trouvé. Preuves :
`GrillesTarifairesTest`, `ImporterLesGrillesTarifairesTest`, BDD US-469, `FacturationSurPostgresTest` › grilles,
Karma `grille-tarifaire.spec.ts`.

## Décisions à faire valider

1. Format des factures de chaque type de prestataire, et codes de service attendus.
2. Rattachement du réalisé au prestataire (service rendu par le partenaire, confirmé au portail).
3. Durée de conservation des factures et de leurs lignes nominatives.
