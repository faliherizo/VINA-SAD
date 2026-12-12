#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# VHP sur OVH — édition sûre du nginx central (~/vina-cms/nginx/prod.conf, monté en lecture seule et par fichier dans
# vina_nginx). US-639, ADR-0241.
#
# Pourquoi ce script : « sed -i » (et tout éditeur qui écrit un nouveau fichier puis le renomme) change l'inode ; le
# montage par fichier du conteneur garde l'ancien, et nginx ne voit plus les modifications. On écrit donc DANS le
# fichier existant (cat > prod.conf), après une copie datée, puis on vérifie (nginx -t) et on recharge ; en cas
# d'échec, la copie est réécrite dans le même inode et rien n'est rechargé.
#
#   bash editer-prod-conf-en-place.sh variabiliser            # vague 0, AVANT tout docker stop
#   bash editer-prod-conf-en-place.sh noms-acme <noms…>       # avant certbot : défi ACME servi par le bloc 80
#   bash editer-prod-conf-en-place.sh ajouter <fragment.conf> [<noms ACME…>]   # après l'émission du certificat
#   bash editer-prod-conf-en-place.sh remplacer-amont <ancien hôte:port> <nouvel hôte:port>
#   bash editer-prod-conf-en-place.sh remplacer <ancien texte> <nouveau texte>   # même chose, pour tout texte unique
#
# Jamais vina_nginx arrêté ni recréé : seul « nginx -s reload » est employé.
# ---------------------------------------------------------------------------
set -euo pipefail

conf="${HOME}/vina-cms/nginx/prod.conf"
copie="${conf}.avant-us-639-$(date -u +%Y%m%dT%H%M%SZ)"
tmp="$(mktemp)"
trap 'rm -f "$tmp"' EXIT

cp -p "$conf" "$copie"
mode="${1:?mode attendu : variabiliser | noms-acme | ajouter | remplacer-amont}"; shift

case "$mode" in
  # Amonts écrits en dur vers des conteneurs que la vague 0 arrête : nginx résout un nom fixe au chargement, et un
  # « nginx -s reload » (ou un redémarrage) échouerait — tous les sites du VPS avec lui — dès que le conteneur est
  # arrêté. Passés par variable, ils sont résolus à la requête (resolver 127.0.0.11 en tête de prod.conf) : un site
  # arrêté rend 502 sur ses seuls noms. Même forme que les blocs contrat, fleet, geps, pci, vinasign.
  variabiliser)
    python3 - "$conf" "$tmp" <<'PY'
import re, sys
source, cible = sys.argv[1], sys.argv[2]
# cms-backend:8090 reste en dur : vina-cms n'est pas arrêté (décision du 2026-12-12), et passer un amont par variable
# coupe la réécriture « proxy_redirect default » des en-têtes Location.
amonts = {
    "roundcube:80": "amont_webmail",
    "freelance-frontend:80": "amont_freelance",
    "assnat-web:3000": "amont_assnat_web",
    "assnat-cms:80": "amont_assnat_cms",
}
texte = open(source, encoding="utf-8").read()
total = 0
for hote, var in amonts.items():
    motif = re.compile(r"^(\s*)proxy_pass http://" + re.escape(hote) + r";", re.M)
    texte, n = motif.subn(lambda m: f"{m.group(1)}set ${var} {hote};\n{m.group(1)}proxy_pass http://${var};", texte)
    total += n
if total == 0:
    sys.exit("aucun amont en dur trouvé : déjà variabilisé ?")
open(cible, "w", encoding="utf-8").write(texte)
print(f"{total} amonts passés par variable")
PY
    ;;
  # Noms ajoutés au server_name du bloc « listen 80 » seulement : le bloc 443 qui les sert ne peut venir qu'après
  # le certificat, sinon nginx -t échoue sur un fichier de certificat absent.
  noms-acme)
    python3 - "$conf" "$tmp" "$@" <<'PY'
import sys
source, cible, *noms = sys.argv[1:]
if not noms:
    sys.exit("noms attendus")
texte = open(source, encoding="utf-8").read()
debut = texte.index("server_name ", texte.index("listen 80;"))
fin = texte.index(";", debut)
presents = set(texte[debut:fin].split())
nouveaux = [n for n in noms if n not in presents]
if not nouveaux:
    sys.exit("noms déjà présents : rien n'est fait")
open(cible, "w", encoding="utf-8").write(texte[:fin] + "".join(" " + n for n in nouveaux) + texte[fin:])
print(f"{len(nouveaux)} noms ajoutés au bloc 80")
PY
    ;;
  ajouter)
    fragment="${1:?fragment attendu}"; shift
    python3 - "$conf" "$tmp" "$fragment" "$@" <<'PY'
import sys
source, cible, fragment, *noms = sys.argv[1:]
texte = open(source, encoding="utf-8").read()
ajout = open(fragment, encoding="utf-8").read()
marque = ajout.splitlines()[0]
if marque in texte:
    sys.exit("fragment déjà présent (première ligne trouvée) : rien n'est fait")
# Noms ajoutés au server_name du bloc « listen 80 » (défi ACME, puis redirection HTTPS) : première occurrence.
if noms:
    debut = texte.index("server_name ", texte.index("listen 80;"))
    fin = texte.index(";", debut)
    presents = set(texte[debut:fin].split())
    nouveaux = [n for n in noms if n not in presents]
    texte = texte[:fin] + "".join(" " + n for n in nouveaux) + texte[fin:]
open(cible, "w", encoding="utf-8").write(texte.rstrip("\n") + "\n\n" + ajout)
PY
    ;;
  remplacer-amont|remplacer)
    ancien="${1:?}"; nouveau="${2:?}"
    python3 - "$conf" "$tmp" "$ancien" "$nouveau" <<'PY'
import sys
source, cible, ancien, nouveau = sys.argv[1:]
texte = open(source, encoding="utf-8").read()
n = texte.count(ancien)
if n == 0:
    sys.exit(f"{ancien} absent")
open(cible, "w", encoding="utf-8").write(texte.replace(ancien, nouveau))
print(f"{n} occurrences remplacées")
PY
    ;;
  *) echo "mode inconnu : $mode" >&2; exit 2 ;;
esac

cat "$tmp" > "$conf"                       # même inode : le montage du conteneur voit le nouveau contenu
if docker exec vina_nginx nginx -t; then
  docker exec vina_nginx nginx -s reload
  echo "rechargé ; copie de retour : $copie"
else
  cat "$copie" > "$conf"
  echo "nginx -t a échoué : contenu d'origine réécrit, rien n'est rechargé (copie : $copie)" >&2
  exit 1
fi
