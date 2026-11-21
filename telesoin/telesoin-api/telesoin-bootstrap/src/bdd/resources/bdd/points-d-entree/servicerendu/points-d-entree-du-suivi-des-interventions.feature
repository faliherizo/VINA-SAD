# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-411-points-d-entree-du-suivi-des-interventions.md
Fonctionnalité: Point d'entrée du suivi des interventions (Devis 5.6, US-411, lot E5)
  L'API suit les interventions d'une équipe dans la vraie base, chacune dans son état dérivé, sous les mêmes
  règles d'accès que l'écran : refus par défaut, portée d'équipe et cloisonnement entre établissements.

  Contexte:
    Étant donné un établissement neuf où la visite d'hier est assignée à l'intervenante

  Scénario: CE-01 — le pilotage suit la visite planifiée
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?equipe={equipe}&du={hier}&au={hier}"
    Alors les services rendus répondent 200
    Et la réponse des services rendus contient "\"libelleEtat\":\"Planifiée\""
    Et la réponse des services rendus contient "\"decompte\""

  Scénario: CE-02 — confirmée, la visite est réalisée
    Étant donné la visite d'hier confirmée réalisée par l'intervenante
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?equipe={equipe}&du={hier}&au={hier}"
    Alors les services rendus répondent 200
    Et la réponse des services rendus contient "\"libelleEtat\":\"Réalisée\""

  Scénario: CE-03 — un état inconnu
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?equipe={equipe}&etat=PAS_UN_ETAT"
    Alors les services rendus répondent 422

  Scénario: CE-04 — une équipe inconnue
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?equipe={inconnue}"
    Alors les services rendus répondent 404

  Scénario: CE-05 — une équipe mal nommée
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?equipe=pas-un-identifiant"
    Alors les services rendus répondent 400

  Scénario: CE-06 — l'intervenante ne suit pas l'équipe
    Quand l'intervenante appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions"
    Alors les services rendus répondent 403

  Scénario: CE-07 — un autre établissement ne voit rien
    Quand le pilotage d'un autre établissement appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?equipe={equipe}"
    Alors les services rendus répondent 404

  Scénario: CE-08 — la période est bornée
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/suivi-des-interventions?du={hier}&au=2099-12-31"
    Alors les services rendus répondent 422
