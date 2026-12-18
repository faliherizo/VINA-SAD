#!/usr/bin/env bash
# US-610 : l'application native (construction de développement Android, code JavaScript embarqué) rejouée sur
# l'émulateur contre la vraie API de la démonstration OVH, en HTTPS. Aucune doublure : la préparation, les preuves au
# serveur et le nettoyage passent par l'API publique (outils/ovh/sur-ovh.mjs); rien ne touche l'hôte.
#
# Usage : outils/ovh/rejouer-sur-ovh.sh [intervenante|usagere|proche|tous|second-facteur]
# Prérequis : un émulateur démarré (ou l'AVD $AVD, défaut TelesoinDemo), l'APK construite par
# outils/demontrer-sur-appareils.sh android (android/app/build/outputs/apk/debug/app-debug.apk) ou celle que nomme
# OVH_APK, Maestro.
# Sorties : .maestro/resultats/ovh/<horodatage>/ (hors dépôt) : bilan.txt, journaux, captures, hiérarchies.
# OVH_PLATEFORME=ios : sur le simulateur d'iPhone démarré, l'application déjà installée (construction EAS
# « simulateur-ovh », sans compte Apple : « eas build -p ios --profile simulateur-ovh », puis « simctl install »).
# OVH_ONGLETS=non : saute la lecture de la hiérarchie onglet par onglet (OM-A), pour rejouer vite les seuls parcours.
# OVH_PERSONNE : le nom que le proche doit lire (motif Maestro). Tant que l'API servie ne porte pas encore le nom
# de la personne accompagnée (US-610, D1), OVH_PERSONNE='Personne suivie .nom non communiqué.' joue le reste du parcours.
set -uo pipefail
ICI=$(cd "$(dirname "$0")/../.." && pwd)
ROLES=${1:-tous}
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
ADB="$SDK/platform-tools/adb"
MAESTRO=${MAESTRO:-$HOME/.maestro/bin/maestro}
AVD=${AVD:-TelesoinDemo}
PAQUET=ca.vinaitsolution.telesoin
DONNEES="$ICI/.maestro/donnees/ovh.json"
SORTIES="$ICI/.maestro/resultats/ovh/$(date +%Y%m%d-%H%M%S)"
BILAN="$SORTIES/bilan.txt"
OUTIL="$ICI/outils/ovh/sur-ovh.mjs"
export OVH_SORTIES="$SORTIES"
mkdir -p "$SORTIES"
export LANG=en_US.UTF-8

donnee() { node -e "const d=require(process.argv[1]); console.log(process.argv[2].split('.').reduce((o,k)=>o[k],d))" \
  "$DONNEES" "$1"; }
noter() { echo "$*" | tee -a "$BILAN"; }
controler() {
  local nom=$1; shift
  if "$@" >>"$SORTIES/controles.log" 2>&1; then noter "RÉUSSI  $nom"; else noter "ÉCHOUÉ  $nom"; fi
}

# ------------------------------------------------------------------------------------------------- appareil
if [[ ${OVH_PLATEFORME:-android} == ios ]]; then
  SERIE=$(xcrun simctl list devices booted | grep -oE '[0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}' | head -1)
  [[ -n "$SERIE" ]] || { noter "ÉCHOUÉ  aucun simulateur d'iPhone démarré"; exit 1; }
  xcrun simctl get_app_container "$SERIE" "$PAQUET" >/dev/null 2>&1 \
    || { noter "ÉCHOUÉ  application absente du simulateur $SERIE"; exit 1; }
  # La hiérarchie d'iOS est déjà en points.
  DENSITE=1
  # Juste après le démarrage du simulateur, ou machine chargée, le pilote XCTest de Maestro dépasse son délai par
  # défaut : le premier parcours (la connexion) échoue alors et entraîne tous les suivants.
  export MAESTRO_DRIVER_STARTUP_TIMEOUT=${MAESTRO_DRIVER_STARTUP_TIMEOUT:-240000}
  trap 'node "$OUTIL" nettoyer >>"$SORTIES/controles.log" 2>&1' EXIT
  noter "[ios] $(xcrun simctl list devices booted | grep "$SERIE" | sed 's/^ *//')"
else
SERIE=$("$ADB" devices | awk '/^emulator-.*device$/ {print $1; exit}')
if [[ -z "$SERIE" ]]; then
  "$SDK/emulator/emulator" -avd "$AVD" -no-snapshot-save -no-boot-anim -no-audio >"$SORTIES/emulateur.log" 2>&1 &
  "$ADB" wait-for-device
  SERIE=$("$ADB" devices | awk '/^emulator-/ {print $1; exit}')
fi
until [[ "$("$ADB" -s "$SERIE" shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; do sleep 3; done
# OVH_APK : l'APK à éprouver, par exemple celle de livraison (outils/construire-apk.sh livraison), qui sera publiée.
APK="${OVH_APK:-$ICI/android/app/build/outputs/apk/debug/app-debug.apk}"
[[ -f "$APK" ]] || { noter "ÉCHOUÉ  APK absente : $APK (outils/demontrer-sur-appareils.sh android la construit)"; exit 1; }
# Une APK signée d'une autre clé (développement contre livraison) est refusée en mise à jour : Android garderait
# l'ancienne, et la passe éprouverait une application qui n'est pas celle qu'on croit. On la retire d'abord.
if ! POSE=$("$ADB" -s "$SERIE" install -r "$APK" 2>&1); then
  grep -q INSTALL_FAILED_UPDATE_INCOMPATIBLE <<<"$POSE" \
    || { noter "ÉCHOUÉ  installation de $APK : $(tail -1 <<<"$POSE")"; exit 1; }
  "$ADB" -s "$SERIE" uninstall "$PAQUET" >/dev/null
  "$ADB" -s "$SERIE" install "$APK" >/dev/null || { noter "ÉCHOUÉ  installation de $APK après retrait"; exit 1; }
fi
# Une configuration gérée laissée par la démonstration sur doublure (ordre d'effacement, serveur imposé) fausserait
# la passe : l'émulateur est rendu sans console MDM.
"$ADB" -s "$SERIE" root >/dev/null 2>&1 && "$ADB" -s "$SERIE" wait-for-device
"$ADB" -s "$SERIE" shell rm -f "/data/system/users/0/res_$PAQUET.xml"
"$ADB" -s "$SERIE" reverse --remove-all >/dev/null 2>&1
for echelle in window_animation_scale transition_animation_scale animator_duration_scale; do
  "$ADB" -s "$SERIE" shell settings put global "$echelle" 0
done
# Un émulateur logiciel sur un poste chargé affiche « … ne répond pas » : on attend, comme le ferait la personne.
( while true; do
    if "$ADB" -s "$SERIE" shell dumpsys window 2>/dev/null | grep -q 'mCurrentFocus=.*Application Not Responding'; then
      b=$("$ADB" -s "$SERIE" exec-out uiautomator dump /dev/tty 2>/dev/null \
        | grep -o 'resource-id="android:id/aerr_wait"[^>]*bounds="[^"]*"' | grep -o '\[[0-9]*,[0-9]*\]' | head -1 \
        | tr -d '[]' | tr ',' ' ')
      [[ -n "$b" ]] && "$ADB" -s "$SERIE" shell input tap $b && echo "$(date +%T) $b" >>"$SORTIES/anr.log"
    fi
    sleep 4
  done ) &
VEILLE=$!
trap 'kill $VEILLE 2>/dev/null; node "$OUTIL" nettoyer >>"$SORTIES/controles.log" 2>&1' EXIT
DENSITE=$("$ADB" -s "$SERIE" shell wm density | awk '{d=$NF} END {print d/160}')
noter "[android] $AVD ($SERIE), Android $("$ADB" -s "$SERIE" shell getprop ro.build.version.release | tr -d '\r'), densité $DENSITE"
fi

# ------------------------------------------------------------------------------------------------ préparation
# La passe du second facteur ne touche aucune visite : elle n'en planifie pas.
if [[ $ROLES == second-facteur ]]; then
  EXECUTION=$(node -e "console.log(Date.now().toString(36).toUpperCase())") VISITE_PASSEE="" VISITE_A_VENIR="00:00"
else
  node "$OUTIL" preparer >"$SORTIES/preparation.env" 2>>"$SORTIES/controles.log" \
    || { noter "ÉCHOUÉ  préparation (planification des visites)"; exit 1; }
  # shellcheck disable=SC1091
  source "$SORTIES/preparation.env"
fi
DEMAIN=$(node -e "console.log(new Intl.DateTimeFormat('en-CA',{timeZone:'America/Toronto'}).format(new Date(Date.now()+864e5)))")
noter "[ovh] $(donnee racine), version servie : $(node "$OUTIL" version 2>&1)"
# « 10 h », « 10 h 30 » : l'heure telle que l'accueil de l'usagère la dit.
# L'accueil de la personne dit l'heure « vers » la demi-heure (ConsulterMesProchainesVisites) : 10:15 s'y lit « 10 h ».
HEURE_A_VENIR=$(node -e "const [h,m]=process.argv[1].split(':').map(Number); const d=m<30?0:30; console.log(d ? h+' h '+d : h+' h')" "$VISITE_A_VENIR")
noter "[ovh] exécution $EXECUTION; visite passée $VISITE_PASSEE, à venir $VISITE_A_VENIR"
COMMUNS=(-e "RACINE=$(donnee racine)" -e "PREFIXE=$(donnee prefixe)$EXECUTION" -e "VISITE_PASSEE=$VISITE_PASSEE"
  -e "VISITE_A_VENIR=$VISITE_A_VENIR" -e "DEMAIN=$DEMAIN" -e "HEURE_A_VENIR=$HEURE_A_VENIR"
  -e "PERSONNE=${OVH_PERSONNE:-$(donnee proche.personne)}")

jouer() {
  local parcours=$1; shift
  local nom; nom=$(basename "$parcours" .yaml)${SUFFIXE:-}
  if "$MAESTRO" --device "$SERIE" test "${COMMUNS[@]}" "$@" --format junit --output "$SORTIES/junit-$nom.xml" \
      --test-output-dir "$SORTIES/$nom" "$ICI/.maestro/ovh/$parcours" >"$SORTIES/$nom.log" 2>&1; then
    noter "RÉUSSI  parcours $nom"
  else
    noter "ÉCHOUÉ  parcours $nom (voir $nom.log)"
    return 1
  fi
}
# Chaque onglet du rôle, session ouverte : la hiérarchie affichée est lue (nom accessible, cible ≥ 44 points, 8 points
# entre deux cibles — donc aucune cible posée sur une autre). Un onglet qui ne s'est pas ouvert n'est pas lu : la
# hiérarchie serait celle d'un autre écran, et sa réussite un faux témoignage.
onglets() {
  local role=$1; shift
  [[ ${OVH_ONGLETS:-oui} == non ]] && { noter "NON LU  OM-A [$role] : lecture des onglets écartée (OVH_ONGLETS=non)"; return; }
  local onglet
  for onglet in "$@"; do
    SUFFIXE="-$role-$onglet" jouer 90-onglet.yaml -e "ONGLET=$onglet" \
      || { noter "NON LU  OM-A [$role] « $onglet » : l'onglet ne s'est pas ouvert"; continue; }
    "$MAESTRO" --device "$SERIE" hierarchy >"$SORTIES/hierarchie-$role-$onglet.json" 2>/dev/null
    controler "OM-A [$role] accessibilité « $onglet » (libellés, cibles ≥ 44 pt, écart ≥ 8 pt)" \
      node "$ICI/outils/verifier-hierarchie-maestro.mjs" "$SORTIES/hierarchie-$role-$onglet.json" "$DENSITE"
  done
}
verifier() { controler "preuves au serveur ($1)" node "$OUTIL" verifier "$1"; }
deconnecter() { SUFFIXE="-$1" jouer 99-se-deconnecter.yaml; }

if [[ $ROLES == tous || $ROLES == intervenante ]]; then
  for parcours in 20-intervenante-sur-ovh 23-intervenante-visite 24-intervenante-taches 25-intervenante-messages; do
    jouer "$parcours.yaml"
  done
  verifier intervenante
  onglets intervenante "Ma journée" "Ma tournée" "Mes tâches" "Messages de l'équipe" "Mon compte"
  deconnecter intervenante
fi
if [[ $ROLES == tous || $ROLES == usagere ]]; then
  jouer 21-usagere-sur-ovh.yaml
  jouer 26-usagere-appel-video.yaml
  verifier usagere
  onglets usagere "Accueil" "Mes mesures" "Messages" "Ma santé" "Mes fiches et questionnaires" "Mon compte"
  deconnecter usagere
fi
if [[ $ROLES == tous || $ROLES == proche ]]; then
  jouer 22-proche-sur-ovh.yaml
  verifier proche
  onglets proche "Accueil" "Messages" "Mon compte"
  deconnecter proche
fi
# Le second facteur (OM-F) : passe à part, jamais dans « tous » — elle arme un facteur au compte du proche, que les
# autres parcours emploient sans lui, et consomme sept des dix essais de connexion permis par quart d'heure.
if [[ $ROLES == second-facteur ]]; then
  if node "$OUTIL" armer-le-second-facteur >>"$SORTIES/controles.log" 2>&1; then
    trap 'node "$OUTIL" desarmer-le-second-facteur >>"$SORTIES/controles.log" 2>&1; node "$OUTIL" nettoyer >>"$SORTIES/controles.log" 2>&1' EXIT
    # shellcheck disable=SC1091
    source "$SORTIES/second-facteur.env"
    jouer 27-proche-second-facteur.yaml -e "SECRET_DU_FACTEUR=$SECRET_DU_FACTEUR" -e "CODE_DE_SECOURS=$CODE_DE_SECOURS"
    controler "OM-F second facteur au serveur" node "$OUTIL" verifier-le-second-facteur
  else
    noter "ÉCHOUÉ  OM-F armement du second facteur (voir controles.log)"
  fi
  grep -h -E '^(RÉUSSI|ÉCHOUÉ)' "$SORTIES/controles.log" >"$SORTIES/preuves.txt" 2>/dev/null
  noter "Bilan : $(grep -c '^RÉUSSI' "$BILAN") réussi(s), $(grep -c '^ÉCHOUÉ' "$BILAN") échoué(s) — $SORTIES"
  ! grep -q '^ÉCHOUÉ' "$BILAN"
  exit
fi
controler "OM-J journal d'utilisation" node "$OUTIL" journal "$ROLES"
grep -h -E '^(RÉUSSI|ÉCHOUÉ)' "$SORTIES/controles.log" >"$SORTIES/preuves.txt" 2>/dev/null
noter "Bilan : $(grep -c '^RÉUSSI' "$BILAN") réussi(s), $(grep -c '^ÉCHOUÉ' "$BILAN") échoué(s) — $SORTIES"
! grep -q '^ÉCHOUÉ' "$BILAN"
