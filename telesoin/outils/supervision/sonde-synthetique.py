#!/usr/bin/env python3
"""Sonde synthétique de bout en bout de l'API (SLO-2; Devis 13.8, 14.4; ADR-0049).

Joue, comme un navigateur, le parcours que l'objectif de disponibilité de bout en bout mesure :

  1. l'instance est prête (``/actuator/health/readiness``);
  2. ouverture de session par mot de passe, puis second facteur si le compte l'exige (TOTP);
  3. lecture de la session (``GET /api/session``);
  4. fermeture de la session (``DELETE /api/session``, avec le jeton anti-rejeu).

Elle écrit sur la sortie standard, au format texte de Prometheus, ``telesoin_sonde_succes`` (1 ou 0),
la durée de chaque étape et celle du parcours — à déposer dans le répertoire du collecteur de fichiers
texte de l'exportateur de nœud, ou à pousser vers une passerelle. Code de sortie : 0 si tout a réussi.

Le compte de sonde est un accès local inventorié (ADR-0025), sans autre rôle que la lecture de sa
propre session; ses secrets viennent de l'environnement, jamais d'un fichier versionné :

  TELESOIN_SONDE_URL             adresse publique, p. ex. https://telesoin.exemple.qc.ca
  TELESOIN_SONDE_IDENTIFIANT     identifiant de connexion du compte de sonde
  TELESOIN_SONDE_MOT_DE_PASSE    son mot de passe
  TELESOIN_SONDE_TOTP            secret TOTP en base 32, si le compte a un second facteur

Uniquement la bibliothèque standard : la sonde tourne depuis deux régions, sur des hôtes minimaux.
"""

import base64
import hashlib
import hmac
import http.cookiejar
import json
import os
import struct
import sys
import time
import urllib.error
import urllib.request


def code_totp(secret_base32, instant=None, pas=30, chiffres=6):
    """Code TOTP (RFC 6238, HMAC-SHA1), comme le calcule la plateforme."""
    cle = base64.b32decode(secret_base32.upper() + "=" * (-len(secret_base32) % 8))
    compteur = int((time.time() if instant is None else instant) // pas)
    condensat = hmac.new(cle, struct.pack(">Q", compteur), hashlib.sha1).digest()
    decalage = condensat[-1] & 0x0F
    valeur = struct.unpack(">I", condensat[decalage:decalage + 4])[0] & 0x7FFFFFFF
    return str(valeur % (10 ** chiffres)).zfill(chiffres)


class Sonde:
    def __init__(self, base):
        self.base = base.rstrip("/")
        self.temoins = http.cookiejar.CookieJar()
        self.client = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.temoins))
        self.durees = {}

    def jeton_anti_rejeu(self):
        return next((t.value for t in self.temoins if t.name == "XSRF-TOKEN"), None)

    def appeler(self, etape, methode, chemin, corps=None, attendu=200):
        entetes = {"Accept": "application/json"}
        donnees = None
        if corps is not None:
            donnees = json.dumps(corps).encode("utf-8")
            entetes["Content-Type"] = "application/json"
        jeton = self.jeton_anti_rejeu()
        if jeton and methode not in ("GET", "HEAD"):
            entetes["X-XSRF-TOKEN"] = jeton
        requete = urllib.request.Request(self.base + chemin, data=donnees, headers=entetes, method=methode)
        debut = time.monotonic()
        try:
            with self.client.open(requete, timeout=10) as reponse:
                statut, contenu = reponse.status, reponse.read()
        except urllib.error.HTTPError as erreur:
            statut, contenu = erreur.code, erreur.read()
        self.durees[etape] = time.monotonic() - debut
        if statut != attendu:
            raise RuntimeError(f"{etape} : statut {statut}, attendu {attendu}")
        return json.loads(contenu) if contenu else {}


def parcourir(sonde, identifiant, mot_de_passe, secret_totp):
    sonde.appeler("disponibilite", "GET", "/actuator/health/readiness")
    session = sonde.appeler("connexion", "POST", "/api/session",
                            {"identifiant": identifiant, "motDePasse": mot_de_passe})
    if session.get("secondFacteurExige"):
        if not secret_totp:
            raise RuntimeError("second facteur exigé, TELESOIN_SONDE_TOTP absent")
        sonde.appeler("second_facteur", "POST", "/api/session/second-facteur",
                      {"code": code_totp(secret_totp), "codeDeSecours": False})
    lue = sonde.appeler("lecture", "GET", "/api/session")
    if lue.get("identifiant") != identifiant:
        raise RuntimeError("lecture : la session lue n'est pas celle du compte de sonde")
    sonde.appeler("fermeture", "DELETE", "/api/session", attendu=204)


def metriques(succes, sonde, total):
    lignes = [
        "# HELP telesoin_sonde_succes 1 si le parcours synthétique a réussi, 0 sinon (SLO-2).",
        "# TYPE telesoin_sonde_succes gauge",
        f"telesoin_sonde_succes {1 if succes else 0}",
        "# HELP telesoin_sonde_duree_secondes Durée de chaque étape du parcours synthétique.",
        "# TYPE telesoin_sonde_duree_secondes gauge",
    ]
    lignes += [f'telesoin_sonde_duree_secondes{{etape="{etape}"}} {duree:.3f}'
               for etape, duree in sonde.durees.items()]
    lignes.append(f'telesoin_sonde_duree_secondes{{etape="parcours"}} {total:.3f}')
    return "\n".join(lignes) + "\n"


def principal(environnement):
    requis = ("TELESOIN_SONDE_URL", "TELESOIN_SONDE_IDENTIFIANT", "TELESOIN_SONDE_MOT_DE_PASSE")
    manquants = [nom for nom in requis if not environnement.get(nom)]
    if manquants:
        print("Variables absentes : " + ", ".join(manquants), file=sys.stderr)
        return 2
    sonde = Sonde(environnement["TELESOIN_SONDE_URL"])
    debut = time.monotonic()
    try:
        parcourir(sonde, environnement["TELESOIN_SONDE_IDENTIFIANT"], environnement["TELESOIN_SONDE_MOT_DE_PASSE"],
                  environnement.get("TELESOIN_SONDE_TOTP"))
        succes = True
    except (RuntimeError, OSError, ValueError) as echec:
        print(f"Sonde en échec : {echec}", file=sys.stderr)
        succes = False
    sys.stdout.write(metriques(succes, sonde, time.monotonic() - debut))
    return 0 if succes else 1


if __name__ == "__main__":
    sys.exit(principal(os.environ))
