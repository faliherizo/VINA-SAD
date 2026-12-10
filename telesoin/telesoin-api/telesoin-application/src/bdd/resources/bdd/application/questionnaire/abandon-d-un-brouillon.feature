# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-608-abandon-d-un-brouillon-de-questionnaire.md
Fonctionnalité: Abandonner le brouillon d'un questionnaire jamais publié (US-608)
  Un essai ou un faux départ s'efface; un questionnaire déjà publié se retire par sa version, jamais en effaçant.

  Scénario: CE-01 — un brouillon jamais publié s'abandonne
    Étant donné le brouillon de questionnaire "ESSAI-1"
    Quand le pilotage abandonne le brouillon "ESSAI-1"
    Alors la liste des questionnaires ne contient pas "ESSAI-1"
    Et le code "ESSAI-1" peut servir à un nouveau brouillon

  Scénario: CE-02 — le brouillon d'un questionnaire publié ne s'abandonne pas
    Étant donné le questionnaire "MPOC-J" publié en version 1
    Quand le pilotage abandonne le brouillon "MPOC-J"
    Alors l'abandon est refusé parce qu'une version est publiée
    Et la liste des questionnaires contient "MPOC-J"

  Scénario: CE-03 — seul qui configure les questionnaires abandonne un brouillon
    Étant donné le brouillon de questionnaire "ESSAI-1"
    Quand une intervenante abandonne le brouillon "ESSAI-1"
    Alors l'abandon est refusé faute de droit
    Et la liste des questionnaires contient "ESSAI-1"
