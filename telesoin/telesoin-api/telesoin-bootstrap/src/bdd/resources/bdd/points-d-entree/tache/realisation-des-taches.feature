# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-411-points-d-entree-de-la-realisation-des-taches.md
Fonctionnalité: Points d'entrée de la réalisation des tâches (Devis 5.7, ADR-0052)
  L'achèvement d'une tâche porte sa note de réalisation, inscrite dans la vraie base et relue à
  l'historique, sous les mêmes règles d'accès que l'écran.

  Contexte:
    Étant donné un établissement neuf où une tâche ponctuelle est confiée à l'équipe de l'intervenante

  Scénario: CE-01 — la file annonce la transition qui demande la note
    Quand l'intervenante appelle les tâches en GET "/api/taches"
    Alors les tâches répondent 200
    Et la réponse des tâches contient "\"code\":\"TERMINER\",\"libelle\":\"Terminer\",\"motifExige\":false,\"realisationExigee\":true"

  Scénario: CE-02 — l'achèvement sans note est refusé
    Quand l'intervenante appelle les tâches en POST "/api/taches/{tache}/transitions/TERMINER" avec "{}"
    Alors les tâches répondent 422
    Et la réponse des tâches contient "documentez sa réalisation"

  Scénario: CE-03 — la note est conservée et relue à l'historique
    Quand l'intervenante appelle les tâches en POST "/api/taches/{tache}/transitions/TERMINER" avec "{\"realisation\":{\"constat\":\"Usager joint, saturation stable\",\"dureeEnMinutes\":20,\"realiseeLe\":\"{il-y-a-une-heure}\"}}"
    Alors les tâches répondent 204
    Quand l'intervenante appelle les tâches en GET "/api/taches/{tache}/historique"
    Alors les tâches répondent 200
    Et la réponse des tâches contient "\"constat\":\"Usager joint, saturation stable\",\"dureeEnMinutes\":20,\"realiseeLe\":\"{il-y-a-une-heure}"
    Et la réponse des tâches contient "\"fuseau\":"

  Scénario: CE-04 — une réalisation à venir est refusée
    Quand l'intervenante appelle les tâches en POST "/api/taches/{tache}/transitions/TERMINER" avec "{\"realisation\":{\"constat\":\"Fait\",\"realiseeLe\":\"{dans-une-heure}\"}}"
    Alors les tâches répondent 422
    Et la réponse des tâches contient "futur"

  Scénario: CE-05 — le constat est borné
    Quand l'intervenante termine la tâche avec un constat de 2001 caractères
    Alors les tâches répondent 422
    Et la réponse des tâches contient "2000"

  Scénario: CE-06 — seul l'achèvement se documente
    Quand l'intervenante appelle les tâches en POST "/api/taches/{tache}/transitions/DEMARRER" avec "{\"realisation\":{\"constat\":\"Fait\"}}"
    Alors les tâches répondent 422
    Et la réponse des tâches contient "n'achève pas"

  Scénario: CE-07 — le pilotage ne fait pas avancer une tâche
    Quand le pilotage appelle les tâches en POST "/api/taches/{tache}/transitions/TERMINER" avec "{\"realisation\":{\"constat\":\"Fait\"}}"
    Alors les tâches répondent 403

  Scénario: CE-08 — un autre établissement ne voit pas la tâche
    Quand une intervenante d'un autre établissement appelle les tâches en POST "/api/taches/{tache}/transitions/TERMINER" avec "{\"realisation\":{\"constat\":\"Fait\"}}"
    Alors les tâches répondent 404
