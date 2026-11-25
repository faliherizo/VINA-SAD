# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-447-api-d-echange-externe.md
@US-447
Fonctionnalité: API d'échange externe, de système à système, par jeton OAuth2 (Devis 8.4 et 19.2, US-447)
  Le système d'un partenaire appelle la plateforme avec un jeton de l'émetteur configuré; l'établissement l'a
  enregistré, lui a accordé ses scopes et peut le révoquer. Refus par défaut, dans la vraie base : jeton absent,
  invalide, d'une autre audience, trop long, d'un client inconnu ou révoqué, non lié au certificat exigé, ou sans le
  scope de l'adresse.

  Contexte:
    Étant donné un établissement neuf où la demande de Louise est orientée vers l'EÉSAD de la Côte, dont le compte de service est rattaché

  Scénario: CE-01 — l'administration enregistre un client et le consulte
    Quand l'administration enregistre le client avec les scopes "telesoin.demandes.lire telesoin.demandes.repondre" sans liaison au certificat
    Alors l'API externe répond 201
    Quand l'administration consulte les clients externes
    Alors l'API externe répond 200
    Et la réponse de l'API externe contient "{client}"
    Et la réponse de l'API externe contient "telesoin-api-externe"

  Scénario: CE-02 — l'enregistrement refuse par défaut
    Quand l'intervenante enregistre un client externe avec "{\"identifiantDeClient\":\"{client}\",\"compte\":\"{compte}\",\"scopes\":[\"telesoin.demandes.lire\"]}"
    Alors l'API externe répond 403
    Quand l'administration enregistre un client externe avec "{\"identifiantDeClient\":\"{client}\",\"compte\":\"{compte-intervenant}\",\"scopes\":[\"telesoin.demandes.lire\"]}"
    Alors l'API externe répond 422
    Quand l'administration enregistre un client externe avec "{\"identifiantDeClient\":\"{client}\",\"compte\":\"compte.inconnu\",\"scopes\":[\"telesoin.demandes.lire\"]}"
    Alors l'API externe répond 404
    Quand l'administration enregistre le client avec les scopes "telesoin.demandes.lire" sans liaison au certificat
    Alors l'API externe répond 201
    Quand l'administration enregistre le client avec les scopes "telesoin.demandes.lire" sans liaison au certificat
    Alors l'API externe répond 422
    Quand l'administration enregistre un client externe avec "{pas du json"
    Alors l'API externe répond 400

  Scénario: CE-03 — un jeton que la plateforme n'admet pas est refusé (401)
    Étant donné le client enregistré avec les scopes "telesoin.demandes.lire" sans liaison au certificat
    Quand le système du partenaire appelle "/api/externe/v1/portail" sans jeton
    Alors l'API externe répond 401
    Et la réponse demande un jeton porteur
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "d'une autre audience" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 401
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "expiré" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 401
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "de trois heures" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 401
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "d'un client inconnu" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 401
    Quand le compte de service appelle "/api/externe/v1/portail" avec les en-têtes d'identité de développement
    Alors l'API externe répond 401

  Scénario: CE-04 — le scope lire ouvre la lecture, pas la réponse
    Étant donné le client enregistré avec les scopes "telesoin.demandes.lire telesoin.demandes.repondre" sans liaison au certificat
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "valide" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 200
    Et la réponse de l'API externe contient "{orientation}"
    Quand le système du partenaire accepte l'orientation avec un jeton au scope "telesoin.demandes.lire"
    Alors l'API externe répond 403
    Et la réponse dit que le scope est insuffisant

  Scénario: CE-05 — le portail et ses règles servent le système du partenaire
    Étant donné le client enregistré avec les scopes "telesoin.demandes.lire telesoin.demandes.repondre" sans liaison au certificat
    Quand le système du partenaire accepte l'orientation avec un jeton au scope "telesoin.demandes.lire telesoin.demandes.repondre"
    Alors l'API externe répond 200
    Et un mandat est confié au compte de service
    Quand le système du partenaire appelle "/api/externe/v1/pieces-deposees" avec un jeton "valide" au scope "telesoin.pieces.deposer"
    Alors l'API externe répond 403

  Scénario: CE-06 — la liaison au certificat client (RFC 8705)
    Étant donné le client enregistré avec les scopes "telesoin.demandes.lire" avec liaison au certificat
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "valide" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 401
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton lié au certificat qu'il présente
    Alors l'API externe répond 200
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton lié à un autre certificat que celui qu'il présente
    Alors l'API externe répond 401

  Scénario: CE-07 — la révocation refuse aussitôt les jetons encore valides
    Étant donné le client enregistré avec les scopes "telesoin.demandes.lire" sans liaison au certificat
    Quand l'administration révoque le client avec le motif ""
    Alors l'API externe répond 400
    Quand l'administration révoque le client avec le motif "Fin de l'entente"
    Alors l'API externe répond 200
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "valide" au scope "telesoin.demandes.lire"
    Alors l'API externe répond 401
    Quand l'administration révoque le client avec le motif "Encore"
    Alors l'API externe répond 422

  Scénario: CE-08 — chaque appel admis est journalisé
    Étant donné le client enregistré avec les scopes "telesoin.demandes.lire" sans liaison au certificat
    Quand le système du partenaire appelle "/api/externe/v1/portail" avec un jeton "valide" au scope "telesoin.demandes.lire"
    Et le système du partenaire accepte l'orientation avec un jeton au scope "telesoin.demandes.lire"
    Alors le journal de l'établissement consigne "GET /api/externe/v1/portail → 200"
    Et le journal de l'établissement consigne "/reponse → 403"
