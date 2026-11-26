#!/bin/sh
# ---------------------------------------------------------------------------
# Démarre clamd (image officielle clamav/clamav) en n'écoutant TCP que sur la boucle locale (Devis 16.9, ADR-0131).
#
# clamd n'offre pas TLS : son relais TLS (relais-tls-de-service.conf.stream-template) partage son espace réseau et
# seul le port TLS est joignable depuis le réseau de la pile. Une connexion en clair au 3310 venue d'ailleurs ne
# trouve personne.
# ---------------------------------------------------------------------------
set -eu
sed -i -e 's/^#\{0,1\}TCPAddr .*/TCPAddr 127.0.0.1/' /etc/clamav/clamd.conf
grep -q '^TCPAddr 127.0.0.1$' /etc/clamav/clamd.conf
exec /init "$@"
