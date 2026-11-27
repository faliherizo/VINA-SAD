# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-537-gabarits-de-plan-de-bout-en-bout.md
@US-537
Fonctionnalité: Gabarits de plan, de bout en bout (Devis 4.2, point ambigu 4.2, US-537, ADR-0142)
  L'organisme importe un gabarit de départ du dépôt, le relit, l'active pour un type de plan; les plans de ce type
  s'ouvrent et se vérifient selon ses rubriques, dans la vraie base. Rien n'est semé.

  Contexte:
    Étant donné un établissement neuf pour les gabarits de plan

  Scénario: CE-01 — rien n'est semé
    Quand le pilotage lit les gabarits de plan
    Alors le gabarit répond 200
    Et aucune version de gabarit n'existe
    Et le PTI ne suit aucun gabarit

  Scénario: CE-02 — le gabarit de départ s'aperçoit puis s'importe, à confirmer
    Quand le pilotage demande l'aperçu du gabarit de départ "pti-oiiq.json"
    Alors le gabarit répond 200
    Et aucune version de gabarit n'existe
    Quand le pilotage importe le gabarit de départ "pti-oiiq.json"
    Alors le gabarit répond 201
    Et la version 1 de "pti-oiiq" est marquée à confirmer par l'organisme

  Scénario: CE-03 — un PTI s'ouvre selon le gabarit activé
    Étant donné le gabarit de départ "pti-oiiq.json" importé
    Quand le pilotage active "pti-oiiq" version 1 pour le PTI
    Alors le gabarit répond 200
    Quand l'intervenante ouvre un PTI avec le constat "Plaie de pression au talon"
    Alors le gabarit répond 201
    Et le plan relu suit "pti-oiiq" version 1, avec le constat 1

  Scénario: CE-04 — un PTI sans constat est refusé
    Étant donné le gabarit de départ "pti-oiiq.json" importé
    Et le pilotage active "pti-oiiq" version 1 pour le PTI
    Quand l'intervenante ouvre un PTI avec la seule directive "Pesée quotidienne"
    Alors le gabarit répond 422
    Et le refus du gabarit dit « Constats de l'évaluation » est obligatoire

  Scénario: CE-05 — un fichier d'un autre format est refusé à la frontière
    Quand le pilotage importe un fichier au format "autre/2"
    Alors le gabarit répond 400

  Scénario: CE-06 — une intervenante n'administre pas les gabarits
    Quand l'intervenante lit les gabarits de plan
    Alors le gabarit répond 403

  Scénario: CE-07 — une version jamais importée ne s'active pas
    Quand le pilotage active "pti-oiiq" version 3 pour le PTI
    Alors le gabarit répond 404
