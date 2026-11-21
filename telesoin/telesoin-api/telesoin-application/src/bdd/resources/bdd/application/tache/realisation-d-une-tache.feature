# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-411-documenter-la-realisation-d-une-tache.md
Fonctionnalité: Documenter la réalisation d'une tâche (Devis 5.7, ADR-0052)
  L'achèvement d'une tâche porte sa note de réalisation, dont l'heure se lit au fuseau de
  l'établissement; le cloisonnement par établissement et par équipe s'applique.

  Contexte:
    Étant donné un usager suivi par une équipe, à la Capitale-Nationale, le "2027-11-15" à 7 h, heure de Toronto
    Et une tâche ponctuelle "Rappeler pour la saturation" ouverte par une intervenante de l'équipe, à échéance le "2027-11-16"

  Scénario: CE-01 — la tâche ponctuelle garde son échéance et annonce la note de réalisation
    Alors la tâche de la file est "À faire", à échéance le "2027-11-16"
    Et la transition "TERMINER" demande une note de réalisation, "DEMARRER" non

  Scénario: CE-02 — l'heure de réalisation se lit au fuseau de l'établissement
    Quand l'intervenante termine la tâche avec le constat "Pansement refait", 25 minutes, réalisée à "06:30"
    Alors la tâche de la file est "Faite"
    Et l'historique rend le constat "Pansement refait", 25 minutes, réalisée le "2027-11-15T06:30" au fuseau "America/Toronto"

  Scénario: CE-03 — une réalisation à venir est refusée
    Quand l'intervenante termine la tâche avec le constat "Fait", 10 minutes, réalisée à "08:00"
    Alors la réalisation est refusée : "futur"
    Et la tâche de la file est "À faire"

  Scénario: CE-04 — un achèvement sans note est refusé
    Quand l'intervenante termine la tâche sans note de réalisation
    Alors la réalisation est refusée : "documentez sa réalisation"
    Et la tâche de la file est "À faire"

  Scénario: CE-05 — la tâche d'un autre établissement est introuvable
    Quand une intervenante d'un autre établissement termine la tâche avec une note
    Alors la tâche est introuvable pour elle
    Et la tâche de la file est "À faire"

  Scénario: CE-06 — hors de l'équipe porteuse, la réalisation est refusée
    Quand une intervenante hors de l'équipe termine la tâche avec une note
    Alors l'accès lui est refusé
    Et la tâche de la file est "À faire"
