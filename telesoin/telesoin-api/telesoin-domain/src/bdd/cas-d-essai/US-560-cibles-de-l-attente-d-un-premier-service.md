# Cas d'essai — US-560 : cibles de Santé Québec, usagers en attente d'un premier service et durée de l'attente (domaine)

- **Exigence** : Devis 2.3 (délais entre la réception et la première intervention), 2.5 (listes d'attente par
  service, priorité, délais) et 11.2 (filtrer, trier, enregistrer des vues, accéder au détail d'un indicateur),
  précisés par l'addenda 1 — Q33 : « la solution doit permettre le **suivi des cibles de Santé Québec** applicables
  au SAD : **délais d'attente** et **nombre d'usagers en attente d'un premier service** ».
- **Objet essayé** : `DemandeEnAttente`, `IndicateursDAttente`, `StatistiquesDAttente`, `CibleDIndicateur`,
  `CiblesDeLEtablissement`, `EcartALaCible` (ADR-0175).
- **Définitions** (ADR-0175, à valider par l'organisme) : l'attente commence à la **réception de la demande**; le
  **premier service** est la première intervention de la demande (jalon du critère 2.3, constaté du premier service
  rendu); une demande close sans service sort de l'attente à sa clôture.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/rapport/cibles-de-l-attente-d-un-premier-service.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Deux demandes de Marie (deux services) et une de Paul, reçues avant le 2026-11-30, aucune servie | Compter les usagers en attente le 2026-11-30 | Établissement : 2 usagers, 3 demandes | Un usager compte une fois, quel que soit le nombre de ses demandes |
| CE-02 | Une demande reçue le 2026-11-01, premier service le 2026-11-20 | Compter les usagers en attente le 2026-11-15, puis le 2026-11-30 | 1, puis 0 | Le premier service met fin à l'attente |
| CE-03 | Une demande reçue le 2026-11-01, refusée le 2026-11-10 sans service | Compter les usagers en attente le 2026-11-15 | 0 | Une demande close sans service sort de l'attente à sa clôture |
| CE-04 | Trois demandes servies dans la période après 10, 20 et 60 jours d'attente | Lire la durée écoulée jusqu'au premier service | 3 demandes; moyenne 30,0; médiane 20,0; 2 « jusqu'à 30 jours », 1 « 31 à 90 jours » | Médiane, moyenne et tranches de la durée écoulée |
| CE-05 | Aucune cible déclarée | Lire l'indicateur des usagers en attente | Statut « A_FIXER », cible et écart vides | Aucune cible inventée : à fixer par l'établissement |
| CE-06 | Cible de 1 usager en attente pour l'établissement, 2 usagers en attente | Comparer à la cible | Statut « NON_ATTEINTE », écart « +1 » | L'écart se lit en texte, signé, pas seulement en couleur |
| CE-07 | Cible de 30 jours (médiane) pour l'établissement, médiane écoulée de 20 jours | Comparer à la cible | Statut « ATTEINTE », écart « -10.0 » | Une cible de durée porte sa statistique |
| CE-08 | Cible de 5 usagers valide du 2026-01-01, puis, déclarée plus tard, cible de 3 usagers valide du 2026-06-01 | Lire la cible en vigueur le 2026-05-31, puis le 2026-06-01 | 5, puis 3; la première reste à l'historique | Versionnée en ajout seul : une nouvelle version remplace sans effacer |
| CE-09 | — | Déclarer une cible négative | **Refus** : « Une cible est un nombre positif ou nul, à une décimale au plus. » | Valeur positive |
| CE-10 | — | Déclarer une cible de durée sur la statistique « NOMBRE » | **Refus** : « Cette statistique ne s'applique pas à cet indicateur. » | Statistique propre à l'indicateur |
| CE-11 | — | Déclarer une cible valide du 2026-06-01 au 2026-05-01 | **Refus** : « La fin de validité d'une cible ne précède pas son début. » | Période de validité ordonnée |
