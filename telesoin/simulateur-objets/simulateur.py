#!/usr/bin/env python3
"""
Simulateur d'objets connectés — VINA TÉLÉSOIN.

Application autonome, volontairement séparée de la plateforme : elle n'importe rien du serveur et
ne partage avec lui aucun code. C'est ce qui donne sa valeur à ce qu'elle éprouve — un encodeur
écrit avec son décodeur partagerait ses erreurs, et une trame malformée des deux côtés paraîtrait
correcte. Ici, les octets sont produits à partir des spécifications publiques, en Python, et le
serveur les décode en Java.

Ce qu'elle permet :

* vérifier qu'un appareil réel serait compris — appairage, décodage, enregistrement de la mesure,
  déclenchement des alertes ;
* faire vivre une démonstration sans matériel, en produisant un flux continu de mesures ;
* rejouer un scénario clinique — une dégradation progressive — et constater que les alertes
  arrivent au bon moment, ce qu'un jeu de données figé ne montre pas.

Exemples :

    # Un appareil, une trame
    ./simulateur.py --appareil oxymetre --usager 1111…1111 --une-fois

    # Tout le parc, toutes les dix secondes
    ./simulateur.py --tout --usager 1111…1111 --periode 10

    # Dégradation sur douze cycles : la saturation baisse, le poids monte, l'adhésion faiblit
    ./simulateur.py --tout --usager 1111…1111 --scenario degradation --cycles 12 --periode 2
"""

from __future__ import annotations

import argparse
import json
import random
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone

from appareils.modeles import CATALOGUE, Appareil, Trame

ADRESSE_PAR_DEFAUT = "http://localhost:4200/api"


class Plateforme:
    """
    Client HTTP minimal de la plateforme, sans dépendance externe.

    Il s'authentifie comme n'importe quel utilisateur : un identifiant, un mot de passe, une
    session. Il envoyait auparavant son identité dans des en-têtes « X-Telesoin-* », que le serveur
    n'accepte plus hors développement — ils permettaient de se déclarer de n'importe quel
    établissement, ce qui ouvrait le cloisonnement à la porte.

    Une passerelle réelle ferait de même : elle porte les identifiants du parc de l'établissement,
    non ceux d'un usager.
    """

    def __init__(self, adresse: str, identifiant: str, mot_de_passe: str) -> None:
        self.adresse = adresse.rstrip("/")
        self.entetes = {"Content-Type": "application/json"}
        self._ouvrir_une_session(identifiant, mot_de_passe)

    def _ouvrir_une_session(self, identifiant: str, mot_de_passe: str) -> None:
        requete = urllib.request.Request(
            f"{self.adresse}/session",
            data=json.dumps({"identifiant": identifiant, "motDePasse": mot_de_passe}).encode("utf-8"),
            headers={"Content-Type": "application/json"}, method="POST")
        try:
            with urllib.request.urlopen(requete, timeout=15) as reponse:
                temoins = reponse.headers.get_all("Set-Cookie") or []
        except urllib.error.HTTPError as refus:
            raise SystemExit(
                f"Connexion refusée pour « {identifiant} » ({refus.code}).\n"
                "Vérifiez l'identifiant et le mot de passe (« --identifiant », « --mot-de-passe »)."
            ) from refus
        except urllib.error.URLError as injoignable:
            raise SystemExit(
                f"Plateforme injoignable sur {self.adresse} : {injoignable.reason}.\n"
                "Démarrez la pile (« docker compose up -d ») avant de lancer le simulateur."
            ) from injoignable

        paires = dict(temoin.split(";")[0].split("=", 1) for temoin in temoins if "=" in temoin)
        if "JSESSIONID" not in paires:
            raise SystemExit("Le serveur n'a pas déposé de témoin de session.")

        self.entetes["Cookie"] = "; ".join(f"{nom}={valeur}" for nom, valeur in paires.items())
        # Le jeton d'anti-rejeu accompagne toute écriture : le navigateur le renvoie tout seul,
        # un client en ligne de commande doit le faire lui-même.
        if "XSRF-TOKEN" in paires:
            self.entetes["X-XSRF-TOKEN"] = paires["XSRF-TOKEN"]

    def _appeler(self, methode: str, chemin: str, corps: dict | None = None) -> tuple[int, dict | str]:
        donnees = json.dumps(corps).encode("utf-8") if corps is not None else None
        requete = urllib.request.Request(f"{self.adresse}{chemin}", data=donnees,
                                         headers=self.entetes, method=methode)
        try:
            with urllib.request.urlopen(requete, timeout=15) as reponse:
                brut = reponse.read().decode("utf-8")
                return reponse.status, (json.loads(brut) if brut else {})
        except urllib.error.HTTPError as echec:
            brut = echec.read().decode("utf-8", errors="replace")
            try:
                return echec.code, json.loads(brut)
            except json.JSONDecodeError:
                return echec.code, brut
        except urllib.error.URLError as injoignable:
            raise SystemExit(
                f"Plateforme injoignable sur {self.adresse} : {injoignable.reason}.\n"
                "Démarrez la pile (« docker compose up -d ») avant de lancer le simulateur."
            ) from injoignable

    def appairer(self, numero_de_serie: str, code_modele: str, usager: str) -> tuple[int, object]:
        return self._appeler("POST", "/objets-connectes/appairages", {
            "numeroDeSerie": numero_de_serie,
            "codeModele": code_modele,
            "usager": usager,
        })

    def envoyer(self, trame: Trame) -> tuple[int, object]:
        return self._appeler("POST", "/objets-connectes/trames", trame.corps())

    def alertes_ouvertes(self) -> int:
        statut, corps = self._appeler("GET", "/tableau-bord/alertes?page=0&taille=1")
        return corps.get("total", 0) if isinstance(corps, dict) else 0


def tendance_du_scenario(scenario: str, cycle: int, cycles: int) -> float:
    """
    Déplacement appliqué aux valeurs, selon le scénario et l'avancement.

    « stable » ne veut pas dire « constant » : les appareils gardent leur variation naturelle, sans
    quoi la démonstration montrerait une ligne droite qu'aucun usager ne produit.
    """
    if scenario == "degradation":
        # Progressive et bornée : une chute brutale déclencherait tout dès le premier cycle et ne
        # montrerait pas ce qui compte — le moment où la plateforme s'en aperçoit.
        return -6.0 * (cycle / max(1, cycles - 1))
    if scenario == "amelioration":
        return 3.0 * (cycle / max(1, cycles - 1))
    return 0.0


def construire_les_appareils(noms: list[str], graine: int | None, suffixe: str) -> list[Appareil]:
    """
    Instancie les appareils demandés.

    Le numéro de série dépend du <b>type</b> d'appareil, jamais de sa position dans la liste. Il en
    dépendait, et l'effet était trompeur : l'oxymètre s'appelait « SIM-OXYMETRE-06 » quand on
    simulait tout le parc, « SIM-OXYMETRE-01 » quand on en simulait trois — l'appairage fait lors
    d'une exécution ne valait donc plus pour la suivante, et toutes les trames étaient refusées.
    """
    hasard = random.Random(graine)
    appareils: list[Appareil] = []
    for nom in noms:
        classe = CATALOGUE[nom]
        numero = f"SIM-{nom.upper()}" + (f"-{suffixe}" if suffixe else "")
        appareils.append(classe(numero, random.Random(hasard.random())))
    return appareils


def principal() -> int:
    analyseur = argparse.ArgumentParser(
        description="Simulateur d'objets connectés pour VINA TÉLÉSOIN",
        formatter_class=argparse.RawDescriptionHelpFormatter)
    analyseur.add_argument("--adresse", default=ADRESSE_PAR_DEFAUT,
                           help=f"adresse de l'API (défaut : {ADRESSE_PAR_DEFAUT})")
    analyseur.add_argument("--usager", required=True,
                           help="identifiant de l'usager auquel les appareils sont rattachés")
    analyseur.add_argument("--appareil", action="append", choices=sorted(CATALOGUE),
                           help="appareil à simuler (répétable)")
    analyseur.add_argument("--tout", action="store_true", help="simuler tout le catalogue")
    analyseur.add_argument("--une-fois", action="store_true", help="une seule trame par appareil")
    analyseur.add_argument("--cycles", type=int, default=0,
                           help="nombre de cycles (0 = sans fin)")
    analyseur.add_argument("--periode", type=float, default=5.0,
                           help="secondes entre deux cycles (défaut : 5)")
    analyseur.add_argument("--scenario", choices=["stable", "degradation", "amelioration"],
                           default="stable", help="évolution appliquée aux valeurs")
    analyseur.add_argument("--graine", type=int, help="graine aléatoire, pour rejouer à l'identique")
    analyseur.add_argument("--suffixe", default="",
                           help="suffixe des numéros de série, pour simuler deux parcs distincts")
    analyseur.add_argument("--sans-appairage", action="store_true",
                           help="ne pas tenter d'appairer les appareils au démarrage")
    analyseur.add_argument("--identifiant", default="magasin.capitale",
                           help="compte de la passerelle (défaut : magasin.capitale)")
    analyseur.add_argument("--mot-de-passe", default="Telesoin2026!",
                           help="mot de passe du compte de la passerelle")

    options = analyseur.parse_args()

    noms = sorted(CATALOGUE) if options.tout else (options.appareil or ["oxymetre"])
    appareils = construire_les_appareils(noms, options.graine, options.suffixe)
    plateforme = Plateforme(options.adresse, options.identifiant, options.mot_de_passe)

    print(f"Simulateur — {len(appareils)} appareil(s), usager {options.usager}")
    print(f"Plateforme : {options.adresse}\n")

    if not options.sans_appairage:
        print("Appairage des appareils :")
        for appareil in appareils:
            statut, corps = plateforme.appairer(appareil.numero_de_serie, appareil.code_modele,
                                                options.usager)
            if statut in (200, 201):
                etat = "appairé"
            elif statut == 422 and isinstance(corps, dict) and "déjà" in str(corps.get("detail", "")):
                # Un appareil déjà appairé n'est pas une erreur : le simulateur se relance souvent.
                etat = "déjà appairé"
            else:
                etat = f"refusé ({statut}) — {corps if isinstance(corps, str) else corps.get('detail', corps)}"
            print(f"  {appareil.libelle:24s} {appareil.numero_de_serie:22s} {etat}")
        print()

    cycles = options.cycles if options.cycles > 0 else (1 if options.une_fois else 0)
    cycle = 0
    total_mesures = 0
    total_alertes = 0
    refus = 0

    try:
        while cycles == 0 or cycle < cycles:
            tendance = tendance_du_scenario(options.scenario, cycle, max(cycles, 1))
            horodatage = datetime.now(timezone.utc).strftime("%H:%M:%S")
            print(f"— cycle {cycle + 1}"
                  + (f"/{cycles}" if cycles else "")
                  + f" à {horodatage} (tendance {tendance:+.1f})")

            for appareil in appareils:
                trame = appareil.mesurer(tendance)

                if trame is None:
                    # Un appareil événementiel se tait quand rien ne se produit. Le compter comme
                    # un refus ferait échouer une intégration continue sur le fonctionnement normal
                    # du matériel.
                    print(f"  {appareil.libelle:24s} rien à signaler")
                    continue

                statut, corps = plateforme.envoyer(trame)

                if statut == 202 and isinstance(corps, dict):
                    mesures = corps.get("mesuresEnregistrees", 0)
                    alertes = corps.get("alertesGenerees", 0)
                    total_mesures += mesures
                    total_alertes += alertes
                    parametres = ", ".join(corps.get("parametres", []))
                    marque = " ⚠ alerte" if alertes else ""
                    print(f"  {appareil.libelle:24s} {mesures} mesure(s) — {parametres}{marque}")
                else:
                    refus += 1
                    detail = corps.get("detail", corps) if isinstance(corps, dict) else corps
                    print(f"  {appareil.libelle:24s} REFUSÉ ({statut}) — {detail}")

            cycle += 1
            if cycles == 0 or cycle < cycles:
                time.sleep(options.periode)

    except KeyboardInterrupt:
        print("\nArrêt demandé.")

    print(f"\nBilan : {total_mesures} mesure(s) enregistrée(s), {total_alertes} alerte(s) "
          f"générée(s), {refus} trame(s) refusée(s).")

    # Un refus est un échec : le simulateur sort en erreur pour qu'une intégration continue
    # l'aperçoive, plutôt que de conclure au succès sur un flux entièrement rejeté.
    return 1 if refus else 0


if __name__ == "__main__":
    sys.exit(principal())
