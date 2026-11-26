# ---------------------------------------------------------------------------
# Poste de l'organisme simulé derrière un pare-feu limité au 443 sortant (Devis 23.5, 23.10 — ADR-0131).
#
# Chromium de Playwright (même version que les essais de bout en bout de l'interface), iptables pour le pare-feu
# du poste, certutil pour inscrire l'autorité d'essai au magasin de confiance du navigateur : le navigateur vérifie
# les certificats comme celui d'un poste réel, sans option d'indulgence.
# ---------------------------------------------------------------------------
FROM mcr.microsoft.com/playwright:v1.62.1-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends iptables libnss3-tools \
    && rm -rf /var/lib/apt/lists/*
COPY poste-limite-au-443.sh /usr/local/bin/poste-limite-au-443.sh
RUN chmod 0755 /usr/local/bin/poste-limite-au-443.sh
ENTRYPOINT ["/usr/local/bin/poste-limite-au-443.sh"]
CMD ["sleep", "infinity"]
