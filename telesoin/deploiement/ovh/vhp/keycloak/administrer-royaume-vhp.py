#!/usr/bin/env python3
"""VHP sur OVH — réalignement du royaume « vhp » par l'API d'administration de Keycloak (US-639, vague 2).

Appelé par configurer-royaume-vhp.sh, jamais seul. Ce que partialImport ne sait pas faire sur un royaume existant :

  portees       rôles de portée des portées de service (B-14), puis rôles des comptes de service : une portée de client
                qui a un rôle de portée n'entre dans le jeton que si le compte de service a ce rôle ; chaque client peut
                donc DEMANDER les portées que plateforme-client demande d'office sans les OBTENIR (moindre privilège).
  parcours      parcours navigateur à second facteur exigé (B-06), créé s'il manque, puis choisi pour le royaume.
  profil        attribut vhp_locataire du profil utilisateur, lisible et modifiable par l'administrateur seul.
  rattacher     vhp_locataire des comptes de démonstration du tenant (VHP_LOCATAIRE_DEMO, identifiant du tenant).

Arguments : <url de Keycloak sur son réseau Docker> <fichier du royaume> <commande>. Identifiants d'administration par
l'environnement (KC_UTIL, KC_MDP) : jamais en argument, jamais affichés. Toute écriture vise le royaume du fichier, et
le script refuse un autre royaume que « vhp ».
"""
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

ROYAUME = "vhp"
COMPTES_DU_LOCATAIRE = ("admin-tenant", "utilisateur")


class Admin:
    def __init__(self, base):
        self.base = base
        corps = urllib.parse.urlencode({"grant_type": "password", "client_id": "admin-cli",
                                        "username": os.environ["KC_UTIL"], "password": os.environ["KC_MDP"]}).encode()
        reponse = urllib.request.urlopen(f"{base}/realms/master/protocol/openid-connect/token", corps)
        self.jeton = json.load(reponse)["access_token"]

    def appel(self, verbe, chemin, corps=None):
        donnees = None if corps is None else json.dumps(corps).encode()
        requete = urllib.request.Request(f"{self.base}/admin/realms/{ROYAUME}{chemin}", donnees, method=verbe,
                                         headers={"Authorization": f"Bearer {self.jeton}",
                                                  "Content-Type": "application/json"})
        try:
            texte = urllib.request.urlopen(requete).read()
        except urllib.error.HTTPError as erreur:
            sys.exit(f"{verbe} {chemin} : {erreur.code} {erreur.read()[:300]!r}")
        return json.loads(texte) if texte else None


def q(texte):
    return urllib.parse.quote(texte, safe="")


def portees(admin, royaume):
    roles = {r["name"] for r in admin.appel("GET", "/roles")}
    for role in royaume["roles"]["realm"]:
        if role["name"] not in roles:
            admin.appel("POST", "/roles", role)
            print(f"Rôle créé : {role['name']}")
    presentes = {s["name"]: s["id"] for s in admin.appel("GET", "/client-scopes")}
    for liaison in royaume.get("scopeMappings", []):
        ident = presentes[liaison["clientScope"]]
        actuels = {r["name"] for r in admin.appel("GET", f"/client-scopes/{ident}/scope-mappings/realm")}
        manquants = [admin.appel("GET", f"/roles/{q(n)}") for n in liaison["roles"] if n not in actuels]
        if manquants:
            admin.appel("POST", f"/client-scopes/{ident}/scope-mappings/realm", manquants)
            print(f"Portée {liaison['clientScope']} : réservée à {', '.join(liaison['roles'])}")
    for compte in (u for u in royaume["users"] if u.get("serviceAccountClientId")):
        client = admin.appel("GET", f"/clients?clientId={q(compte['serviceAccountClientId'])}")[0]
        utilisateur = admin.appel("GET", f"/clients/{client['id']}/service-account-user")
        chemin = f"/users/{utilisateur['id']}/role-mappings/realm"
        actuels = {r["name"] for r in admin.appel("GET", chemin)}
        voulus = set(compte["realmRoles"])
        en_trop = [r for r in admin.appel("GET", chemin) if r["name"].startswith("vhp-portee-") and r["name"] not in voulus]
        if en_trop:
            admin.appel("DELETE", chemin, en_trop)
        manquants = [admin.appel("GET", f"/roles/{q(n)}") for n in sorted(voulus - actuels)]
        if manquants:
            admin.appel("POST", chemin, manquants)
        print(f"{compte['serviceAccountClientId']} : {', '.join(sorted(voulus))}")


def parcours(admin, royaume):
    flux = {f["alias"]: f for f in royaume["authenticationFlows"]}
    configs = {c["alias"]: c["config"] for c in royaume["authenticatorConfig"]}
    existants = {f["alias"] for f in admin.appel("GET", "/authentication/flows")}

    def remplir(alias):
        for etape in sorted(flux[alias]["authenticationExecutions"], key=lambda e: e["priority"]):
            if etape["authenticatorFlow"]:
                sous = flux[etape["flowAlias"]]
                admin.appel("POST", f"/authentication/flows/{q(alias)}/executions/flow",
                            {"alias": sous["alias"], "description": sous["description"], "type": "basic-flow",
                             "provider": "registration-page-form"})
            else:
                admin.appel("POST", f"/authentication/flows/{q(alias)}/executions/execution",
                            {"provider": etape["authenticator"]})
            directes = [e for e in admin.appel("GET", f"/authentication/flows/{q(alias)}/executions") if e["level"] == 0]
            ajoutee = max(directes, key=lambda e: e["index"])
            ajoutee["requirement"] = etape["requirement"]
            admin.appel("PUT", f"/authentication/flows/{q(alias)}/executions", ajoutee)
            if etape.get("authenticatorConfig"):
                admin.appel("POST", f"/authentication/executions/{ajoutee['id']}/config",
                            {"alias": etape["authenticatorConfig"], "config": configs[etape["authenticatorConfig"]]})
            if etape["authenticatorFlow"]:
                remplir(etape["flowAlias"])

    for principal in (f for f in royaume["authenticationFlows"] if f["topLevel"]):
        if principal["alias"] in existants:
            print(f"Parcours {principal['alias']} : déjà présent, inchangé")
            continue
        admin.appel("POST", "/authentication/flows", {"alias": principal["alias"], "description": principal["description"],
                                                      "providerId": "basic-flow", "topLevel": True, "builtIn": False})
        remplir(principal["alias"])
        print(f"Parcours {principal['alias']} : créé")
    reglages = {k: royaume[k] for k in ("displayName", "browserFlow", "otpPolicyType", "otpPolicyAlgorithm",
                                        "otpPolicyDigits", "otpPolicyPeriod",
                                        "webAuthnPolicyUserVerificationRequirement") if k in royaume}
    admin.appel("PUT", "", reglages)
    print(f"Royaume : parcours navigateur {royaume['browserFlow']}")


def profil(admin, _royaume):
    configuration = admin.appel("GET", "/users/profile")
    if any(a["name"] == "vhp_locataire" for a in configuration["attributes"]):
        print("Profil : vhp_locataire déjà déclaré")
        return
    configuration["attributes"].append({
        "name": "vhp_locataire", "displayName": "Tenant VHP (identifiant)", "multivalued": False,
        "permissions": {"view": ["admin"], "edit": ["admin"]},
        "validations": {"pattern": {"pattern": "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                                    "error-message": "identifiant de tenant attendu (UUID)"}}})
    admin.appel("PUT", "/users/profile", configuration)
    print("Profil : vhp_locataire déclaré (administrateur seulement)")


def rattacher(admin, _royaume):
    locataire = os.environ.get("VHP_LOCATAIRE_DEMO", "")
    if not locataire:
        print("Rattachement : VHP_LOCATAIRE_DEMO absent, rien n'est fait (tenant pas encore créé)")
        return
    for nom in COMPTES_DU_LOCATAIRE:
        utilisateur = admin.appel("GET", f"/users?username={q(nom)}&exact=true")[0]
        attributs = dict(utilisateur.get("attributes") or {}, vhp_locataire=[locataire])
        admin.appel("PUT", f"/users/{utilisateur['id']}", dict(utilisateur, attributes=attributs))
        print(f"{nom} : rattaché au tenant {locataire}")


COMMANDES = {"portees": portees, "parcours": parcours, "profil": profil, "rattacher": rattacher}

if __name__ == "__main__":
    base, fichier, commande = sys.argv[1:4]
    royaume = json.load(open(fichier, encoding="utf-8"))
    if royaume["realm"] != ROYAUME:
        sys.exit(f"Refus : {fichier} ne décrit pas le royaume {ROYAUME}.")
    COMMANDES[commande](Admin(base), royaume)
