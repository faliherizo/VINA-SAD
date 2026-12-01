# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-555-points-d-entree-de-la-note-signee-hors-ligne.md
Fonctionnalité: Point d'entrée de la note signée hors ligne (addenda 1 Q24, Devis 4.8, 6.8, 6.9, US-555)
  La synchronisation reçoit la note que l'intervenante a signée sur l'appareil : elle recalcule l'empreinte du
  contenu, consigne la note et conserve son attestation; un écart refuse le lot entier, sous sa clé, avant que rien
  n'en soit consigné.

  Contexte:
    Étant donné un établissement neuf où Louise est visitée hier et aujourd'hui par l'intervenante
    Et Louise suivie par l'équipe, et sa note de la visite d'hier signée hors ligne par l'intervenante

  Scénario: CE-01 — la note signée intacte est consignée avec son attestation
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{note-signee}"
    Alors la tournée répond 200
    Et la réponse de la tournée contient "APPLIQUEE"
    Et l'attestation de la note signée est conservée au dossier de Louise

  Scénario: CE-02 — un texte modifié après la signature refuse le lot
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{note-alteree}"
    Alors la tournée répond 422
    Et la réponse de la tournée contient "modifiée après sa signature"
    Et aucune note n'est consignée au dossier de Louise

  Scénario: CE-03 — une collègue ne transmet pas la note signée par l'intervenante
    Quand une collègue intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{note-signee}"
    Alors la tournée répond 422
    Et la réponse de la tournée contient "seule cette personne peut la transmettre"
    Et aucune note n'est consignée au dossier de Louise

  Scénario: CE-04 — une signature illisible
    Quand l'intervenante appelle la tournée en POST "/api/terrain/synchronisations" avec "{\"saisies\":[{\"identifiantClient\":\"{client}\",\"nature\":\"NOTE_D_INTERVENTION\",\"occurrence\":\"{hier}\",\"versionAttendue\":0,\"saisieA\":\"{maintenant}\",\"note\":{\"type\":\"{client}\",\"resume\":\"x\",\"dureeMinutes\":5,\"realiseeA\":\"{maintenant}\",\"signature\":{\"signeeA\":\"pas une date\"}}}]}"
    Alors la tournée répond 400

  Scénario: CE-05 — l'inscription ne transmet pas de note signée
    Quand l'inscription appelle la tournée en POST "/api/terrain/synchronisations" avec "{note-signee}"
    Alors la tournée répond 403

  Scénario: CE-06 — sans le module « terrain », la note signée n'a pas où aller
    Quand l'intervenante d'un établissement sans le module « terrain » appelle la tournée en POST "/api/terrain/synchronisations" avec "{note-signee}"
    Alors la tournée répond 404
