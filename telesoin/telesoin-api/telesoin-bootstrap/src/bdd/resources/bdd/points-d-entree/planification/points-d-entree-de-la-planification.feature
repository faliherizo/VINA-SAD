# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-405-points-d-entree-de-la-planification.md
Fonctionnalité: Points d'entrée de la planification et de l'agenda (Devis 5.2, 5.3, 5.8, US-405)
  L'API planifie, assigne sous contrôle des conflits et rend l'agenda dans la vraie base, sous les mêmes
  règles d'accès que l'écran : refus par défaut et cloisonnement entre établissements.

  Contexte:
    Étant donné un établissement neuf avec l'équipe de soutien à domicile pour la planification

  Scénario: CE-01 — le pilotage planifie une rencontre
    Quand le pilotage planifie une rencontre pour l'équipe
    Alors la planification répond 201
    Et la réponse de la planification contient "Rencontre interprofessionnelle"

  Scénario: CE-02 — un premier jour illisible
    Quand le pilotage planifie une rencontre au premier jour illisible
    Alors la planification répond 400

  Scénario: CE-03 — l'intervenante ne planifie pas
    Quand l'intervenante planifie une rencontre pour l'équipe
    Alors la planification répond 403

  Scénario: CE-04 — une équipe inconnue
    Quand le pilotage planifie une rencontre pour une équipe inconnue
    Alors la planification répond 404

  Scénario: CE-05 — sans fenêtre horaire
    Quand le pilotage planifie une rencontre sans fenêtre horaire
    Alors la planification répond 422

  Scénario: CE-06 — l'intervenante lit son agenda
    Étant donné une rencontre planifiée pour l'équipe
    Et l'occurrence est assignée à l'intervenante
    Quand l'intervenante appelle GET "/api/planification/agenda?vue=SEMAINE&jour={jour}"
    Alors la planification répond 200
    Et la réponse de la planification contient "Rencontre interprofessionnelle"

  Scénario: CE-07 — un jour illisible
    Quand l'intervenante appelle GET "/api/planification/agenda?jour=pas-une-date"
    Alors la planification répond 400

  Scénario: CE-08 — l'inscription n'a pas d'agenda
    Quand l'inscription appelle GET "/api/planification/agenda"
    Alors la planification répond 403

  Scénario: CE-09 — l'agenda d'un intervenant inconnu
    Quand le pilotage appelle GET "/api/planification/agenda?intervenant=inconnu"
    Alors la planification répond 404

  Scénario: CE-10 — les équipes visibles
    Quand le pilotage appelle GET "/api/planification/equipes"
    Alors la planification répond 200
    Et la réponse de la planification contient "essai.inf.b"

  Scénario: CE-11 — la vue d'équipe est réservée
    Quand l'intervenante appelle GET "/api/planification/equipes"
    Alors la planification répond 403

  Scénario: CE-12 — l'agenda de l'équipe
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle GET "/api/planification/equipes/{equipe}/agenda?vue=JOUR&jour={jour}"
    Alors la planification répond 200
    Et la réponse de la planification contient "Rencontre interprofessionnelle"

  Scénario: CE-13 — un identifiant d'équipe illisible
    Quand le pilotage appelle GET "/api/planification/equipes/pas-un-identifiant/agenda"
    Alors la planification répond 400

  Scénario: CE-14 — l'intervenante ne lit pas l'agenda d'équipe
    Quand l'intervenante appelle GET "/api/planification/equipes/{equipe}/agenda"
    Alors la planification répond 403

  Scénario: CE-15 — l'agenda d'équipe d'un autre établissement
    Quand le pilotage d'un autre établissement appelle GET "/api/planification/equipes/{equipe}/agenda"
    Alors la planification répond 404

  Scénario: CE-16 — une assignation dont l'avertissement est accepté
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/assignation" avec '{"intervenants":["essai.inf.b"],"toutesLesOccurrencesAVenir":false,"motifDAcceptation":"Seule disponible"}'
    Alors la planification répond 200
    Et la réponse de la planification contient "INDISPONIBILITE"

  Scénario: CE-17 — un corps d'assignation illisible
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/assignation" avec '{"intervenants":'
    Alors la planification répond 400

  Scénario: CE-18 — l'intervenante n'assigne pas
    Étant donné une rencontre planifiée pour l'équipe
    Quand l'intervenante appelle POST "/api/planification/occurrences/{occurrence}/assignation" avec '{"intervenants":["essai.inf.b"]}'
    Alors la planification répond 403

  Scénario: CE-19 — une occurrence inconnue
    Quand le pilotage appelle POST "/api/planification/occurrences/{inconnue}/assignation" avec '{"intervenants":["essai.inf.b"]}'
    Alors la planification répond 404

  Scénario: CE-20 — un avertissement attend son motif
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/assignation" avec '{"intervenants":["essai.inf.b"]}'
    Alors la planification répond 409
    Et la réponse de la planification contient "INDISPONIBILITE"

  Scénario: CE-21 — une compétence manquante bloque
    Étant donné une rencontre planifiée pour l'équipe qui requiert le permis de conduire
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/assignation" avec '{"intervenants":["essai.inf.b"],"motifDAcceptation":"Urgence"}'
    Alors la planification répond 422
    Et la réponse de la planification contient "COMPETENCE_MANQUANTE"

  Scénario: CE-22 — une occurrence déplacée
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/deplacement" avec '{"debut":"{lendemain}T10:00"}'
    Alors la planification répond 200
    Et la réponse de la planification contient "DEPLACEE"

  Scénario: CE-23 — un début illisible
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/deplacement" avec '{"debut":"demain"}'
    Alors la planification répond 400

  Scénario: CE-24 — l'intervenante ne déplace pas
    Étant donné une rencontre planifiée pour l'équipe
    Quand l'intervenante appelle POST "/api/planification/occurrences/{occurrence}/deplacement" avec '{"debut":"{lendemain}T10:00"}'
    Alors la planification répond 403

  Scénario: CE-25 — le déplacement d'une occurrence inconnue
    Quand le pilotage appelle POST "/api/planification/occurrences/{inconnue}/deplacement" avec '{"debut":"{lendemain}T10:00"}'
    Alors la planification répond 404

  Scénario: CE-26 — une occurrence annulée avec son motif
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/annulation" avec '{"motif":"Reportée"}'
    Alors la planification répond 200
    Et la réponse de la planification contient "ANNULEE"

  Scénario: CE-27 — un corps d'annulation illisible
    Étant donné une rencontre planifiée pour l'équipe
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/annulation" avec '{"motif":'
    Alors la planification répond 400

  Scénario: CE-28 — l'intervenante n'annule pas
    Étant donné une rencontre planifiée pour l'équipe
    Quand l'intervenante appelle POST "/api/planification/occurrences/{occurrence}/annulation" avec '{"motif":"Reportée"}'
    Alors la planification répond 403

  Scénario: CE-29 — l'annulation d'une occurrence inconnue
    Quand le pilotage appelle POST "/api/planification/occurrences/{inconnue}/annulation" avec '{"motif":"Reportée"}'
    Alors la planification répond 404

  Scénario: CE-30 — une seule annulation
    Étant donné une rencontre planifiée pour l'équipe
    Et l'occurrence a été annulée
    Quand le pilotage appelle POST "/api/planification/occurrences/{occurrence}/annulation" avec '{"motif":"Encore"}'
    Alors la planification répond 422

  Scénario: CE-31 — les compétences d'un intervenant
    Quand le pilotage appelle GET "/api/planification/intervenants/essai.inf.b/competences"
    Alors la planification répond 200

  Scénario: CE-32 — l'intervenante ne lit pas les compétences
    Quand l'intervenante appelle GET "/api/planification/intervenants/essai.inf.b/competences"
    Alors la planification répond 403

  Scénario: CE-33 — un intervenant inconnu
    Quand le pilotage appelle GET "/api/planification/intervenants/inconnu/competences"
    Alors la planification répond 404

  Scénario: CE-34 — le permis de conduire reconnu
    Quand le pilotage appelle POST "/api/planification/intervenants/essai.inf.b/competences" avec '{"competence":"{permis}"}'
    Alors la planification répond 201
    Et la réponse de la planification contient "PERMIS_DE_CONDUIRE"

  Scénario: CE-35 — une compétence illisible
    Quand le pilotage appelle POST "/api/planification/intervenants/essai.inf.b/competences" avec '{"competence":"pas-un-identifiant"}'
    Alors la planification répond 400

  Scénario: CE-36 — l'intervenante ne reconnaît pas de compétence
    Quand l'intervenante appelle POST "/api/planification/intervenants/essai.inf.b/competences" avec '{"competence":"{permis}"}'
    Alors la planification répond 403

  Scénario: CE-37 — la compétence d'un intervenant inconnu
    Quand le pilotage appelle POST "/api/planification/intervenants/inconnu/competences" avec '{"competence":"{permis}"}'
    Alors la planification répond 404

  Scénario: CE-38 — le permis retiré
    Étant donné le permis de conduire reconnu à "essai.inf.b"
    Quand le pilotage appelle DELETE "/api/planification/intervenants/essai.inf.b/competences/{permis}"
    Alors la planification répond 200
    Et la réponse de la planification ne contient pas "PERMIS_DE_CONDUIRE"

  Scénario: CE-39 — l'intervenante ne retire pas de compétence
    Étant donné le permis de conduire reconnu à "essai.inf.b"
    Quand l'intervenante appelle DELETE "/api/planification/intervenants/essai.inf.b/competences/{permis}"
    Alors la planification répond 403

  Scénario: CE-40 — une compétence non détenue
    Quand le pilotage appelle DELETE "/api/planification/intervenants/essai.inf.b/competences/{permis}"
    Alors la planification répond 404
