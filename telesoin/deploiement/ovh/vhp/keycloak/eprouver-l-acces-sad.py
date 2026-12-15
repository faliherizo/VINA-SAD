#!/usr/bin/env python3
"""Télésoin module SAD de VHP sur OVH — la connexion et l'accès d'un compte du royaume « vhp » (US-639, vague 4).

Suit le parcours d'un navigateur : départ de Télésoin, mot de passe et code à usage unique chez Keycloak, retour, puis
lit des adresses de Télésoin et rend leur code HTTP. Attendu : 403 quand le module SAD est inactif pour le locataire,
200 quand il est actif (ADR-0271). Se lance SUR l'hôte, qui seul lit ~/vhp/keycloak/comptes-de-demonstration.env; rien
de secret n'est affiché.

  eprouver-l-acces-sad.py <adresse de Télésoin> <établissement> <identifiant> <clé du secret TOTP> <chemin>...

Un chemin « pause:70 » attend 70 secondes, la session ouverte : le temps de changer l'état du module et de laisser
expirer la minute de cache, pour éprouver une session ouverte AVANT la désactivation.
"""
import base64
import hashlib
import hmac
import html
import http.cookiejar
import json
import pathlib
import re
import struct
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

COMPTES = pathlib.Path.home() / "vhp/keycloak/comptes-de-demonstration.env"
PAS_DU_CODE = 30


def comptes():
    lignes = (ligne.partition("=") for ligne in COMPTES.read_text().splitlines() if "=" in ligne)
    return {cle.strip(): valeur.strip().strip("'\"") for cle, _, valeur in lignes}


def code_a_usage_unique(secret):
    cle = base64.b32decode(secret + "=" * (-len(secret) % 8), casefold=True)
    empreinte = hmac.new(cle, struct.pack(">Q", int(time.time()) // PAS_DU_CODE), hashlib.sha1).digest()
    debut = empreinte[-1] & 15
    return f"{(struct.unpack('>I', empreinte[debut:debut + 4])[0] & 0x7FFFFFFF) % 1_000_000:06d}"


class Navigateur:
    def __init__(self):
        self.ouvreur = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def lire(self, adresse, champs=None):
        """Le code, l'adresse d'arrivée et le corps, redirections suivies."""
        donnees = None if champs is None else urllib.parse.urlencode(champs).encode()
        try:
            with self.ouvreur.open(adresse, donnees, timeout=30) as reponse:
                return reponse.status, reponse.url, reponse.read().decode(errors="replace")
        except urllib.error.HTTPError as erreur:
            return erreur.code, erreur.url, erreur.read().decode(errors="replace")

    def soumettre(self, page, champs):
        formulaire = re.search(r'<form[^>]*action="([^"]+)"', page)
        if not formulaire:
            sys.exit("Page de connexion inattendue : aucun formulaire.")
        return self.lire(html.unescape(formulaire.group(1)), champs)


def sans_parametres(adresse):
    """Le code et l'état du retour ne s'affichent pas."""
    return re.sub(r"(code|state|session_state)=[^&]*", r"\1=…", adresse)


def principal(arguments):
    if len(arguments) < 5:
        sys.exit(__doc__)
    telesoin, etablissement, identifiant, cle_du_secret, *chemins = arguments
    secrets = comptes()
    navigateur = Navigateur()
    code, _, corps = navigateur.lire(
        f"{telesoin}/api/session/federation/depart?" + urllib.parse.urlencode({"etablissement": etablissement}))
    if code != 200:
        sys.exit(f"Départ refusé : HTTP {code} {corps[:300]}")
    code, adresse, page = navigateur.lire(json.loads(corps)["adresse"])
    if 'name="password"' not in page:
        sys.exit(f"Page de connexion absente : HTTP {code} {sans_parametres(adresse)}")
    _, _, page = navigateur.soumettre(page, {"username": identifiant, "password": secrets["VHP_DEMO_MOT_DE_PASSE"]})
    if 'name="otp"' not in page:
        sys.exit("Le royaume n'a pas demandé le code à usage unique : connexion abandonnée.")
    code, adresse, _ = navigateur.soumettre(page, {"otp": code_a_usage_unique(secrets[cle_du_secret])})
    print(f"Retour : HTTP {code} {sans_parametres(adresse)}")
    for chemin in ("/api/session", *chemins):
        if chemin.startswith("pause:"):
            time.sleep(int(chemin.removeprefix("pause:")))
            continue
        code, _, corps = navigateur.lire(telesoin + chemin)
        print(f"{chemin} : HTTP {code} {corps[:260]}", flush=True)


if __name__ == "__main__":
    principal(sys.argv[1:])
