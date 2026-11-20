# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-422-points-d-entree-des-services-rendus.md
Fonctionnalité: Points d'entrée des services rendus (Devis 7.1 à 7.6, 2.3, US-422)
  L'API confirme, corrige, fait approuver et rapproche les services rendus dans la vraie base, sous les
  mêmes règles d'accès que l'écran : refus par défaut et cloisonnement entre établissements.

  Contexte:
    Étant donné un établissement neuf où la visite d'hier est assignée à l'intervenante

  Scénario: CE-01 — l'intervenante assignée lit l'occurrence
    Quand l'intervenante appelle les services rendus en GET "/api/services-rendus/occurrences/{occurrence}"
    Alors les services rendus répondent 200
    Et la réponse des services rendus contient "PAR_L_INTERVENANT"

  Scénario: CE-02 — une occurrence mal nommée est introuvable
    Quand l'intervenante appelle les services rendus en GET "/api/services-rendus/occurrences/pas-un-identifiant"
    Alors les services rendus répondent 404

  Scénario: CE-03 — l'inscription ne lit pas les services rendus
    Quand l'inscription appelle les services rendus en GET "/api/services-rendus/occurrences/{occurrence}"
    Alors les services rendus répondent 403

  Scénario: CE-04 — un autre établissement ne voit rien
    Quand le pilotage d'un autre établissement appelle les services rendus en GET "/api/services-rendus/occurrences/{occurrence}"
    Alors les services rendus répondent 404

  Scénario: CE-05 — l'intervenante confirme la visite réalisée
    Quand l'intervenante appelle les services rendus en POST "/api/services-rendus/occurrences/{occurrence}" avec "{\"mode\":\"PAR_L_INTERVENANT\",\"statut\":\"{realise}\",\"debut\":\"{hier}T09:00\",\"fin\":\"{hier}T09:50\"}"
    Alors les services rendus répondent 201

  Scénario: CE-06 — un corps illisible
    Quand l'intervenante appelle les services rendus en POST "/api/services-rendus/occurrences/{occurrence}" avec "{pas du json"
    Alors les services rendus répondent 400

  Scénario: CE-07 — un service non réalisé sans motif
    Quand l'intervenante appelle les services rendus en POST "/api/services-rendus/occurrences/{occurrence}" avec "{\"mode\":\"PAR_L_INTERVENANT\",\"statut\":\"{non-realise}\"}"
    Alors les services rendus répondent 422

  Scénario: CE-08 à CE-12 — corriger, puis faire approuver par le pilotage
    Étant donné la visite d'hier confirmée réalisée par l'intervenante
    Quand l'intervenante appelle les services rendus en POST "/api/services-rendus/{service}/corrections" avec "{\"motif\":\"Usager absent\",\"constat\":{\"mode\":\"PAR_L_INTERVENANT\",\"statut\":\"{non-realise}\",\"motif\":\"{absent}\"}}"
    Alors les services rendus répondent 201
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/corrections"
    Alors les services rendus répondent 200
    Et la réponse des services rendus contient "Usager absent"
    Quand l'intervenante appelle les services rendus en GET "/api/services-rendus/corrections"
    Alors les services rendus répondent 403
    Quand l'intervenante appelle les services rendus en POST "/api/services-rendus/{service}/corrections/2/decision" avec "{\"approuver\":true}"
    Alors les services rendus répondent 403
    Quand le pilotage appelle les services rendus en POST "/api/services-rendus/{service}/corrections/2/decision" avec "{\"approuver\":true}"
    Alors les services rendus répondent 200
    Et la réponse des services rendus contient "EN_VIGUEUR"

  Scénario: CE-13 — la file des écarts de l'équipe
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/ecarts?du={hier}&au={hier}&equipe={equipe}"
    Alors les services rendus répondent 200
    Et la réponse des services rendus contient "NON_CONFIRME"

  Scénario: CE-14 — une équipe inconnue
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/ecarts?du={hier}&au={hier}&equipe={inconnue}"
    Alors les services rendus répondent 404

  Scénario: CE-15 — une période inversée
    Quand le pilotage appelle les services rendus en GET "/api/services-rendus/ecarts?du=2027-01-10&au=2027-01-01"
    Alors les services rendus répondent 422

  Scénario: CE-16 — l'intervenante ne lit pas la file des écarts
    Quand l'intervenante appelle les services rendus en GET "/api/services-rendus/ecarts"
    Alors les services rendus répondent 403
