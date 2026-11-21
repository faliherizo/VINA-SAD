# Cas d'essai — Lot E6 : documenter la réalisation d'une tâche (application)

- **Exigence** : Devis 5.7 — « La SOLUTION permet d'ajouter une tâche ponctuelle, de préciser son
  échéance et d'en documenter la réalisation. »
- **Objet essayé** : `GererLesTaches` (ouverture, transition avec réalisation, historique), sur doubles
  en mémoire (ADR-0052).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/tache/realisation-d-une-tache.feature`.
- **Contexte** : établissement de la Capitale-Nationale au fuseau `America/Toronto`; il est 7 h
  (12 h UTC) le 15 novembre 2027; l'usager a un suivi ouvert, porté par une équipe.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Intervenante de l'équipe | Ouvrir une tâche ponctuelle à échéance le 16 | Tâche à faire, échéance gardée; « Terminer » annoncé comme demandant la note | Tâche ponctuelle avec échéance; l'écran sait quand demander la note |
| CE-02 | Tâche ouverte | Terminer avec constat, 25 minutes, réalisée à 6 h 30 | Faite; l'historique rend le constat, 25 minutes, 6 h 30 au fuseau de l'établissement, l'auteur | Heure lue au fuseau de l'établissement, rendue telle quelle |
| CE-03 | Tâche ouverte | Terminer avec une réalisation à 8 h | Refusé (futur); la tâche reste à faire | Pas de réalisation dans le futur, à l'heure de l'établissement |
| CE-04 | Tâche ouverte | Terminer sans note | Refusé; la tâche reste à faire | L'achèvement se documente |
| CE-05 | Tâche ouverte | Une intervenante d'un autre établissement la termine | Introuvable | Cloisonnement par établissement |
| CE-06 | Tâche ouverte | Une intervenante hors de l'équipe porteuse la termine | Refusé | Portée d'équipe |
