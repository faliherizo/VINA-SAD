# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-634-sonnerie-des-appels.md (CE-01 à CE-07)
Fonctionnalité: Sonnerie des appels sur le téléphone de l'usager par notification poussée (US-634, ADR-0251)
  Un appel ouvert fait sonner les téléphones inscrits au dossier, même application fermée, sans rien dire de clinique;
  répondu ou clos, il les fait taire. Seuls l'usager et ses proches consentis y sonnent, jamais l'appelant.

  Scénario: CE-01 — un appel ouvert fait sonner l'iPhone de l'usagère, sans contenu clinique
    Étant donné l'usagère a inscrit son téléphone par la voie "APNS_VOIP"
    Quand l'infirmière ouvre un appel vidéo
    Alors la voie "APNS_VOIP" a reçu 1 poussée "SONNER"
    Et la dernière poussée ne porte que l'appel, le geste, la vidéo et l'échéance à 2 minutes

  Scénario: CE-02 — l'appel répondu fait taire le téléphone
    Étant donné l'usagère a inscrit son téléphone par la voie "APNS_VOIP"
    Et l'infirmière ouvre un appel vidéo
    Quand l'appel passe à l'état "EN_COURS"
    Alors la voie "APNS_VOIP" a reçu 1 poussée "TAIRE"

  Scénario: CE-03 — l'appelant ne sonne pas
    Étant donné l'usagère a inscrit son téléphone par la voie "FCM"
    Quand l'usagère ouvre elle-même un appel
    Alors la voie "FCM" n'a reçu aucune poussée

  Scénario: CE-04 — le proche sonne tant que son consentement est actif
    Étant donné le proche "proche.lavoie" consenti a inscrit son téléphone par la voie "FCM"
    Quand l'infirmière ouvre un appel vidéo
    Alors la voie "FCM" a reçu 1 poussée "SONNER"
    Quand le consentement de "proche.lavoie" est révoqué
    Et l'infirmière ouvre un appel vidéo
    Alors la voie "FCM" n'a reçu aucune poussée

  Scénario: CE-05 — un jeton périmé est retiré du dossier
    Étant donné l'usagère a inscrit un téléphone désinstallé par la voie "FCM"
    Quand l'infirmière ouvre un appel vidéo
    Alors aucune poussée n'a été remise et 1 jeton périmé a été retiré
    Et le dossier n'a plus d'appareil de sonnerie

  Scénario: CE-06 — l'équipe n'inscrit pas de téléphone à la sonnerie
    Quand l'infirmière tente d'inscrire son téléphone au dossier
    Alors l'inscription est refusée

  Scénario: CE-07 — un proche sans consentement n'inscrit pas de téléphone
    Quand le proche "proche.sans.titre" tente d'inscrire son téléphone au dossier
    Alors l'inscription est refusée
