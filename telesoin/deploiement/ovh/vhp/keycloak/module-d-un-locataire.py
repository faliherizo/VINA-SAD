#!/usr/bin/env python3
"""VHP sur OVH — état et activation d'un module pour un locataire, par la console de VHP (US-639, vague 4).

La console n'a pas encore d'écran (B-03) : ce script suit le parcours de connexion du compte d'exploitation de
démonstration (mot de passe, puis code à usage unique) et appelle la même interface qu'elle. Il se lance SUR l'hôte,
qui seul lit ~/vhp/keycloak/comptes-de-demonstration.env; rien de secret n'est affiché ni passé en argument.

  module-d-un-locataire.py <domaine des tenants> <identifiant du tenant>                       lit l'état des modules
  module-d-un-locataire.py <domaine des tenants> <identifiant du tenant> <MODULE> actif|inactif   le change, puis relit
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
import uuid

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


class Console:
    def __init__(self, domaine):
        self.adresse = f"https://console.{domaine}"
        self.temoins = http.cookiejar.CookieJar()
        self.navigateur = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.temoins))

    def connecter(self, identifiant, mot_de_passe, secret):
        page = self._page(self.adresse + "/")
        page = self._soumettre(page, {"username": identifiant, "password": mot_de_passe})
        if 'name="otp"' not in page:
            sys.exit("Le royaume n'a pas demandé le code à usage unique : connexion abandonnée.")
        self._soumettre(page, {"otp": code_a_usage_unique(secret)})

    def _page(self, adresse, donnees=None):
        try:
            with self.navigateur.open(adresse, donnees, timeout=30) as reponse:
                return reponse.read().decode()
        except urllib.error.HTTPError as erreur:
            # La racine de la console rend 404 une fois connecté : elle n'a pas d'écran, la session est ouverte.
            if erreur.code == 404 and erreur.url.startswith(self.adresse):
                return ""
            raise

    def _soumettre(self, page, champs):
        formulaire = re.search(r'<form[^>]*action="([^"]+)"', page)
        if not formulaire:
            sys.exit("Page de connexion inattendue : aucun formulaire.")
        return self._page(html.unescape(formulaire.group(1)), urllib.parse.urlencode(champs).encode())

    def appeler(self, methode, chemin, corps=None):
        entetes = {"Accept": "application/json"}
        if corps is not None:
            entetes["Content-Type"] = "application/json"
            entetes["X-XSRF-TOKEN"] = next((t.value for t in self.temoins if t.name == "XSRF-TOKEN"), "")
        demande = urllib.request.Request(f"{self.adresse}/bff/api/v1/plateforme{chemin}", method=methode,
                                         headers=entetes, data=None if corps is None else json.dumps(corps).encode())
        with self.navigateur.open(demande, timeout=30) as reponse:
            contenu = reponse.read()
        return json.loads(contenu) if contenu else None


def afficher(console, locataire):
    for module in console.appeler("GET", f"/locataires/{locataire}/modules"):
        print(json.dumps({cle: valeur for cle, valeur in module.items() if not isinstance(valeur, (list, dict))},
                         ensure_ascii=False))


def principal(arguments):
    if len(arguments) not in (2, 4) or (len(arguments) == 4 and arguments[3] not in ("actif", "inactif")):
        sys.exit(__doc__)
    domaine, locataire = arguments[0], uuid.UUID(arguments[1])
    secrets = comptes()
    console = Console(domaine)
    console.connecter("superadmin", secrets["VHP_DEMO_MOT_DE_PASSE"], secrets["VHP_TOTP_SUPERADMIN"])
    if len(arguments) == 4:
        module = urllib.parse.quote(arguments[2], safe="")
        console.appeler("PUT", f"/locataires/{locataire}/modules/{module}", {"actif": arguments[3] == "actif"})
    afficher(console, locataire)


if __name__ == "__main__":
    principal(sys.argv[1:])
