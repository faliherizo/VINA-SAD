# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-420-points-d-entree-de-la-continuite.md
Fonctionnalité: Points d'entrée de la continuité des suivis (Devis 2.7, 5.5, 5.11, 5.12, US-420)
  L'API remplace un intervenant, suspend et reprend les services d'un usager, et transfère une charge
  après aperçu, dans la vraie base, sous les mêmes règles d'accès que l'écran : refus par défaut et
  cloisonnement entre établissements.

  Contexte:
    Étant donné un établissement neuf où une visite chez Louise est assignée à l'intervenante

  Scénario: CE-01 — les interventions à remplacer
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/occurrences-a-remplacer?du={jour}&au={jour}"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "{visite}"

  Scénario: CE-02 — un jour illisible
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/occurrences-a-remplacer?du=pas-une-date"
    Alors la continuité répond 400

  Scénario: CE-03 — l'intervenante ne liste pas
    Quand l'intervenante appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/occurrences-a-remplacer"
    Alors la continuité répond 403

  Scénario: CE-04 — un intervenant inconnu
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/inconnu/occurrences-a-remplacer"
    Alors la continuité répond 404

  Scénario: CE-05 — une période de plus d'un trimestre
    Quand le pilotage appelle la continuité en GET "/api/planification/intervenants/essai.role_ts_intervenant/occurrences-a-remplacer?du={jour}&au={loin}"
    Alors la continuité répond 422

  Scénario: CE-06 — les remplaçants proposés
    Quand le pilotage appelle la continuité en GET "/api/planification/occurrences/{visite}/remplacants?sortant=essai.role_ts_intervenant"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "essai.inf.b"

  Scénario: CE-48 — la proximité de chaque remplaçant (US-598)
    Quand le pilotage appelle la continuité en GET "/api/planification/occurrences/{visite}/remplacants?sortant=essai.role_ts_intervenant"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "\"memeTerritoire\":"

  Scénario: CE-07 — sans intervenant à remplacer
    Quand le pilotage appelle la continuité en GET "/api/planification/occurrences/{visite}/remplacants"
    Alors la continuité répond 400

  Scénario: CE-08 — l'intervenante ne demande pas de remplaçant
    Quand l'intervenante appelle la continuité en GET "/api/planification/occurrences/{visite}/remplacants?sortant=essai.role_ts_intervenant"
    Alors la continuité répond 403

  Scénario: CE-09 — une occurrence inconnue
    Quand le pilotage appelle la continuité en GET "/api/planification/occurrences/{inconnue}/remplacants?sortant=essai.role_ts_intervenant"
    Alors la continuité répond 404

  Scénario: CE-10 — un intervenant qui ne participe pas
    Quand le pilotage appelle la continuité en GET "/api/planification/occurrences/{visite}/remplacants?sortant=essai.inf.b"
    Alors la continuité répond 422

  Scénario: CE-11 — le remplacement motivé
    Quand le pilotage appelle la continuité en POST "/api/planification/occurrences/{visite}/remplacement" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","motif":"{absence}","precision":"Congé","toutesLesOccurrencesAVenir":false,"motifDAcceptation":"Seule disponible"}'
    Alors la continuité répond 200
    Et la réponse de la continuité contient "Absence de l'intervenant"

  Scénario: CE-12 — un corps illisible
    Quand le pilotage appelle la continuité en POST "/api/planification/occurrences/{visite}/remplacement" avec '{"toutesLesOccurrencesAVenir":"peut-être"}'
    Alors la continuité répond 400

  Scénario: CE-13 — l'intervenante ne remplace pas
    Quand l'intervenante appelle la continuité en POST "/api/planification/occurrences/{visite}/remplacement" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","motif":"{absence}","motifDAcceptation":"x"}'
    Alors la continuité répond 403

  Scénario: CE-14 — le remplacement sur une occurrence inconnue
    Quand le pilotage appelle la continuité en POST "/api/planification/occurrences/{inconnue}/remplacement" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","motif":"{absence}","motifDAcceptation":"x"}'
    Alors la continuité répond 404

  Scénario: CE-15 — un remplacement sans motif
    Quand le pilotage appelle la continuité en POST "/api/planification/occurrences/{visite}/remplacement" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","motifDAcceptation":"x"}'
    Alors la continuité répond 422

  Scénario: CE-16 — un avertissement non accepté
    Quand le pilotage appelle la continuité en POST "/api/planification/occurrences/{visite}/remplacement" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","motif":"{absence}"}'
    Alors la continuité répond 409
    Et la réponse de la continuité contient "INDISPONIBILITE"

  Scénario: CE-17 — la suspension des services
    Quand le pilotage appelle la continuité en POST "/api/planification/usagers/{louise}/suspensions" avec '{"motif":"{hospitalisation}","du":"{jour}"}'
    Alors la continuité répond 201
    Et la réponse de la continuité contient "\"nombreSuspendues\":1"

  Scénario: CE-18 — un premier jour illisible
    Quand le pilotage appelle la continuité en POST "/api/planification/usagers/{louise}/suspensions" avec '{"motif":"{hospitalisation}","du":"pas-une-date"}'
    Alors la continuité répond 400

  Scénario: CE-19 — l'intervenante ne suspend pas
    Quand l'intervenante appelle la continuité en POST "/api/planification/usagers/{louise}/suspensions" avec '{"motif":"{hospitalisation}","du":"{jour}"}'
    Alors la continuité répond 403

  Scénario: CE-20 — un usager inconnu
    Quand le pilotage appelle la continuité en POST "/api/planification/usagers/{inconnue}/suspensions" avec '{"motif":"{hospitalisation}","du":"{jour}"}'
    Alors la continuité répond 404

  Scénario: CE-21 — une suspension rétroactive
    Quand le pilotage appelle la continuité en POST "/api/planification/usagers/{louise}/suspensions" avec '{"motif":"{hospitalisation}","du":"{hier}"}'
    Alors la continuité répond 422

  Scénario: CE-22 — l'historique des suspensions
    Étant donné les services de Louise suspendus dès la visite
    Quand le pilotage appelle la continuité en GET "/api/planification/usagers/{louise}/suspensions"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "Hospitalisation"

  Scénario: CE-23 — un usager illisible
    Quand le pilotage appelle la continuité en GET "/api/planification/usagers/pas-un-identifiant/suspensions"
    Alors la continuité répond 400

  Scénario: CE-24 — l'intervenante ne lit pas les suspensions
    Quand l'intervenante appelle la continuité en GET "/api/planification/usagers/{louise}/suspensions"
    Alors la continuité répond 403

  Scénario: CE-25 — les suspensions d'un autre établissement
    Quand le pilotage d'un autre établissement appelle la continuité en GET "/api/planification/usagers/{louise}/suspensions"
    Alors la continuité répond 404

  Scénario: CE-26 — la reprise rend la visite
    Étant donné les services de Louise suspendus dès la visite
    Quand le pilotage appelle la continuité en POST "/api/planification/suspensions/{suspension}/reprise" avec '{"le":"{jour}","note":"Retour à domicile"}'
    Alors la continuité répond 200
    Et la réponse de la continuité contient "\"nombreReprises\":1"

  Scénario: CE-27 — un jour de reprise illisible
    Étant donné les services de Louise suspendus dès la visite
    Quand le pilotage appelle la continuité en POST "/api/planification/suspensions/{suspension}/reprise" avec '{"le":"pas-une-date"}'
    Alors la continuité répond 400

  Scénario: CE-28 — l'intervenante ne reprend pas
    Étant donné les services de Louise suspendus dès la visite
    Quand l'intervenante appelle la continuité en POST "/api/planification/suspensions/{suspension}/reprise" avec '{"le":"{jour}"}'
    Alors la continuité répond 403

  Scénario: CE-29 — une suspension inconnue
    Quand le pilotage appelle la continuité en POST "/api/planification/suspensions/{inconnue}/reprise" avec '{"le":"{jour}"}'
    Alors la continuité répond 404

  Scénario: CE-30 — une reprise dans le passé
    Étant donné les services de Louise suspendus dès la visite
    Quand le pilotage appelle la continuité en POST "/api/planification/suspensions/{suspension}/reprise" avec '{"le":"{hier}"}'
    Alors la continuité répond 422

  Scénario: CE-31 — l'aperçu d'un transfert en bloc
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/apercu" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{aujourdhui}","motif":"{depart}"}'
    Alors la continuité répond 200
    Et la réponse de la continuité contient "\"transferables\":1"

  Scénario: CE-32 — une date d'effet illisible
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/apercu" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"pas-une-date","motif":"{depart}"}'
    Alors la continuité répond 400

  Scénario: CE-33 — l'intervenante ne transfère pas
    Quand l'intervenante appelle la continuité en POST "/api/planification/transferts/apercu" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{aujourdhui}","motif":"{depart}"}'
    Alors la continuité répond 403

  Scénario: CE-34 — vers un intervenant inconnu
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/apercu" avec '{"sortant":"essai.role_ts_intervenant","entrant":"inconnu","dateDEffet":"{aujourdhui}","motif":"{depart}"}'
    Alors la continuité répond 404

  Scénario: CE-35 — vers elle-même
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/apercu" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.role_ts_intervenant","dateDEffet":"{aujourdhui}","motif":"{depart}"}'
    Alors la continuité répond 422

  Scénario: CE-36 — le transfert en bloc exécuté
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{aujourdhui}","motif":"{depart}","precision":"Retraite","motifDAcceptation":"Seule disponible"}'
    Alors la continuité répond 201
    Et la réponse de la continuité contient "\"transferes\":1"

  Scénario: CE-37 — un corps de transfert illisible
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"dateDEffet":["x"]}'
    Alors la continuité répond 400

  Scénario: CE-38 — l'intervenante n'exécute pas de transfert
    Quand l'intervenante appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{aujourdhui}","motif":"{depart}","motifDAcceptation":"x"}'
    Alors la continuité répond 403

  Scénario: CE-39 — le suivi d'un usager inconnu
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","usager":"{inconnue}","dateDEffet":"{aujourdhui}","motif":"{depart}","motifDAcceptation":"x"}'
    Alors la continuité répond 404

  Scénario: CE-40 — rien à transférer
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.inf.b","entrant":"essai.role_ts_intervenant","dateDEffet":"{aujourdhui}","motif":"{depart}","motifDAcceptation":"x"}'
    Alors la continuité répond 422

  Scénario: CE-41 — des avertissements non acceptés
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"essai.role_ts_intervenant","entrant":"essai.inf.b","dateDEffet":"{aujourdhui}","motif":"{depart}"}'
    Alors la continuité répond 409

  Scénario: CE-42 — l'historique des transferts de l'usager
    Étant donné la charge de l'intervenante transférée en bloc à essai.inf.b
    Quand le pilotage appelle la continuité en GET "/api/planification/transferts?usager={louise}"
    Alors la continuité répond 200
    Et la réponse de la continuité contient "Départ de l'intervenant"

  Scénario: CE-43 — un usager illisible dans l'historique
    Quand le pilotage appelle la continuité en GET "/api/planification/transferts?usager=pas-un-identifiant"
    Alors la continuité répond 400

  Scénario: CE-44 — l'intervenante ne lit pas les transferts
    Quand l'intervenante appelle la continuité en GET "/api/planification/transferts"
    Alors la continuité répond 403

  Scénario: CE-45 — l'historique d'un usager inconnu
    Quand le pilotage appelle la continuité en GET "/api/planification/transferts?usager={inconnue}"
    Alors la continuité répond 404

  Scénario: CE-46 — l'aperçu d'un transfert en bloc nomme le plan confié
    Étant donné un plan de Louise dont un élément actif est confié à une intervenante qui part
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts/apercu" avec '{"sortant":"{sortante}","entrant":"{entrante}","dateDEffet":"{aujourdhui}","motif":"{depart}"}'
    Alors la continuité répond 200
    Et la réponse de la continuité contient "\"nature\":\"PLAN\""
    Et la réponse de la continuité contient "Plan de Louise"
    Et la réponse de la continuité contient "\"transferables\":1"

  Scénario: CE-47 — le transfert du suivi de Louise emporte son plan et son épisode
    Étant donné un plan de Louise dont un élément actif est confié à une intervenante qui part
    Quand le pilotage appelle la continuité en POST "/api/planification/transferts" avec '{"sortant":"{sortante}","entrant":"{entrante}","usager":"{louise}","dateDEffet":"{aujourdhui}","motif":"{depart}","precision":"Retraite"}'
    Alors la continuité répond 201
    Et la réponse de la continuité contient "\"transferes\":2"
    Et le plan de Louise nomme l'intervenante qui reçoit dans sa version 2
    Et le suivi de Louise est tenu par l'équipe de l'intervenante qui reçoit
