#!/bin/sh
# Écrit la configuration à l'exécution, lue par l'application avant son démarrage
# (voir src/app/noyau/configuration.ts). Aucune URL n'est ainsi compilée dans le
# paquet : le même artefact sert tous les environnements.
set -eu

cat > /usr/share/nginx/html/assets/configuration.json <<CONFIGURATION
{
  "racineApi": "${TELESOIN_RACINE_API:-}",
  "environnement": "${TELESOIN_ENVIRONNEMENT:-production}",
  "version": "${TELESOIN_VERSION:-0.1.0}",
  "fondDeCarte": "${TELESOIN_FOND_DE_CARTE:-}"
}
CONFIGURATION

# Politique de sécurité de contenu : l'origine du serveur média est ajoutée à
# « connect-src » plutôt que d'élargir la directive à tout WebSocket. La coder en
# dur imposerait de reconstruire l'image pour chaque environnement.
MEDIA_ORIGINE="${TELESOIN_MEDIA_ORIGINE:-ws://localhost:7980 wss://localhost:7980}"
# Fond de carte de l'écran des routes (ADR-0097) : servi par la même origine (/tuiles/), rien n'est ajouté. Hébergé
# ailleurs — au Canada —, son origine seule est ajoutée à « connect-src », jamais un joker.
TUILES_ORIGINE="${TELESOIN_TUILES_ORIGINE:-}"
# Signature personnelle (ADR-0126) : l'interface du signataire de VinaSign s'affiche en iframe. Son origine seule —
# la même que telesoin.signature-electronique.vinasign.origine-signataire côté serveur — est ajoutée à « frame-src »;
# sans elle, la directive reste à 'self' et aucune iframe tierce ne s'affiche.
VINASIGN_ORIGINE="${TELESOIN_VINASIGN_ORIGINE:-}"

cat > /etc/nginx/politique-contenu.conf <<POLITIQUE
add_header Content-Security-Policy "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; media-src 'self' blob:; connect-src 'self' ${MEDIA_ORIGINE}${TUILES_ORIGINE:+ ${TUILES_ORIGINE}}; frame-src 'self'${VINASIGN_ORIGINE:+ ${VINASIGN_ORIGINE}}; frame-ancestors 'none'; base-uri 'self'; form-action 'self'; object-src 'none'" always;
POLITIQUE

echo "Configuration de l'interface écrite pour l'environnement ${TELESOIN_ENVIRONNEMENT:-production}."
