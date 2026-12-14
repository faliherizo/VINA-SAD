#!/usr/bin/env bash
# Démonstration automatisée de l'application native sur simulateur iOS et émulateur Android (ADR-0132).
#
# Construit les projets natifs (expo prebuild, jamais versionnés), démarre la doublure de l'API et Metro, démarre
# l'appareil, installe l'application, joue les parcours Maestro de `.maestro/` et, entre eux, fait ce qu'un parcours
# ne peut pas faire : couper le réseau, injecter la configuration gérée (à la place d'une console MDM), lire le
# stockage de l'application pour y chercher du texte en clair, interroger la doublure sur ce qu'elle a reçu, lire la
# hiérarchie d'accessibilité. Captures, journaux et rapports : `.maestro/resultats/<horodatage>/` (hors dépôt).
#
# Usage : outils/demontrer-sur-appareils.sh [ios|android|tous] [--reconstruire]
# (--reconstruire : reconstruit l'application; les projets natifs ne sont produits que s'ils manquent.)
# Réglages : APPAREIL_IOS (défaut « iPhone 16 Pro »), AVD (défaut TelesoinDemo), MAESTRO, ANDROID_HOME;
# PARCOURS=preuve ne joue que la confirmation avec preuve (US-626, parcours 15 à 18); PARCOURS=remise, la remise de
# l'invitation au portail en personne (US-644, parcours 19 et 20).
set -uo pipefail

ICI=$(cd "$(dirname "$0")/.." && pwd)
PLATEFORMES=${1:-tous}
RECONSTRUIRE=${2:-}
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
ADB="$SDK/platform-tools/adb"
MAESTRO=${MAESTRO:-$HOME/.maestro/bin/maestro}
APPAREIL_IOS=${APPAREIL_IOS:-iPhone 16 Pro}
AVD=${AVD:-TelesoinDemo}
PORT_API=8089
PAQUET=ca.vinaitsolution.telesoin
DONNEES="$ICI/.maestro/donnees/demonstration.json"
SORTIES="$ICI/.maestro/resultats/$(date +%Y%m%d-%H%M%S)"
BILAN="$SORTIES/bilan.txt"
mkdir -p "$SORTIES"
export LANG=en_US.UTF-8
# Sur un hôte chargé, le pilote Android de Maestro dépasse son délai de démarrage par défaut (US-626) : 4 minutes.
export MAESTRO_DRIVER_STARTUP_TIMEOUT="${MAESTRO_DRIVER_STARTUP_TIMEOUT:-240000}"

donnee() { node -e "const d=require(process.argv[1]); console.log(process.argv[2].split('.').reduce((o,k)=>o[k],d))" \
  "$DONNEES" "$1"; }

noter() { echo "$*" | tee -a "$BILAN"; }

# Un contrôle : nom, puis la commande; son issue est inscrite au bilan.
controler() {
  local nom=$1; shift
  if "$@" >>"$SORTIES/controles.log" 2>&1; then noter "RÉUSSI  $nom"; else noter "ÉCHOUÉ  $nom"; fi
}

preparer_les_projets() {
  if [[ -d "$ICI/ios" && -d "$ICI/android" ]]; then return; fi
  # « expo prebuild » réécrit les scripts de package.json : on garde ceux du dépôt.
  cp "$ICI/package.json" "$SORTIES/package.json.avant"
  (cd "$ICI" && CI=1 npx expo prebuild --clean --no-install) >"$SORTIES/prebuild.log" 2>&1
  cp "$SORTIES/package.json.avant" "$ICI/package.json"
  (cd "$ICI/ios" && pod install) >"$SORTIES/pod.log" 2>&1
}

demarrer_les_services() {
  # « expo start » réécrit tsconfig.json (« extends ») : on rend celui du dépôt à la fin.
  cp "$ICI/tsconfig.json" "$SORTIES/tsconfig.json.avant"
  node "$ICI/outils/api-de-demonstration.mjs" "$PORT_API" "$DONNEES" >"$SORTIES/api.log" 2>&1 &
  PID_API=$!
  PID_METRO="" PID_VEILLE=""
  trap 'kill $PID_API $PID_METRO $PID_VEILLE 2>/dev/null; [[ -n "$PID_METRO" ]] && pkill -P $PID_METRO; cp "$SORTIES/tsconfig.json.avant" "$ICI/tsconfig.json"' EXIT
  until curl -s "http://127.0.0.1:$PORT_API/__controle/etat" >/dev/null; do sleep 1; done
}

# Metro sert le code JavaScript à la construction de développement iOS.
demarrer_metro() {
  (cd "$ICI" && CI=1 npx expo start --port 8081) >"$SORTIES/metro.log" 2>&1 &
  PID_METRO=$!
  until curl -s http://127.0.0.1:8081/status | grep -q running; do sleep 2; done
}

doublure() { curl -s -X "$1" "http://127.0.0.1:$PORT_API/__controle/$2" -H 'Content-Type: application/json' \
  ${3:+-d "$3"}; }

# Joue un parcours : plateforme, appareil, fichier, puis des paires CLE=valeur.
jouer() {
  local plateforme=$1 appareil=$2 parcours=$3; shift 3
  local nom; nom=$(basename "$parcours" .yaml)${SUFFIXE:-}
  local options=()
  for paire in "$@"; do options+=(-e "$paire"); done
  if "$MAESTRO" --device "$appareil" test ${options[@]+"${options[@]}"} --format junit \
      --output "$SORTIES/$plateforme/junit-$nom.xml" --test-output-dir "$SORTIES/$plateforme/$nom" \
      "$ICI/.maestro/$parcours" >"$SORTIES/$plateforme/$nom.log" 2>&1; then
    noter "RÉUSSI  [$plateforme] parcours $nom"
  else
    noter "ÉCHOUÉ  [$plateforme] parcours $nom (voir $plateforme/$nom.log)"
  fi
}

# Lit la hiérarchie affichée et vérifie libellés et cibles (≥ 44 points); densité : pixels par point.
hierarchie() {
  local plateforme=$1 appareil=$2 nom=$3 densite=$4
  "$MAESTRO" --device "$appareil" hierarchy >"$SORTIES/$plateforme/hierarchie-$nom.json" 2>/dev/null
  controler "[$plateforme] accessibilité $nom (libellés, cibles ≥ 44 pt)" \
    node "$ICI/outils/verifier-hierarchie-maestro.mjs" "$SORTIES/$plateforme/hierarchie-$nom.json" "$densite"
}

# Aucun marqueur de santé en clair dans un répertoire (ou un fichier) copié de l'appareil.
sans_clair() {
  local chemin=$1 marqueur
  # LC_ALL=C partout où l'on cherche dans le stockage : en UTF-8, grep abandonne une base SQLite aux octets
  # invalides et ne trouve rien — un « aucun texte en clair » vrai par défaut. En C, il compare les octets.
  for marqueur in "$(donnee marqueurs.usager)" "$(donnee marqueurs.consigne)" "$(donnee marqueurs.brouillon)" \
      "$(donnee marqueurs.noteHorsLigne)"; do
    if LC_ALL=C grep -r -a -q -F "$marqueur" "$chemin"; then echo "en clair : $marqueur"; return 1; fi
  done
}

# La doublure a reçu la note hors ligne une fois, à son heure de saisie, antérieure à sa réception.
saisie_recue() {
  doublure GET etat | node -e '
    const etat = JSON.parse(require("fs").readFileSync(0, "utf8"));
    // Le clavier Android peut redoubler le dernier mot saisi par Maestro (suggestion validée à la perte du focus) :
    // la note se reconnaît à son début; ce qui est éprouvé ici est son unicité et son heure de saisie.
    const notes = etat.saisies.filter((s) => s.note && s.note.resume.startsWith(process.argv[1]));
    if (notes.length !== 1) throw new Error(`${notes.length} note(s) reçue(s)`);
    if (!(Date.parse(notes[0].saisieA) < Date.parse(notes[0].recueA))) throw new Error("heure de saisie perdue");
    console.log(JSON.stringify(notes[0]));' "$(donnee marqueurs.noteHorsLigne)"
}

# La réponse écrite dans le fil à deux (parcours 10) est arrivée une fois à la doublure.
# TH-03 : le changement d'état fait hors ligne arrive une fois, avec son motif.
transition_recue() {
  doublure GET etat | node -e '
    const etat = JSON.parse(require("fs").readFileSync(0, "utf8"));
    const recues = etat.transitions.filter((t) => t.tache === "t-retard" && t.code === "reporter");
    if (recues.length !== 1) throw new Error(`${recues.length} changement(s) reçu(s)`);
    if (!(recues[0].motif ?? "").startsWith(process.argv[1])) throw new Error(`motif : ${recues[0].motif}`);' \
    "$(donnee marqueurs.motifHorsLigne)"
}

reponse_recue() {
  doublure GET etat | node -e '
    const etat = JSON.parse(require("fs").readFileSync(0, "utf8"));
    const recues = etat.messages.filter((m) => m.fil === "f-a-deux" && (m.texte ?? "").startsWith(process.argv[1]));
    if (recues.length !== 1) throw new Error(`${recues.length} réponse(s) reçue(s)`);' "Je serai chez Mme Tremblay"
}

# US-626 : ce que la doublure a reçu du parcours, seule confirmation depuis sa remise à zéro. « trace » : tracé d'au
# moins 5 segments, sans enveloppe; « nom » : ni tracé ni enveloppe; « position » : coordonnées relevées;
# « vinasign » : l'enveloppe nommée est signée au simulateur, et la session refusée d'abord a été annulée.
preuve_recue() {
  doublure GET etat | node -e '
    const etat = JSON.parse(require("fs").readFileSync(0, "utf8"));
    const recues = etat.confirmations;
    if (recues.length !== 1) throw new Error(`${recues.length} confirmation(s) reçue(s)`);
    const preuve = recues[0].preuve ?? {};
    const signature = preuve.signature;
    const enveloppes = Object.values(etat.enveloppes);
    const attendus = {
      trace: () => signature && /^M \d+ \d+( L \d+ \d+){5,}/.test(signature.trace ?? "") && !signature.enveloppe,
      nom: () => signature && signature.trace === null && !signature.enveloppe,
      position: () => typeof preuve.position?.latitude === "number" && preuve.position.indisponible === null,
      vinasign: () => signature?.trace === null && enveloppes.some((e) => e.enveloppe === signature.enveloppe
        && e.statut === "SIGNEE") && enveloppes.some((e) => e.statut === "ANNULEE"),
    };
    if (!attendus[process.argv[1]]()) throw new Error(JSON.stringify(recues[0]));
    console.log(JSON.stringify(recues[0]));' "$1"
}

# US-626 : la confirmation avec preuve (critère 7.6) — tracé, nom tapé, position, session VinaSign simulée —, la
# doublure remise à zéro avant chaque parcours (le service confirmé par l'un ne l'est plus pour le suivant).
confirmation_avec_preuve() {
  local plateforme=$1 appareil=$2 racine=$3 densite=$4 paire parcours attendu
  for paire in 15-preuve-signature-tracee:trace 16-preuve-nom-tape:nom 17-preuve-geolocalisation:position \
      18-preuve-session-vinasign:vinasign; do
    parcours=${paire%%:*} attendu=${paire##*:}
    doublure POST reinitialiser >/dev/null
    jouer "$plateforme" "$appareil" "$parcours.yaml" "RACINE=$racine"
    controler "[$plateforme] US-626 $parcours : preuve reçue ($attendu)" preuve_recue "$attendu"
  done
  hierarchie "$plateforme" "$appareil" preuve-confirmee "$densite"
}

# US-644 : la doublure a reçu une invitation puis une réémission, toutes deux en personne; son état n'en garde aucun
# secret hors de « secretsEmis ».
remises_recues() {
  doublure GET etat | node -e '
    const etat = JSON.parse(require("fs").readFileSync(0, "utf8"));
    const gestes = etat.remises.map((r) => `${r.geste}:${r.lien}:${r.code}`);
    const attendus = ["INVITER_AU_PORTAIL:EN_PERSONNE:EN_PERSONNE", "REEMETTRE_L_INVITATION:EN_PERSONNE:EN_PERSONNE"];
    if (JSON.stringify(gestes) !== JSON.stringify(attendus)) throw new Error(JSON.stringify(gestes));
    const texte = JSON.stringify(etat.remises);
    if (etat.secretsEmis.some((s) => texte.includes(s.code) || texte.includes(s.jeton))) throw new Error("secret retenu");
    console.log(gestes.join(" "));'
}

# US-644 : aucun code ni jeton montré n'est écrit dans le stockage de l'application (copié dans $1).
secrets_absents() {
  local chemin=$1 secret
  for secret in $(doublure GET etat | node -e '
      const etat = JSON.parse(require("fs").readFileSync(0, "utf8"));
      console.log(etat.secretsEmis.flatMap((s) => [s.code, s.jeton]).join("\n"));'); do
    if LC_ALL=C grep -r -a -q -F "$secret" "$chemin"; then echo "secret écrit : $secret"; return 1; fi
  done
}

# US-644 : la remise de l'invitation au portail en personne (parcours 19), puis hors ligne (parcours 20).
remise_en_personne() {
  local plateforme=$1 appareil=$2 racine=$3 densite=$4
  doublure POST reinitialiser >/dev/null
  jouer "$plateforme" "$appareil" 19-remise-de-l-invitation-en-personne.yaml "RACINE=$racine"
  controler "[$plateforme] RP-M-01 à 03 : invitation puis réémission reçues en personne, sans secret retenu" remises_recues
  hierarchie "$plateforme" "$appareil" remise-en-personne "$densite"
}

# Les écrans de l'intervenante (US-589 à US-593, US-597) : les cinq onglets ouverts à la doublure le temps des
# parcours 10 à 12.
ecrans_de_l_intervenante() {
  local plateforme=$1 appareil=$2 racine=$3 densite=$4
  doublure POST reinitialiser >/dev/null
  doublure POST navigation "$(node -e 'console.log(JSON.stringify({ onglets: require(process.argv[1]).equipe.onglets }))' \
    "$ICI/.maestro/donnees/demonstration.json")" >/dev/null
  jouer "$plateforme" "$appareil" 10-ecrans-de-l-intervenante.yaml "RACINE=$racine"
  controler "[$plateforme] IN-04 réponse reçue une fois dans son fil" reponse_recue
  hierarchie "$plateforme" "$appareil" journee "$densite"
  # US-597 : la doublure coupée (une requête sans réponse, comme un réseau absent), sur les deux plateformes.
  doublure POST hors-ligne '{"actif":true}' >/dev/null
  jouer "$plateforme" "$appareil" 11-taches-hors-ligne.yaml "MOTIF=$(donnee marqueurs.motifHorsLigne)"
  doublure POST hors-ligne '{"actif":false}' >/dev/null
  jouer "$plateforme" "$appareil" 12-taches-au-retour-du-reseau.yaml
  controler "[$plateforme] TH-03 changement reçu une fois, avec son motif" transition_recue
  doublure POST navigation '{"onglets":null}' >/dev/null
}

# ---------------------------------------------------------------------------------------------------------- iOS
demontrer_sur_ios() {
  local udid; udid=$(xcrun simctl list devices available -j | node -e '
    const l = JSON.parse(require("fs").readFileSync(0, "utf8")).devices;
    const a = Object.values(l).flat().find((d) => d.name === process.argv[1]);
    if (!a) process.exit(1); console.log(a.udid);' "$APPAREIL_IOS") || { noter "ÉCHOUÉ  [ios] simulateur « $APPAREIL_IOS » absent"; return; }
  demarrer_metro
  xcrun simctl boot "$udid" 2>/dev/null; xcrun simctl bootstatus "$udid" -b >/dev/null
  local app="$ICI/ios/build/Build/Products/Debug-iphonesimulator/VINATLSOIN.app"
  if [[ ! -d "$app" || -n "$RECONSTRUIRE" ]]; then
    (cd "$ICI/ios" && xcodebuild -workspace VINATLSOIN.xcworkspace -scheme VINATLSOIN -configuration Debug \
      -sdk iphonesimulator -derivedDataPath build ARCHS="$(uname -m)" ONLY_ACTIVE_ARCH=NO \
      CODE_SIGNING_ALLOWED=NO build) >"$SORTIES/xcodebuild.log" 2>&1 \
      || { noter "ÉCHOUÉ  [ios] construction : $(grep -m1 -A1 'error:' "$SORTIES/xcodebuild.log" | tr -s ' \n' ' ')"; return; }
  fi
  xcrun simctl install "$udid" "$app"
  noter "[ios] $APPAREIL_IOS ($udid), $(xcrun simctl list runtimes | grep -m1 -o 'iOS [0-9.]*')"
  mkdir -p "$SORTIES/ios"
  local gere=com.apple.configuration.managed
  local donnees_app; local racine="http://localhost:$PORT_API"
  # AppConfig dépose ses valeurs dans NSUserDefaults sous cette clé : c'est elle que la console MDM écrirait.
  gerer() { xcrun simctl spawn "$udid" defaults write "$PAQUET" "$gere" -dict "$@"; }
  oublier() { xcrun simctl spawn "$udid" defaults delete "$PAQUET" "$gere" 2>/dev/null; true; }

  jouer ios "$udid" 00-remise-a-zero.yaml
  gerer racineApi "$(donnee configurationGeree.racineApiImposee)"
  jouer ios "$udid" 05-serveur-impose.yaml
  gerer racineApi "$(donnee configurationGeree.racineApiRefusee)"
  jouer ios "$udid" 05-serveur-refuse.yaml
  oublier

  doublure POST reinitialiser >/dev/null
  jouer ios "$udid" 01-connexion-et-tournee.yaml "RACINE=$racine"
  hierarchie ios "$udid" fiche-de-visite 1
  jouer ios "$udid" 02-brouillon-repris.yaml
  donnees_app=$(xcrun simctl get_app_container "$udid" "$PAQUET" data)
  controler "[ios] AP-04 coffre de tournée présent, chiffré (aucun marqueur en clair)" \
    bash -c "LC_ALL=C grep -r -a -q 'telesoin.tournee.' '$donnees_app/Library' && ! LC_ALL=C grep -r -a -q 'telesoin.tournee.cle' '$donnees_app/Library'"
  controler "[ios] AP-04 aucun texte de santé en clair dans le conteneur" sans_clair "$donnees_app"

  # Le simulateur iOS n'a pas de mode avion : la doublure ferme chaque connexion sans répondre.
  doublure POST hors-ligne '{"actif":true}' >/dev/null
  jouer ios "$udid" 03-saisie-hors-ligne.yaml
  controler "[ios] AP-06 note hors ligne gardée chiffrée" sans_clair "$donnees_app"
  doublure POST hors-ligne '{"actif":false}' >/dev/null
  jouer ios "$udid" 04-retour-du-reseau.yaml
  controler "[ios] AP-07 note reçue une fois, à son heure de saisie" saisie_recue

  gerer ordreDEffacement "$(donnee configurationGeree.ordreDEffacement)"
  jouer ios "$udid" 06-effacement-selectif.yaml RELANCER=oui
  controler "[ios] MG-04 coffre de tournée effacé" bash -c "! LC_ALL=C grep -r -a -q 'telesoin.tournee.' '$donnees_app/Library'"
  for orientation in PORTRAIT LANDSCAPE_LEFT; do
    SUFFIXE=-$orientation jouer ios "$udid" 07-orientation-connexion.yaml "ORIENTATION=$orientation" "NOM=$orientation"
    hierarchie ios "$udid" "connexion-$orientation" 1
  done
  jouer ios "$udid" 06-reconnexion-apres-effacement.yaml "RACINE=$racine"
  for orientation in PORTRAIT LANDSCAPE_LEFT; do
    SUFFIXE=-$orientation jouer ios "$udid" 07-orientation-tournee.yaml "ORIENTATION=$orientation" "NOM=$orientation"
    hierarchie ios "$udid" "tournee-$orientation" 1
  done
  oublier
  ecrans_de_l_intervenante ios "$udid" "$racine" 1
  confirmation_avec_preuve ios "$udid" "$racine" 1
  remise_en_personne ios "$udid" "$racine" 1
  xcrun simctl spawn "$udid" log show --last 15m --predicate 'process == "VINATLSOIN"' >"$SORTIES/ios/journal.log" 2>&1
}

# ------------------------------------------------------------------------------------------------------ Android
demontrer_sur_android() {
  local serie
  serie=$("$ADB" devices | awk '/^emulator-.*device$/ {print $1; exit}')
  if [[ -z "$serie" ]]; then
    "$SDK/emulator/emulator" -avd "$AVD" -no-snapshot-save -no-boot-anim -no-audio >"$SORTIES/emulateur.log" 2>&1 &
    "$ADB" wait-for-device
    serie=$("$ADB" devices | awk '/^emulator-/ {print $1; exit}')
  fi
  until [[ "$("$ADB" -s "$serie" shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; do sleep 3; done
  local apk="$ICI/android/app/build/outputs/apk/debug/app-debug.apk"
  local paquet_js="$ICI/android/app/src/main/assets/index.android.bundle"
  if [[ ! -f "$apk" || ! -f "$paquet_js" || -n "$RECONSTRUIRE" ]]; then
    local abi; abi=$("$ADB" -s "$serie" shell getprop ro.product.cpu.abi | tr -d '\r')
    # Le code JavaScript est embarqué dans l'APK : en mode avion, l'application ne joint plus Metro, et la
    # construction de développement se rabat alors sur ce paquet — comme le ferait la version livrée.
    mkdir -p "$(dirname "$paquet_js")"
    (cd "$ICI" && npx expo export:embed --platform android --dev false --entry-file index.ts \
      --bundle-output "$paquet_js" --assets-dest android/app/src/main/res) >"$SORTIES/paquet-js.log" 2>&1 \
      || { noter "ÉCHOUÉ  [android] paquet JavaScript (voir paquet-js.log)"; return; }
    (cd "$ICI/android" && JAVA_HOME=$(/usr/libexec/java_home -v 17) ./gradlew app:assembleDebug \
      -PreactNativeArchitectures="$abi" --console=plain) >"$SORTIES/gradle.log" 2>&1 \
      || { noter "ÉCHOUÉ  [android] construction ($(grep -m1 -A2 'What went wrong' "$SORTIES/gradle.log" | tail -1))"; return; }
  fi
  "$ADB" -s "$serie" install -r "$apk" >/dev/null
  # Un émulateur logiciel sur un poste chargé affiche « … ne répond pas » : on attend, comme le ferait la personne.
  local adb_serie="$ADB -s $serie"
  ( while true; do
      if $adb_serie shell dumpsys window 2>/dev/null | grep -q 'mCurrentFocus=.*Application Not Responding'; then
        local b; b=$($adb_serie exec-out uiautomator dump /dev/tty 2>/dev/null \
          | grep -o 'resource-id="android:id/aerr_wait"[^>]*bounds="[^"]*"' | grep -o '\[[0-9]*,[0-9]*\]' | head -1 \
          | tr -d '[]' | tr ',' ' ')
        [[ -n "$b" ]] && $adb_serie shell input tap $b && echo "$(date +%T) $b" >>"$SORTIES/android-anr.log"
      fi
      sleep 4
    done ) &
  PID_VEILLE=$!
  for echelle in window_animation_scale transition_animation_scale animator_duration_scale; do
    "$ADB" -s "$serie" shell settings put global "$echelle" 0
  done
  # Aucune redirection vers Metro : l'application lit le paquet JavaScript embarqué.
  "$ADB" -s "$serie" reverse --remove-all >/dev/null 2>&1
  noter "[android] $AVD ($serie), Android $("$ADB" -s "$serie" shell getprop ro.build.version.release | tr -d '\r') (API $("$ADB" -s "$serie" shell getprop ro.build.version.sdk | tr -d '\r'))"
  mkdir -p "$SORTIES/android"
  local densite; densite=$("$ADB" -s "$serie" shell wm density | awk '{d=$NF} END {print d/160}')
  # L'émulateur joint l'hôte par 10.0.2.2 : ce chemin passe par son réseau, que le mode avion coupe vraiment.
  local racine="http://10.0.2.2:$PORT_API"
  if [[ "${PARCOURS:-tous}" == remise ]]; then
    avion() { "$ADB" -s "$serie" shell cmd connectivity airplane-mode "$1"; }
    avion disable
    remise_en_personne android "$serie" "$racine" "$densite"
    avion enable
    jouer android "$serie" 20-remise-hors-ligne.yaml
    avion disable
    local copie="$SORTIES/android/stockage-remise"
    sleep 3; mkdir -p "$copie"
    "$ADB" -s "$serie" exec-out run-as "$PAQUET" tar -c databases shared_prefs files 2>/dev/null | tar -x -C "$copie" 2>/dev/null
    controler "[android] RP-M-05 : aucun code ni jeton dans le stockage de l'application" secrets_absents "$copie"
    kill "$PID_VEILLE" 2>/dev/null
    return
  fi
  if [[ "${PARCOURS:-tous}" == preuve ]]; then
    avion() { "$ADB" -s "$serie" shell cmd connectivity airplane-mode "$1"; }
    avion disable
    confirmation_avec_preuve android "$serie" "$racine" "$densite"
    kill "$PID_VEILLE" 2>/dev/null
    return
  fi
  local restrictions="/data/system/users/0/res_$PAQUET.xml"
  # Ce que DevicePolicyManager.setApplicationRestrictions écrit pour une console MDM, écrit ici en root.
  gerer() {
    local entrees="" cle valeur
    while (($#)); do cle=$1 valeur=$2; shift 2
      entrees+="<entry key=\"$cle\" type=\"s\">$valeur</entry>"; done
    "$ADB" -s "$serie" root >/dev/null; "$ADB" -s "$serie" wait-for-device
    printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><restrictions>%s</restrictions>" "$entrees" \
      | "$ADB" -s "$serie" shell "cat > $restrictions && chown system:system $restrictions && chmod 600 $restrictions && restorecon $restrictions"
  }
  oublier() { "$ADB" -s "$serie" shell rm -f "$restrictions"; }
  # Copie le conteneur de l'application dans stockage-<étape> (gardé pour l'examen), lié en « stockage ».
  lire_le_stockage() {
    local copie="$SORTIES/android/stockage-$1"
    # AsyncStorage écrit sur un fil d'arrière-plan : un court délai laisse la dernière écriture aboutir.
    sleep 3
    rm -rf "$copie"; mkdir -p "$copie"
    "$ADB" -s "$serie" exec-out run-as "$PAQUET" tar -c databases shared_prefs files 2>/dev/null \
      | tar -x -C "$copie" 2>/dev/null
    rm -f "$SORTIES/android/stockage"; ln -s "$copie" "$SORTIES/android/stockage"
    LC_ALL=C grep -r -a -o -h 'telesoin\.[a-z.-]*' "$copie/databases" "$copie/shared_prefs" 2>/dev/null \
      | sort -u | sed "s/^/[$1] clé : /" >>"$SORTIES/controles.log"
  }
  avion() { "$ADB" -s "$serie" shell cmd connectivity airplane-mode "$1"; }

  # Une passe interrompue peut avoir laissé le mode avion : on repart toujours avec le réseau.
  avion disable
  jouer android "$serie" 00-remise-a-zero.yaml
  gerer racineApi "$(donnee configurationGeree.racineApiImposee)"
  jouer android "$serie" 05-serveur-impose.yaml
  gerer racineApi "$(donnee configurationGeree.racineApiRefusee)"
  jouer android "$serie" 05-serveur-refuse.yaml
  oublier

  doublure POST reinitialiser >/dev/null
  jouer android "$serie" 01-connexion-et-tournee.yaml "RACINE=$racine"
  hierarchie android "$serie" fiche-de-visite "$densite"
  jouer android "$serie" 02-brouillon-repris.yaml
  lire_le_stockage apres-brouillon
  controler "[android] AP-04 coffre de tournée présent, chiffré; clé hors d'AsyncStorage" \
    bash -c "LC_ALL=C grep -r -a -q 'telesoin.tournee.' '$SORTIES/android/stockage/databases/' && ! LC_ALL=C grep -r -a -q 'telesoin.tournee.cle' '$SORTIES/android/stockage/databases/'"
  controler "[android] AP-04 clé du coffre au magasin de SecureStore (chiffrée par le Keystore)" \
    env LC_ALL=C grep -r -q 'telesoin.tournee.cle' "$SORTIES/android/stockage/shared_prefs/"
  controler "[android] AP-04 aucun texte de santé en clair dans le stockage" sans_clair "$SORTIES/android/stockage/"

  avion enable
  jouer android "$serie" 03-saisie-hors-ligne.yaml
  lire_le_stockage hors-ligne
  controler "[android] AP-06 note hors ligne gardée chiffrée" sans_clair "$SORTIES/android/stockage/"
  avion disable
  jouer android "$serie" 04-retour-du-reseau.yaml
  controler "[android] AP-07 note reçue une fois, à son heure de saisie" saisie_recue

  gerer ordreDEffacement "$(donnee configurationGeree.ordreDEffacement)"
  jouer android "$serie" 06-effacement-selectif.yaml RELANCER=non
  lire_le_stockage apres-effacement
  controler "[android] MG-04 coffre de tournée et sa clé effacés" bash -c "! LC_ALL=C grep -r -a -q 'telesoin.tournee.' '$SORTIES/android/stockage/'"
  for orientation in PORTRAIT LANDSCAPE_LEFT; do
    SUFFIXE=-$orientation jouer android "$serie" 07-orientation-connexion.yaml "ORIENTATION=$orientation" "NOM=$orientation"
    hierarchie android "$serie" "connexion-$orientation" "$densite"
  done
  jouer android "$serie" 06-reconnexion-apres-effacement.yaml "RACINE=$racine"
  for orientation in PORTRAIT LANDSCAPE_LEFT; do
    SUFFIXE=-$orientation jouer android "$serie" 07-orientation-tournee.yaml "ORIENTATION=$orientation" "NOM=$orientation"
    hierarchie android "$serie" "tournee-$orientation" "$densite"
  done
  jouer android "$serie" 08-photo-sans-permission.yaml
  oublier
  ecrans_de_l_intervenante android "$serie" "$racine" "$densite"
  confirmation_avec_preuve android "$serie" "$racine" "$densite"
  remise_en_personne android "$serie" "$racine" "$densite"
  "$ADB" -s "$serie" logcat -d >"$SORTIES/android/logcat.log" 2>&1
  kill "$PID_VEILLE" 2>/dev/null
}

preparer_les_projets
demarrer_les_services
case "$PLATEFORMES" in
  ios) demontrer_sur_ios ;;
  android) demontrer_sur_android ;;
  *) demontrer_sur_ios; demontrer_sur_android ;;
esac
REUSSIS=$(grep -c '^RÉUSSI' "$BILAN"); ECHOUES=$(grep -c '^ÉCHOUÉ' "$BILAN")
noter "Total : $REUSSIS réussi(s), $ECHOUES échoué(s). Résultats : $SORTIES"
[[ "$ECHOUES" == 0 ]]
