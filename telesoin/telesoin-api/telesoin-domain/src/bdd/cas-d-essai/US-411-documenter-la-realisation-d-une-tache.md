# Cas d'essai — Lot E6 : documenter la réalisation d'une tâche ponctuelle (domaine)

- **Exigence** : Devis 5.7 — « La SOLUTION permet d'ajouter une tâche ponctuelle, de préciser son
  échéance et d'en documenter la réalisation. »
- **Objet essayé** : `Tache`, `NoteDeRealisation`, `TransitionDeTache` (ADR-0052, complète ADR-0011).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/tache/realisation-d-une-tache.feature`.
- **Cycle** : le cycle par défaut des tâches (À faire → En cours → Faite; Annulée), « Terminer »
  menant à la nature « Faite ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Tâche ponctuelle ouverte, échéance le lendemain | Lire la tâche | À faire, échéance retenue, une seule ligne d'historique (ouverture) | La tâche ponctuelle existe : unique, avec échéance |
| CE-02 | Tâche à faire | Terminer avec un constat, 20 minutes, réalisée il y a 3 heures | Faite; la ligne d'achèvement porte le constat, la durée, le moment et l'auteur | La note accompagne l'achèvement |
| CE-03 | Tâche à faire | Terminer sans note | Refusé; la tâche reste à faire | Une tâche achevée documente sa réalisation |
| CE-04 | Tâche à faire | Terminer avec une réalisation datée dans une heure | Refusé; la tâche reste à faire | Pas de réalisation dans le futur |
| CE-05 | — | Rédiger une note au constat vide, puis à 0 minute, puis à 1 441 minutes | Trois refus | Constat obligatoire, durée de 1 à 1 440 minutes |
| CE-06 | Tâche à faire | Démarrer en joignant une note | Refusé; la tâche reste à faire | Seul l'achèvement se documente |
| CE-07 | Tâche à faire | Terminer avec un constat sans durée | Faite; aucune durée notée | La durée est facultative |
