# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-411-documenter-la-realisation-d-une-tache.md
Fonctionnalité: Documenter la réalisation d'une tâche ponctuelle (Devis 5.7, ADR-0052)
  Une tâche ponctuelle a son échéance; la transition qui l'achève porte une note de réalisation :
  constat, durée réelle si elle a été notée, moment de la réalisation et auteur.

  Contexte:
    Étant donné une tâche ponctuelle "Rappeler pour la saturation" à échéance demain, ouverte par "inf.tremblay"

  Scénario: CE-01 — la tâche ponctuelle est unique et porte son échéance
    Alors la tâche ponctuelle est "À faire" avec son échéance
    Et son historique ne compte que son ouverture

  Scénario: CE-02 — l'achèvement porte la note de réalisation
    Quand "inf.lavoie" termine la tâche ponctuelle avec le constat "Usager joint, saturation stable", 20 minutes, réalisée il y a 3 heures
    Alors la tâche ponctuelle est "Faite"
    Et la ligne d'achèvement porte le constat "Usager joint, saturation stable", 20 minutes, réalisée il y a 3 heures, par "inf.lavoie"

  Scénario: CE-03 — un achèvement sans note est refusé
    Quand "inf.lavoie" termine la tâche ponctuelle sans note de réalisation
    Alors le geste sur la tâche ponctuelle est refusé : "documentez sa réalisation"
    Et la tâche ponctuelle est "À faire"

  Scénario: CE-04 — une réalisation datée dans le futur est refusée
    Quand "inf.lavoie" termine la tâche ponctuelle avec le constat "Fait", 10 minutes, réalisée dans 1 heure
    Alors le geste sur la tâche ponctuelle est refusé : "futur"
    Et la tâche ponctuelle est "À faire"

  Scénario: CE-05 — le constat est obligatoire et la durée bornée
    Quand une note de réalisation est rédigée avec le constat "  " et 15 minutes
    Alors le geste sur la tâche ponctuelle est refusé : "constat"
    Quand une note de réalisation est rédigée avec le constat "Fait" et 0 minutes
    Alors le geste sur la tâche ponctuelle est refusé : "1 à 1440"
    Quand une note de réalisation est rédigée avec le constat "Fait" et 1441 minutes
    Alors le geste sur la tâche ponctuelle est refusé : "1 à 1440"

  Scénario: CE-06 — seul l'achèvement se documente
    Quand "inf.lavoie" démarre la tâche ponctuelle en joignant une note de réalisation
    Alors le geste sur la tâche ponctuelle est refusé : "n'achève pas"
    Et la tâche ponctuelle est "À faire"

  Scénario: CE-07 — la durée est facultative
    Quand "inf.lavoie" termine la tâche ponctuelle avec le constat "Pansement refait", sans durée, réalisée il y a 1 heure
    Alors la tâche ponctuelle est "Faite"
    Et la ligne d'achèvement ne note aucune durée
