# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-411-suivi-des-interventions.md
Fonctionnalité: Suivi des interventions (Devis 5.6, 3.5, US-411, lot E5)
  L'état d'une intervention se dérive de son occurrence planifiée, de ses participants et du dernier constat en
  vigueur de son service rendu : rien ne le saisit. Le suivi en fait le décompte par état et se filtre par
  intervenant et par état.

  Scénario: CE-01 — prévue et assignée : planifiée
    Étant donné une intervention suivie "PREVUE" assignée à "inf.a" sans constat
    Alors son état est "PLANIFIEE"

  Scénario: CE-02 — prévue sans participant : non assignée
    Étant donné une intervention suivie "PREVUE" assignée à "" sans constat
    Alors son état est "NON_ASSIGNEE"

  Scénario: CE-03 — le constat fait l'état
    Étant donné une intervention suivie "PREVUE" assignée à "inf.a" constatée "PARTIELLEMENT_REALISE"
    Alors son état est "PARTIELLEMENT_REALISEE"

  Scénario: CE-04 — ce qui a été constaté prime sur la planification
    Étant donné une intervention suivie "ANNULEE" assignée à "inf.a" constatée "REFUSE"
    Alors son état est "REFUSEE"

  Scénario: CE-05 — annulée sans constat
    Étant donné une intervention suivie "ANNULEE" assignée à "inf.a" sans constat
    Alors son état est "ANNULEE"

  Scénario: CE-06 — une suspension n'est pas un défaut d'assignation
    Étant donné une intervention suivie "SUSPENDUE" assignée à "" sans constat
    Alors son état est "SUSPENDUE"

  Scénario: CE-07 — reportée au constat
    Étant donné une intervention suivie "PREVUE" assignée à "inf.a" constatée "REPORTE"
    Alors son état est "REPORTEE"

  Scénario: CE-08 à CE-10 — décompte par état, filtres par intervenant et par état
    Étant donné une intervention suivie "PREVUE" assignée à "inf.a" sans constat
    Et une intervention suivie "PREVUE" assignée à "" sans constat
    Et une intervention suivie "PREVUE" assignée à "inf.a,inf.b" constatée "REALISE"
    Et une intervention suivie "PREVUE" assignée à "inf.b" constatée "REFUSE"
    Et une intervention suivie "ANNULEE" assignée à "inf.c" sans constat
    Quand le suivi décompte les interventions
    Alors le décompte liste les 10 états
    Et le décompte compte 1 "PLANIFIEE", 1 "NON_ASSIGNEE", 1 "REALISEE", 1 "REFUSEE", 1 "ANNULEE" et 0 "REPORTEE"
    Et le suivi de "inf.b" compte 2 interventions
    Et le suivi des interventions "NON_ASSIGNEE" compte 1 intervention sans participant

  Scénario: CE-11 — une consigne signalée dit sa catégorie et son texte
    Quand on signale une consigne "Risque au domicile" sans texte
    Alors le signalement est refusé avec le message "catégorie et son texte"
