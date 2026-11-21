# Cas d'essai — Lot E6 : points d'entrée de la réalisation des tâches (démarrage)

- **Exigence** : Devis 5.7 — « La SOLUTION permet d'ajouter une tâche ponctuelle, de préciser son
  échéance et d'en documenter la réalisation. »
- **Adresses essayées** : `POST /api/taches/{identifiant}/transitions/{transition}` (corps
  `{motif, realisation: {constat, dureeEnMinutes, realiseeLe}}`), `GET /api/taches/{identifiant}/historique`,
  `GET /api/taches` — aucune adresse nouvelle (ADR-0052).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/tache/realisation-des-taches.feature`.
- **Contexte** : un établissement neuf, une équipe dont l'intervenante est membre, une tâche ponctuelle
  à faire portée par cette équipe; PostgreSQL réel, à travers les filtres de sécurité.
- **Repères** : `{tache}` (la tâche), `{il-y-a-une-heure}` et `{dans-une-heure}` (date et heure au
  fuseau de l'établissement).

| Cas | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|
| CE-01 | L'intervenante lit la file | 200; « Terminer » annoncé avec `realisationExigee: true` | L'écran sait quand demander la note |
| CE-02 | L'intervenante termine sans corps | 422, « documentez sa réalisation » | L'achèvement se documente |
| CE-03 | L'intervenante termine avec constat, 20 minutes, il y a une heure | 204; l'historique rend constat, durée, fuseau | Note conservée et relue |
| CE-04 | L'intervenante termine avec une réalisation dans une heure | 422, « futur » | Pas de réalisation dans le futur |
| CE-05 | L'intervenante termine avec un constat de 2 001 caractères | 422, « 2000 » | Constat borné |
| CE-06 | L'intervenante démarre en joignant une note | 422, « n'achève pas » | Seul l'achèvement se documente |
| CE-07 | Le pilotage (sans permission de gérer) termine avec une note | 403 | Refus par défaut |
| CE-08 | Une intervenante d'un autre établissement termine avec une note | 404 | Cloisonnement par établissement |
