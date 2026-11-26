#!/bin/sh
# ---------------------------------------------------------------------------
# Pare-feu du poste simulé (Devis 23.5, 23.10 — ADR-0131) : tout trafic sortant est refusé, sauf TCP vers le 443.
#
#   - aucun UDP : ni les ports média directs (30300/UDP), ni STUN/TURN en UDP, ni DNS extérieur;
#   - aucun autre port TCP : ni le repli média 7981/TCP, ni le HTTP 80/8080, ni l'API ou la base;
#   - la boucle locale reste permise : le résolveur de Docker (127.0.0.11) y écoute, comme le résolveur
#     local d'un poste réel.
#
# Puis inscrit l'autorité d'essai (/poste/ca.crt) au magasin de confiance de Chromium, et exécute la commande.
# ---------------------------------------------------------------------------
set -eu

iptables -P OUTPUT DROP
iptables -A OUTPUT -o lo -j ACCEPT
iptables -A OUTPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT
iptables -A OUTPUT -p tcp --dport 443 -j ACCEPT
# IPv6 : tout refusé, quand la pile le permet.
ip6tables -P OUTPUT DROP 2>/dev/null || true
ip6tables -A OUTPUT -o lo -j ACCEPT 2>/dev/null || true

if [ -f /poste/ca.crt ]; then
    mkdir -p "$HOME/.pki/nssdb"
    certutil -d "sql:$HOME/.pki/nssdb" -N --empty-password
    certutil -d "sql:$HOME/.pki/nssdb" -A -t "C,," -n "Autorite d'essai Telesoin" -i /poste/ca.crt
fi

exec "$@"
