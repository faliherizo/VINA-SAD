# Cas d'essai — Lot TI 9 : calendrier de conservation, gel et repérage de l'échu (domaine)

- **Exigence** : Devis 16.19 — « La SOLUTION applique les calendriers approuvés de conservation,
  archivage, gel et épuration par type de donnée ou document, avec rapports d'exécution. »;
  Devis 16.14 et Contrat 10.12.01 — journaux « conservés pour une période minimale de DOUZE (12)
  mois suivant l'opération ».
- **Objet essayé** : `RegleDeConservation.consigner`, `CalendrierDeConservation`, `GelDeConservation`,
  `RepereurDEcheances.reperer`, `PropositionDEpuration.approuver` / `refuser` (ADR-0036).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/conservation/calendrier-gel-et-echeances.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Catégorie « dossier de l'usager » sans règle | Repérer l'échu | Aucun élément; raison « durée à fixer » | Défaut prudent : sans durée fixée par l'établissement, rien n'est détruit |
| CE-02 | Règle 24 mois après l'inscription; usager inscrit il y a 3 ans | Repérer l'échu | Le dossier de l'usager est proposé, échu depuis 1 an | Échéance = point de départ + durée, au calendrier de l'établissement |
| CE-03 | Même règle; usager inscrit il y a 1 an | Repérer l'échu | Aucun élément | Rien n'est échu avant l'échéance |
| CE-04 | Usager échu, gel actif sur lui | Repérer l'échu | Aucun élément; raison « gel » | Le gel suspend toute épuration de l'usager |
| CE-05 | Usager échu, gel posé puis levé | Repérer l'échu | Le dossier est proposé | Un gel levé ne suspend plus rien |
| CE-06 | Usager échu, gel actif sur la catégorie | Repérer l'échu | Aucun dossier proposé | Le gel d'une catégorie suspend toute épuration de cette catégorie |
| CE-07 | Règle « fin du dernier épisode »; épisode encore ouvert | Repérer l'échu | Aucun élément | Sans point de départ survenu, rien ne court |
| CE-08 | Règle du journal à 6 mois | Consigner la règle | Refus | Le journal se conserve au moins 12 mois (Devis 16.14, Contrat 10.12.01) |
| CE-09 | Règle du journal à 12 mois; entrées de 13 mois | Repérer l'échu | Seuil du journal à aujourd'hui moins 12 mois | Épuration du journal par seuil de date |
| CE-10 | Règle du journal à 12 mois; un gel actif sur un usager | Repérer l'échu | Seuil maintenu, borné par l'usager gelé; raison « première entrée » | Le gel n'arrête l'épuration qu'à la première entrée visée (US-471, ADR-0115) |
| CE-11 | Version 1 en vigueur depuis le 2026-06-01 | Consigner une version 2 en vigueur le 2026-01-01 | Refus | Une version ne s'insère pas avant celle qu'elle remplace |
| CE-12 | Proposition d'épuration par « admin.a » | « admin.a » l'approuve | Refus (accès) | Celle qui propose n'approuve pas |
| CE-13 | Proposition d'épuration par « admin.a » | « admin.b » l'approuve | Approuvée; épuration approuvée remise au moteur de destruction | Aucune destruction sans approbation d'une autre personne |
| CE-14 | Proposition déjà approuvée | « admin.c » la refuse | Refus | Une proposition ne se décide qu'une fois |
| CE-15 | Proposition en attente | Refuser sans motif | Refus | Un refus se motive |
