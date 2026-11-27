# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-406-points-d-entree-de-la-tournee.md
Fonctionnalité: Points d'entrée de la tournée hors ligne (Devis 6.4, 6.8, 6.9, 16.11, US-406, US-407)
  L'API remet à l'intervenante sa tournée minimisée et rejoue ses saisies faites sans réseau dans la vraie
  base, sous les mêmes règles d'accès que l'écran : refus par défaut, idempotence, jamais d'écrasement.

  Contexte:
    Étant donné un établissement neuf où Louise est visitée hier et aujourd'hui par l'intervenante

  Scénario: CE-01 — l'intervenante télécharge sa tournée minimisée
    Quand l'intervenante appelle la tournée en GET "/api/terrain/tournee"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "{aujourdhui}"
    Et la réponse de la tournée contient "Tremblay"
    Et la réponse de la tournée ne contient pas "1948-03-12"

  Scénario: CE-12 — un appareil qui annonce son langage d'expressions reçoit le fuseau de l'établissement (US-532)
    Quand l'intervenante appelle la tournée en GET "/api/terrain/tournee?langage=1"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "\"fuseau\":\""
    Et la réponse de la tournée contient "{aujourdhui}"

  Scénario: CE-02 — l'inscription n'a pas de tournée
    Quand l'inscription appelle la tournée en GET "/api/terrain/tournee"
    Alors la tournée répond 403

  Scénario: CE-03 — sans le module « terrain », la tournée n'existe pas
    Quand l'intervenante d'un établissement sans le module « terrain » appelle la tournée en GET "/api/terrain/tournee"
    Alors la tournée répond 404

  Scénario: CE-04 et CE-05 — une confirmation rejouée une fois, puis reconnue au renvoi
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{hier}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "APPLIQUEE"
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{hier}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "\"dejaRecue\":true"

  Scénario: CE-06 — une confirmation devancée devient un conflit à réconcilier
    Étant donné la visite d'hier chez Louise déjà confirmée par l'intervenante
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{hier}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "EN_CONFLIT"
    Et une tâche de réconciliation est ouverte pour Louise

  Scénario: CE-07 — une saisie hors de la tournée est refusée
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{inconnue}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "REFUSEE"

  Scénario: CE-08 — un corps illisible
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{pas du json"
    Alors la tournée répond 400

  Scénario: CE-09 — l'inscription ne synchronise rien
    Quand l'inscription appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{hier}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Alors la tournée répond 403

  Scénario: CE-10 — un identifiant reçu revient pour une autre visite
    Étant donné la visite d'hier chez Louise déjà confirmée par l'intervenante
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{hier}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Et l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"CONFIRMATION_DE_SERVICE\",\"occurrence\":\"{aujourdhui}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"confirmation\":{\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}}]}"
    Alors la tournée répond 409

  Scénario: CE-11 — un lot vide
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[]}"
    Alors la tournée répond 422
