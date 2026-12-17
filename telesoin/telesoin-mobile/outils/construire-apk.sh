#!/usr/bin/env bash
# Construit l'APK Android de l'application, sans service infonuagique.
#
#   outils/construire-apk.sh livraison <apk>   signé de la clé de livraison, relié au serveur en HTTPS
#   outils/construire-apk.sh film <apk>        relié à la pile locale de tournage (us-628), clé de développement
#
# Le projet natif est régénéré à chaque fois : gardé d'une fois à l'autre, il perd ce que app.json a gagné depuis
# (le 2026-12-16, il lui manquait la caméra et le micro de l'appel).
#
# Livraison : clé hors du dépôt (TELESOIN_CLE_ANDROID, par défaut ~/cles-de-livraison/telesoin-android.p12), mot de
# passe dans le trousseau macOS (service « telesoin-cle-android ») ou dans TELESOIN_PASSE_ANDROID.
set -euo pipefail

usage() { sed -n '2,6p' "$0"; exit 2; }
[ $# -eq 2 ] || usage
VARIANTE=$1
CIBLE=$2
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME_17:-$(/usr/libexec/java_home -v 17)}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export CI=1
export EXPO_PUBLIC_FOND_DE_CARTE="${EXPO_PUBLIC_FOND_DE_CARTE:-/tuiles/rimouski.pmtiles}"
OUTILS=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)

case "$VARIANTE" in
  livraison)
    export EXPO_PUBLIC_RACINE_API="${EXPO_PUBLIC_RACINE_API:-https://telesoin.vinaitsolution.com}"
    TACHE=app:assembleRelease ARCHITECTURES=arm64-v8a,armeabi-v7a,x86_64 PRODUIT=release/app-release.apk ;;
  film)
    export EXPO_PUBLIC_RACINE_API="${EXPO_PUBLIC_RACINE_API:-http://localhost:14400}"
    TACHE=app:assembleDebug ARCHITECTURES=x86_64 PRODUIT=debug/app-debug.apk ;;
  *) usage ;;
esac

# Le cache de Metro garde l'adresse du serveur de la construction précédente.
TMPDIR=$(mktemp -d "${TMPDIR:-/tmp}/telesoin-apk.XXXXXX")
export TMPDIR
trap 'rm -rf "${TMPDIR:?}"' EXIT

# « prebuild » réécrit les commandes de package.json : le fichier revient tel qu'il était.
cp package.json "$TMPDIR/package.json"
npx expo prebuild --platform android --clean --no-install
cp "$TMPDIR/package.json" package.json
if [ "$VARIANTE" = film ]; then
  # Une construction de développement n'emporte pas le code : il se joint ici.
  mkdir -p android/app/src/main/assets
  npx expo export:embed --platform android --dev false --entry-file index.ts --reset-cache \
    --bundle-output android/app/src/main/assets/index.android.bundle --assets-dest android/app/src/main/res
fi
(cd android && ./gradlew "$TACHE" "-PreactNativeArchitectures=$ARCHITECTURES")
CONSTRUIT="android/app/build/outputs/apk/$PRODUIT"

if [ "$VARIANTE" = livraison ]; then
  PASSE="${TELESOIN_PASSE_ANDROID:-$(security find-generic-password -s telesoin-cle-android -w)}"
  export PASSE
  "$OUTILS/apksigner" sign --ks "${TELESOIN_CLE_ANDROID:-$HOME/cles-de-livraison/telesoin-android.p12}" \
    --ks-key-alias telesoin --ks-pass env:PASSE --out "$CIBLE" "$CONSTRUIT"
else
  cp "$CONSTRUIT" "$CIBLE"
fi

# Ce que l'APK contient vraiment, et non ce que la configuration promet.
"$OUTILS/apksigner" verify "$CIBLE"
PERMISSIONS=$("$OUTILS/aapt2" dump permissions "$CIBLE")
for exigee in CAMERA RECORD_AUDIO ACCESS_FINE_LOCATION POST_NOTIFICATIONS; do
  grep -q "android.permission.$exigee'" <<<"$PERMISSIONS" || { echo "Permission absente de l'APK : $exigee" >&2; exit 1; }
done
for bloquee in $(node -p "require('./app.json').expo.android.blockedPermissions.join(' ')"); do
  # Le menu de développement, absent d'une livraison, réclame la superposition.
  [ "$VARIANTE" = film ] && [ "$bloquee" = android.permission.SYSTEM_ALERT_WINDOW ] && continue
  if grep -q "'$bloquee'" <<<"$PERMISSIONS"; then echo "Permission bloquée présente dans l'APK : $bloquee" >&2; exit 1; fi
done
MANIFESTE=$("$OUTILS/aapt2" dump xmltree --file AndroidManifest.xml "$CIBLE")
grep -q 'allowBackup.*=false' <<<"$MANIFESTE" || { echo "L'APK permet la sauvegarde de ses données par Android." >&2; exit 1; }
if [ "$VARIANTE" = livraison ] && grep -qE '(debuggable|usesCleartextTraffic).*=true' <<<"$MANIFESTE"; then
  echo "L'APK de livraison se débogue ou permet le trafic en clair." >&2; exit 1
fi
CODE=$(mktemp "$TMPDIR/code.XXXXXX")
unzip -p "$CIBLE" assets/index.android.bundle > "$CODE"
grep -aq "$EXPO_PUBLIC_RACINE_API" "$CODE" || { echo "L'APK ne vise pas $EXPO_PUBLIC_RACINE_API." >&2; exit 1; }
echo "APK $VARIANTE prêt : $CIBLE ($(du -h "$CIBLE" | cut -f1)), serveur $EXPO_PUBLIC_RACINE_API"
shasum -a 256 "$CIBLE"
