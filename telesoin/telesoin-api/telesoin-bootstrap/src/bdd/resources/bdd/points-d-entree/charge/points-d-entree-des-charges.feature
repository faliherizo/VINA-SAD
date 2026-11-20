# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-413-points-d-entree-des-charges.md
Fonctionnalité: Points d'entrée des charges de travail et de cas (Devis 5.9, 5.10, US-413)
  L'API calcule la charge de travail, attribue les usagers aux intervenants et en garde l'historique dans la
  vraie base, sous les mêmes règles d'accès que l'écran : refus par défaut et cloisonnement entre
  établissements.

  Contexte:
    Étant donné un établissement neuf où Louise peut être confiée à l'intervenante de l'équipe

  Scénario: CE-01 — le pilotage lit la charge de travail de l'équipe
    Quand le pilotage appelle les charges en GET "/api/charges/travail?equipe={equipe}"
    Alors les charges répondent 200
    Et la réponse des charges contient "essai.role_ts_intervenant"

  Scénario: CE-02 — une équipe mal nommée
    Quand le pilotage appelle les charges en GET "/api/charges/travail?equipe=pas-un-identifiant"
    Alors les charges répondent 400

  Scénario: CE-03 — l'intervenante ne lit pas la charge de travail
    Quand l'intervenante appelle les charges en GET "/api/charges/travail"
    Alors les charges répondent 403

  Scénario: CE-04 — une équipe inconnue
    Quand le pilotage appelle les charges en GET "/api/charges/travail?equipe={inconnu}"
    Alors les charges répondent 404

  Scénario: CE-05 — une période inversée
    Quand le pilotage appelle les charges en GET "/api/charges/travail?du=2027-01-10&au=2027-01-01"
    Alors les charges répondent 422

  Scénario: CE-06 — le pilotage lit la charge de cas
    Quand le pilotage appelle les charges en GET "/api/charges/cas"
    Alors les charges répondent 200
    Et la réponse des charges contient "parTerritoire"

  Scénario: CE-07 — l'intervenante ne lit pas la charge de cas
    Quand l'intervenante appelle les charges en GET "/api/charges/cas"
    Alors les charges répondent 403

  Scénario: CE-08 — le pilotage attribue Louise à l'intervenante comme pivot
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions" avec "{\"usager\":\"{usager}\",\"intervenant\":\"essai.role_ts_intervenant\",\"role\":\"{pivot}\"}"
    Alors les charges répondent 201
    Et la réponse des charges contient "\"active\":true"

  Scénario: CE-09 — un corps illisible
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions" avec "{pas du json"
    Alors les charges répondent 400

  Scénario: CE-10 — l'intervenante n'attribue pas
    Quand l'intervenante appelle les charges en POST "/api/charges/cas/attributions" avec "{\"usager\":\"{usager}\",\"intervenant\":\"essai.role_ts_intervenant\",\"role\":\"{pivot}\"}"
    Alors les charges répondent 403

  Scénario: CE-11 — un usager inconnu
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions" avec "{\"usager\":\"{inconnu}\",\"intervenant\":\"essai.role_ts_intervenant\",\"role\":\"{pivot}\"}"
    Alors les charges répondent 404

  Scénario: CE-12 à CE-17 — un second pivot est refusé; l'historique se lit; la fin se motive
    Étant donné Louise attribuée à l'intervenante comme pivot
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions" avec "{\"usager\":\"{usager}\",\"intervenant\":\"essai.role_ts_pilotage\",\"role\":\"{pivot}\"}"
    Alors les charges répondent 422
    Quand le pilotage appelle les charges en GET "/api/charges/cas/usagers/{usager}"
    Alors les charges répondent 200
    Et la réponse des charges contient "{attribution}"
    Quand le pilotage d'un autre établissement appelle les charges en GET "/api/charges/cas/usagers/{usager}"
    Alors les charges répondent 404
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions/{attribution}/fin" avec "{\"motif\":\" \"}"
    Alors les charges répondent 422
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions/{attribution}/fin" avec "{\"motif\":\"Réorientation\"}"
    Alors les charges répondent 200
    Et la réponse des charges contient "Réorientation"
    Quand le pilotage appelle les charges en POST "/api/charges/cas/attributions/{inconnu}/fin" avec "{\"motif\":\"Réorientation\"}"
    Alors les charges répondent 404
