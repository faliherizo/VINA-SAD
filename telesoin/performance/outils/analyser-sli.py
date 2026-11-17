#!/usr/bin/env python3
"""Calcule les SLI d'un essai JMeter et les compare aux SLO (slo/slo.csv).

Usage : python3 -I outils/analyser-sli.py <resultats.jtl> <slo.csv> <dossier-de-sortie> [--profil=fumee]

Le profil « fumee » (essai court, charge légère) vérifie le plan et les latences, mais ne juge pas
le débit : un débit mesuré sous une charge volontairement faible ne dit rien de la capacité.

Produit :
  - sli-par-requete.csv : volumétrie et percentiles par échantillonneur;
  - sli-mesures.csv     : chaque SLO mesurable par JMeter, sa valeur, son seuil, sa conformité.
Code de sortie 1 si un SLO mesuré n'est pas tenu : l'essai devient une porte de livraison.
"""
import csv
import math
import sys
from collections import defaultdict
from pathlib import Path


def percentile(valeurs, rang):
    """Percentile par la méthode du rang le plus proche (celle des rapports JMeter)."""
    if not valeurs:
        return float("nan")
    ordonnees = sorted(valeurs)
    indice = max(0, math.ceil(rang / 100 * len(ordonnees)) - 1)
    return ordonnees[indice]


def est_erreur_serveur(code):
    # « Non HTTP » : connexion refusée, délai dépassé — le service n'a pas répondu.
    return code.startswith("5") or not code.isdigit()


def lire_echantillons(chemin):
    with open(chemin, newline="", encoding="utf-8") as fichier:
        return list(csv.DictReader(fichier))


def statistiques_par_requete(echantillons):
    groupes = defaultdict(list)
    for echantillon in echantillons:
        groupes[echantillon["label"]].append(echantillon)
    lignes = []
    for libelle, groupe in sorted(groupes.items()):
        durees = [int(e["elapsed"]) for e in groupe]
        lignes.append({
            "echantillonneur": libelle,
            "requetes": len(groupe),
            "echecs": sum(1 for e in groupe if e["success"] != "true"),
            "erreurs_5xx": sum(1 for e in groupe if est_erreur_serveur(e["responseCode"])),
            "p50_ms": percentile(durees, 50),
            "p90_ms": percentile(durees, 90),
            "p95_ms": percentile(durees, 95),
            "p99_ms": percentile(durees, 99),
            "max_ms": max(durees),
        })
    return lignes


def mesurer(slo, echantillons, duree_secondes):
    prefixe = slo["echantillons"].replace("*", "")
    retenus = [e for e in echantillons if e["label"].startswith(prefixe)]
    if not retenus:
        return None, 0
    if slo["mesure"] == "p95":
        return percentile([int(e["elapsed"]) for e in retenus], 95), len(retenus)
    if slo["mesure"] == "disponibilite":
        bons = sum(1 for e in retenus if not est_erreur_serveur(e["responseCode"]))
        return 100.0 * bons / len(retenus), len(retenus)
    if slo["mesure"] == "erreurs_max":
        mauvais = sum(1 for e in retenus if est_erreur_serveur(e["responseCode"]))
        return 100.0 * mauvais / len(retenus), len(retenus)
    if slo["mesure"] == "debit_min":
        reussis = sum(1 for e in retenus if e["success"] == "true")
        return reussis / duree_secondes if duree_secondes else 0.0, len(retenus)
    raise ValueError(f"Mesure inconnue : {slo['mesure']}")


def est_conforme(slo, valeur):
    seuil = float(slo["seuil"])
    if slo["mesure"] in ("p95", "erreurs_max"):
        return valeur <= seuil
    return valeur >= seuil


def main(jtl, fichier_slo, sortie, profil="reference"):
    echantillons = lire_echantillons(jtl)
    if not echantillons:
        sys.exit("Aucun échantillon dans les résultats.")
    instants = [int(e["timeStamp"]) for e in echantillons]
    duree = (max(instants) - min(instants)) / 1000 or 1
    sortie = Path(sortie)
    sortie.mkdir(parents=True, exist_ok=True)

    par_requete = statistiques_par_requete(echantillons)
    with open(sortie / "sli-par-requete.csv", "w", newline="", encoding="utf-8") as fichier:
        ecrivain = csv.DictWriter(fichier, fieldnames=list(par_requete[0]))
        ecrivain.writeheader()
        ecrivain.writerows(par_requete)

    with open(fichier_slo, newline="", encoding="utf-8") as fichier:
        slos = [s for s in csv.DictReader(fichier) if s["mesurable_par_jmeter"] == "oui"]
    mesures, en_defaut = [], []
    for slo in slos:
        valeur, nombre = mesurer(slo, echantillons, duree)
        if profil == "fumee" and slo["mesure"] == "debit_min":
            mesures.append({
                "id": slo["id"], "indicateur": slo["indicateur"], "mesure": slo["mesure"],
                "valeur": "" if valeur is None else round(valeur, 3), "seuil": slo["seuil"],
                "unite": slo["unite"], "echantillons": nombre, "conforme": "non évalué (fumée)",
            })
            continue
        conforme = valeur is not None and est_conforme(slo, valeur)
        mesures.append({
            "id": slo["id"], "indicateur": slo["indicateur"], "mesure": slo["mesure"],
            "valeur": "" if valeur is None else round(valeur, 3), "seuil": slo["seuil"],
            "unite": slo["unite"], "echantillons": nombre,
            "conforme": "oui" if conforme else "non",
        })
        if not conforme:
            en_defaut.append(slo["id"])
    with open(sortie / "sli-mesures.csv", "w", newline="", encoding="utf-8") as fichier:
        ecrivain = csv.DictWriter(fichier, fieldnames=list(mesures[0]))
        ecrivain.writeheader()
        ecrivain.writerows(mesures)

    for mesure in mesures:
        print(f"{mesure['id']:7} {mesure['indicateur'][:42]:42} {mesure['valeur']!s:>10} "
              f"(seuil {mesure['seuil']} {mesure['unite']}) -> {mesure['conforme']}")
    if en_defaut:
        print("SLO non tenus : " + ", ".join(en_defaut))
        sys.exit(1)


if __name__ == "__main__":
    arguments = [a for a in sys.argv[1:] if not a.startswith("--profil=")]
    profils = [a.split("=", 1)[1] for a in sys.argv[1:] if a.startswith("--profil=")]
    if len(arguments) != 3:
        sys.exit(__doc__)
    main(*arguments, profil=profils[0] if profils else "reference")
