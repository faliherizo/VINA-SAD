#!/usr/bin/env python3
"""VHP sur OVH — le rôle qui fait paraître un module au portail d'une personne (US-639, vague 4).

Activer un module pour un locataire ne suffit pas : le portail ne l'offre qu'à qui tient sa permission d'entrée
(« sad.module.acceder »). Ce script crée, par l'administration locale des accès, un rôle qui ne porte qu'elle, et
l'attribue au compte « admin-tenant » de démonstration. Rejouable. Se lance SUR l'hôte, à côté de
module-d-un-locataire.py dont il reprend la connexion; rien de secret n'est affiché.

  ouvrir-un-module-a-la-personne.py <adresse du portail du tenant> <MODULE>
"""
import importlib.util
import json
import pathlib
import sys
import urllib.request

SPEC = importlib.util.spec_from_file_location("console", pathlib.Path(__file__).with_name("module-d-un-locataire.py"))
CONSOLE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CONSOLE)


class Portail(CONSOLE.Console):
    def __init__(self, adresse):
        super().__init__("")
        self.adresse = adresse.rstrip("/")

    def demander(self, methode, chemin, corps=None):
        entetes = {"Accept": "application/json", "Content-Type": "application/json",
                   "X-XSRF-TOKEN": next((t.value for t in self.temoins if t.name == "XSRF-TOKEN"), "")}
        demande = urllib.request.Request(f"{self.adresse}/bff/api/v1{chemin}", method=methode, headers=entetes,
                                         data=None if corps is None else json.dumps(corps).encode())
        with self.navigateur.open(demande, timeout=30) as reponse:
            contenu = reponse.read()
        return json.loads(contenu) if contenu else None


def principal(arguments):
    if len(arguments) != 2:
        sys.exit(__doc__)
    adresse, module = arguments
    secrets = CONSOLE.comptes()
    portail = Portail(adresse)
    portail.connecter("admin-tenant", secrets["VHP_DEMO_MOT_DE_PASSE"], secrets["VHP_TOTP_ADMIN_TENANT"])
    code = f"ACCES_{module}"
    role = next((r["id"] for r in portail.demander("GET", "/acces/roles") if r["code"] == code), None)
    if role is None:
        role = portail.demander("POST", "/acces/roles", {"code": code, "libelle": f"Accès au module {module}",
                                                         "permissions": [f"{module.lower()}.module.acceder"]})["id"]
    personne = portail.demander("GET", "/moi/contexte")["utilisateur"]
    portail.demander("PUT", f"/acces/attributions/{personne}/{role}", {"fin": None})
    print("Modules offerts :", ", ".join(m["code"] for m in portail.demander("GET", "/moi/modules")))


if __name__ == "__main__":
    principal(sys.argv[1:])
