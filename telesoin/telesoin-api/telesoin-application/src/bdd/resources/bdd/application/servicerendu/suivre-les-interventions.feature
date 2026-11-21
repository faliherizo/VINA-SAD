# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-411-suivre-les-interventions.md
Fonctionnalité: Suivre les interventions d'une équipe (Devis 5.6, 3.5, US-411, lot E5)
  Le pilotage suit les interventions de son équipe sur une période bornée : chacune avec son état dérivé en
  toutes lettres, son usager et ses consignes de sécurité en vigueur, et le décompte par état.

  Contexte:
    Étant donné l'équipe SAD dont hier une visite de Louise réalisée par "inf.a", une visite refusée par "inf.b", une coordination sans participant et une visite annulée de "inf.b"
    Et Louise a la consigne "Risque au domicile" : "Chien à attacher"

  Scénario: CE-01 — chaque état se suit et se compte
    Quand le pilotage suit l'équipe SAD
    Alors le suivi montre les états "Réalisée, Refusée, Non assignée, Annulée"
    Et le décompte du suivi compte 1 "REALISEE", 1 "REFUSEE", 1 "NON_ASSIGNEE", 1 "ANNULEE" et 0 "REPORTEE"

  Scénario: CE-02 — les consignes en vigueur sont mises en évidence
    Quand le pilotage suit l'équipe SAD
    Alors l'intervention "Réalisée" signale la consigne "Risque au domicile" : "Chien à attacher"

  Scénario: CE-03 — filtre par état
    Quand le pilotage suit l'équipe SAD dans l'état "NON_ASSIGNEE"
    Alors le suivi montre les états "Non assignée"

  Scénario: CE-04 — filtre par intervenant
    Quand le pilotage suit l'équipe SAD pour "inf.b"
    Alors le suivi montre les états "Refusée, Annulée"

  Scénario: CE-05 — le suivi est une vue de pilotage
    Quand "inf.a" ouvre le suivi des interventions
    Alors le suivi lui est refusé

  Scénario: CE-06 — la période est bornée
    Quand le pilotage suit l'équipe SAD sur 93 jours
    Alors le suivi est refusé avec le message "92 jours au plus"
