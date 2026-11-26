# language: fr
# US-473 — cas d'essai : src/bdd/cas-d-essai/US-473-tls-vers-la-base.md (CE-04, CE-05)
Fonctionnalité: L'API refuse de démarrer sur une connexion à la base en clair ou sans vérification du nom

  Scénario: CE-04 — une base jointe en clair fait refuser le démarrage
    Étant donné la base des essais, jointe sans TLS par une adresse "sslmode=verify-full"
    Quand l'application démarre en exigeant TLS vers la base
    Alors le démarrage est refusé avec le motif "TLS 1.2"

  Scénario: CE-05 — une adresse qui ne vérifie pas le nom fait refuser le démarrage
    Étant donné la base des essais, jointe sans TLS par une adresse "sslmode=require"
    Quand l'application démarre en exigeant TLS vers la base
    Alors le démarrage est refusé avec le motif "verify-full"
