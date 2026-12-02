# ---------------------------------------------------------------------------
# Poste de l'organisme simulé derrière un pare-feu limité au 443 sortant (Devis 23.5, 23.10 — ADR-0131).
#
# Chromium de Playwright (même version que les essais de bout en bout de l'interface), iptables pour le pare-feu
# du poste, certutil pour inscrire l'autorité d'essai au magasin de confiance du navigateur : le navigateur vérifie
# les certificats comme celui d'un poste réel, sans option d'indulgence.
#
# VERSION_PLAYWRIGHT : celle de playwright-core au verrou de l'interface (package-lock.json), que l'essai passe en
# argument de construction. Le navigateur de l'image et le pilote qui le conduit sont ainsi de la même version, et le
# poste n'emprunte rien aux node_modules de l'hôte — absents de la chaîne de livraison, qui n'installe pas l'interface
# pour construire l'API.
# ---------------------------------------------------------------------------
ARG VERSION_PLAYWRIGHT=1.62.1
FROM mcr.microsoft.com/playwright:v${VERSION_PLAYWRIGHT}-noble
ARG VERSION_PLAYWRIGHT
RUN apt-get update \
    && apt-get install -y --no-install-recommends iptables libnss3-tools \
    && rm -rf /var/lib/apt/lists/*
RUN npm install --prefix /poste --no-save --no-audit --no-fund "playwright-core@${VERSION_PLAYWRIGHT}"
COPY poste-limite-au-443.sh /usr/local/bin/poste-limite-au-443.sh
RUN chmod 0755 /usr/local/bin/poste-limite-au-443.sh
ENTRYPOINT ["/usr/local/bin/poste-limite-au-443.sh"]
CMD ["sleep", "infinity"]
