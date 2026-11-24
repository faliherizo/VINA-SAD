# ADR-0075 — Conserver la valeur précédente des rattachements

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **16.17** (intégrité, provenance et historique des données reçues, créées ou modifiées)
- **S'appuie sur** : ADR-0018 (historique clinique en ajout seul), ADR-0013 (journal inaltérable)
- **Migration** : Liquibase 117

## Contexte et problème

Le relevé des mises à jour en place (2026-11-23) a montré que la plupart complètent une fois un état gardé (auteur
et date, condition sur l'état précédent) ou tiennent déjà leur historique (demandes, listes d'attente, fiche
usager). Deux valeurs se réécrivaient sans que l'ancienne soit conservée : le **territoire de rattachement** d'un
usager et le **port d'attache** d'un intervenant. L'acte était au journal d'utilisation, mais pas la valeur remplacée.

## Options considérées

1. **Historiser en base, par déclencheur, chaque premier rattachement, changement et retrait, avec la valeur avant et
   après, en ajout seul** (retenue) : aucune écriture ne peut l'éviter, y compris un script d'exploitation.
2. Historiser dans les dépôts JDBC : écartée — une écriture qui passerait à côté du dépôt échapperait à l'historique.
3. Remodeler les rattachements en versions : écartée — un changement de lecture dans tous les modules pour deux
   valeurs.

## Décision

Option 1. Tables `historique_rattachement_usager` et `historique_port_d_attache` (avant, après, instant, opération),
remplies par des déclencheurs PostgreSQL; une écriture identique ne s'inscrit pas; l'historique refuse toute
réécriture. Une **destruction** (fin de contrat, usager ciblé) n'est pas historisée et efface l'historique, comme le
reste : retenir la valeur pendant qu'on détruit irait contre la destruction elle-même. L'auteur reste celui de l'acte
au journal d'utilisation (`RATTACHER_UN_USAGER`, `RATTACHER_UN_INTERVENANT`).

## Conséquences

- Positives : la provenance d'un rattachement se reconstitue (`HistoriqueDesRattachementsSurPostgresTest`).
- Négatives : l'auteur se lit en recoupant le journal d'utilisation, non dans la table elle-même.
