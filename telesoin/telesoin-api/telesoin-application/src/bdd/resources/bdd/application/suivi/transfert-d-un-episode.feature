# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-481-transfert-d-un-episode-entre-equipes.md
Fonctionnalité: Transférer un épisode de suivi à une autre équipe (US-481, FONC-P10)
  Le pilotage clinique fait passer le suivi d'un usager à une autre équipe active, motif à l'historique.

  Contexte:
    Étant donné un épisode de suivi tenu par l'équipe "Est"

  Scénario: CE-01 — le suivi passe à l'équipe Ouest
    Quand la coordonnatrice transfère le suivi à l'équipe "Ouest" pour "Déménagement"
    Alors le suivi est tenu par l'équipe "Ouest" et son historique dit "Déménagement"

  Scénario: CE-02 — sans motif, rien ne change
    Quand la coordonnatrice transfère le suivi à l'équipe "Ouest" pour " "
    Alors le transfert est refusé et le suivi est tenu par l'équipe "Est"

  Scénario: CE-03 — une équipe dissoute ne reçoit rien
    Quand la coordonnatrice transfère le suivi à l'équipe "Nord" pour "Déménagement"
    Alors le transfert est refusé et le suivi est tenu par l'équipe "Est"
