# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-584-points-d-entree-du-seuil-par-type-d-absence.md
Fonctionnalité: Points d'entrée du seuil par type d'absence (Devis 2.7, 5.5, 5.11, 5.12, US-584)
  L'API propose, pour chaque absence d'un intervenant, la voie que fixe le seuil de son type; elle exécute un
  transfert temporaire borné à l'absence et le rend une fois, dans la vraie base et sous les règles d'accès de l'écran.

  Contexte:
    Étant donné un établissement neuf où une visite chez Louise est assignée à l'intervenante

  Scénario: CE-01 — une courte absence se réaffecte à l'occurrence
    Étant donné l'intervenante absente pour "MALADIE" 2 jours dès la visite
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/propositions-de-continuite"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "\"voie\":\"REAFFECTATION_A_L_OCCURRENCE\""
    Et la réponse de la continuité contient "\"seuil\":5"

  Scénario: CE-02 — une longue absence appelle le transfert temporaire
    Étant donné l'intervenante absente pour "VACANCES" 10 jours dès la visite
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/propositions-de-continuite"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "\"voie\":\"TRANSFERT_TEMPORAIRE\""
    Et la réponse de la continuité contient "\"transfererDu\":\"{jour}\""

  Scénario: CE-03 — l'intervenante ne lit pas les propositions
    Quand l'intervenante appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/propositions-de-continuite"
    Alors la continuité répond 403

  Scénario: CE-04 — un intervenant inconnu
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/inconnu/propositions-de-continuite"
    Alors la continuité répond 404

  Scénario: CE-05 — le transfert temporaire
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{aujourdhui}","jusquAu":"{jour}","motif":"{absence}","motifDAcceptation":"Seule disponible"}'
    Alors la continuité répond 201
    Et la réponse de la continuité contient "\"transferes\":1"
    Et la réponse de la continuité contient "\"jusquAu\":\"{jour}\""

  Scénario: CE-06 — un transfert temporaire qui finit avant sa date d'effet
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{jour}","jusquAu":"{aujourdhui}","motif":"{absence}","motifDAcceptation":"x"}'
    Alors la continuité répond 422

  Scénario: CE-07 — le retour rend le plan à la sortante
    Étant donné un plan de Louise dont un élément actif est confié à une intervenante qui part
    Et la charge de la sortante transférée temporairement à l'entrante jusqu'à la visite
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/{temporaire}/retour" avec '{"motif":"{absence}","precision":"Retour"}'
    Alors la continuité répond 201
    Et la réponse de la continuité contient "\"retourDe\":\"{temporaire}\""
    Et la réponse de la continuité contient "\"nature\":\"PLAN\""
    Et le plan de Louise nomme la sortante dans sa version 3
    Quand le pilotage appelle la continuité en GET "/api/planification/transferts"
    Alors la réponse de la continuité contient "\"rendu\":true"

  Scénario: CE-08 — un transfert temporaire se rend une fois
    Étant donné un plan de Louise dont un élément actif est confié à une intervenante qui part
    Et la charge de la sortante transférée temporairement à l'entrante jusqu'à la visite
    Et le transfert temporaire rendu
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/{temporaire}/retour" avec '{"motif":"{absence}"}'
    Alors la continuité répond 422
    Et la réponse de la continuité contient "déjà rendu"

  Scénario: CE-09 — le retour d'un transfert inconnu
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/{inconnue}/retour" avec '{"motif":"{absence}"}'
    Alors la continuité répond 404

  Scénario: CE-10 — l'intervenante ne rend pas
    Étant donné un plan de Louise dont un élément actif est confié à une intervenante qui part
    Et la charge de la sortante transférée temporairement à l'entrante jusqu'à la visite
    Quand l'intervenante appelle la continuité en POST "/api/planification/transferts/{temporaire}/retour" avec '{"motif":"{absence}"}'
    Alors la continuité répond 403

  Scénario: CE-11 — un retour au corps illisible
    Étant donné un plan de Louise dont un élément actif est confié à une intervenante qui part
    Et la charge de la sortante transférée temporairement à l'entrante jusqu'à la visite
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/{temporaire}/retour" avec '{"motif":["x"]}'
    Alors la continuité répond 400
