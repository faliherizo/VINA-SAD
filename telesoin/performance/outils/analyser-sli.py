#!/usr/bin/env python3
"""Calcule les SLI d'un essai JMeter et les compare aux SLO (slo/slo.csv).

Usage : python3 -I outils/analyser-sli.py <resultats.jtl> <slo.csv> <dossier-de-sortie>
            [--profil=fumee|inventaire|reference] [--operations=jmeter/inventaire/operations.csv]
            [--pannes-connues=jmeter/inventaire/pannes-h2.csv]

Les profils « fumee » (essai court, charge légère) et « inventaire » (chaque opération à faible cadence)
vérifient le plan, les latences et l'absence d'erreur serveur, mais ne jugent pas le débit : un débit
mesuré sous une charge volontairement faible ne dit rien de la capacité.

Avec --operations, chaque opération de l'inventaire doit avoir été échantillonnée au moins une fois :
une opération jamais appelée est une opération dont on ne sait rien (ligne COUVERTURE).

Avec --pannes-connues, les opérations énumérées (chacune avec sa raison : une limite de l'environnement d'essai,
jamais un défaut de l'API) sont retirées du calcul des SLO et nommées dans le compte rendu. Elles restent dans les
statistiques par échantillonneur.

Produit :
  - sli-par-requete.csv : volumétrie et percentiles par échantillonneur;
  - sli-par-classe.csv  : les mêmes indicateurs par classe d'opération (lecture, ecriture, export...);
  - sli-par-domaine.csv : les mêmes indicateurs par domaine métier (échantillonneurs de l'inventaire);
  - sli-mesures.csv     : chaque SLO mesurable par JMeter, sa valeur, son seuil, sa conformité.
Code de sortie 1 si un SLO mesuré n'est pas tenu : l'essai devient une porte de livraison.
"""
import csv
import math
import sys
from collections import defaultdict
from pathlib import Path

SEPARATEUR = " · "
PROFILS_SANS_DEBIT = ("fumee", "inventaire")
HORS_SLO = "hors-slo"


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


def est_retenu(selecteur, libelle):
    """Le sélecteur d'un SLO est un préfixe d'étiquette; « SLO-1 » ne retient pas « SLO-13 · … »."""
    prefixe = selecteur.replace("*", "")
    if not libelle.startswith(prefixe):
        return False
    suite = libelle[len(prefixe):]
    return selecteur.endswith("*") or not suite[:1].isdigit()


def lire_csv(chemin):
    with open(chemin, newline="", encoding="utf-8") as fichier:
        return list(csv.DictReader(fichier))


def ecrire_csv(chemin, lignes):
    with open(chemin, "w", newline="", encoding="utf-8") as fichier:
        ecrivain = csv.DictWriter(fichier, fieldnames=list(lignes[0]))
        ecrivain.writeheader()
        ecrivain.writerows(lignes)


def classes_des_slo(slos):
    """SLO → classe d'opération qu'il mesure (colonne « classe » de slo.csv)."""
    return {slo["id"]: slo["classe"] for slo in slos if slo.get("classe")}


def classe_de(libelle, classes):
    """« SLO-3 · lecture · Dossier · GET … » porte sa classe; « SLO-3 · GET … » la tient de son SLO."""
    segments = libelle.split(SEPARATEUR)
    if len(segments) >= 4:
        return segments[1]
    return classes.get(segments[0], HORS_SLO)


def domaine_de(libelle):
    segments = libelle.split(SEPARATEUR)
    return segments[2] if len(segments) >= 4 else None


def indicateurs(groupe):
    durees = [int(e["elapsed"]) for e in groupe]
    reussies = sum(1 for e in groupe if e["responseCode"].startswith("2"))
    return {
        "requetes": len(groupe),
        "echecs": sum(1 for e in groupe if e["success"] != "true"),
        "erreurs_5xx": sum(1 for e in groupe if est_erreur_serveur(e["responseCode"])),
        "part_2xx_pct": round(100.0 * reussies / len(groupe), 1),
        "p50_ms": percentile(durees, 50),
        "p90_ms": percentile(durees, 90),
        "p95_ms": percentile(durees, 95),
        "p99_ms": percentile(durees, 99),
        "max_ms": max(durees),
    }


def statistiques_par(echantillons, cle, nom):
    groupes = defaultdict(list)
    for echantillon in echantillons:
        valeur = cle(echantillon["label"])
        if valeur is not None:
            groupes[valeur].append(echantillon)
    return [{nom: valeur, **indicateurs(groupe)} for valeur, groupe in sorted(groupes.items())]


def statistiques_par_requete(echantillons):
    return statistiques_par(echantillons, lambda libelle: libelle, "echantillonneur")


def mesurer(slo, echantillons, duree_secondes):
    retenus = [e for e in echantillons if est_retenu(slo["echantillons"], e["label"])]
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
        return reussis / duree_secondes, len(retenus)
    raise ValueError(f"Mesure inconnue : {slo['mesure']}")


def est_conforme(slo, valeur):
    seuil = float(slo["seuil"])
    if slo["mesure"] in ("p95", "erreurs_max"):
        return valeur <= seuil
    return valeur >= seuil


def scenario_de(profil):
    return "inventaire" if profil == "inventaire" else "charge"


def verdict(slo, valeur, profil):
    if profil in PROFILS_SANS_DEBIT and slo["mesure"] == "debit_min":
        return f"non évalué ({profil})"
    if valeur is None:
        # Aucun échantillon : un SLO que le scénario devait mesurer et qu'il n'a pas mesuré n'est pas tenu.
        scenario = scenario_de(profil)
        return "non" if scenario in slo.get("scenarios", "").split(";") else f"non mesuré (scénario {scenario})"
    return "oui" if est_conforme(slo, valeur) else "non"


def ligne_de_mesure(slo, valeur, nombre, conforme):
    return {
        "id": slo["id"], "indicateur": slo["indicateur"], "mesure": slo["mesure"],
        "valeur": "" if valeur is None else round(valeur, 3), "seuil": slo["seuil"],
        "unite": slo["unite"], "echantillons": nombre, "conforme": conforme,
    }


def mesures_des_slo(slos, echantillons, duree, profil):
    lignes = []
    for slo in slos:
        valeur, nombre = mesurer(slo, echantillons, duree)
        lignes.append(ligne_de_mesure(slo, valeur, nombre, verdict(slo, valeur, profil)))
    return lignes


def operation_de(libelle):
    """« SLO-3 · lecture · Dossier · GET /api/x/{id} » → « GET /api/x/{id} »."""
    return libelle.split(SEPARATEUR)[-1]


def mesure_de_couverture(operations, echantillons):
    """Part des opérations de l'inventaire échantillonnées au moins une fois, et les oubliées."""
    # Seuls les échantillonneurs de l'inventaire comptent : une requête de préparation ne mesure rien.
    vues = {operation_de(e["label"]) for e in echantillons if domaine_de(e["label"]) is not None}
    attendues = [f"{o['methode']} {o['chemin']}" for o in operations]
    oubliees = sorted(o for o in attendues if o not in vues)
    valeur = 100.0 * (len(attendues) - len(oubliees)) / len(attendues)
    slo = {"id": "COUVERTURE", "indicateur": "Opérations de l'inventaire échantillonnées",
           "mesure": "couverture", "seuil": "100", "unite": "%"}
    return ligne_de_mesure(slo, valeur, len(attendues), "non" if oubliees else "oui"), oubliees


def retirer_pannes_connues(echantillons, pannes):
    """Rend les échantillons à juger, et les pannes connues effectivement observées (opération → raison)."""
    connues = {panne["operation"]: panne["raison"] for panne in pannes}
    observees = {}
    retenus = []
    for echantillon in echantillons:
        operation = operation_de(echantillon["label"])
        if operation in connues:
            observees[operation] = connues[operation]
        else:
            retenus.append(echantillon)
    return retenus, observees


def duree_de(echantillons):
    instants = [int(e["timeStamp"]) for e in echantillons]
    return (max(instants) - min(instants)) / 1000 or 1


def ecrire_statistiques(sortie, echantillons, classes):
    ecrire_csv(sortie / "sli-par-requete.csv", statistiques_par_requete(echantillons))
    ecrire_csv(sortie / "sli-par-classe.csv",
               statistiques_par(echantillons, lambda libelle: classe_de(libelle, classes), "classe"))
    par_domaine = statistiques_par(echantillons, domaine_de, "domaine")
    if par_domaine:
        ecrire_csv(sortie / "sli-par-domaine.csv", par_domaine)


def afficher(mesures, oubliees, pannes):
    for operation, raison in sorted(pannes.items()):
        print(f"  panne connue de l'environnement, hors SLO : {operation} — {raison}")
    for mesure in mesures:
        print(f"{mesure['id']:10} {mesure['indicateur'][:42]:42} {mesure['valeur']!s:>10} "
              f"(seuil {mesure['seuil']} {mesure['unite']}) -> {mesure['conforme']}")
    for operation in oubliees:
        print(f"  opération non échantillonnée : {operation}")


def analyser(jtl, fichier_slo, sortie, profil="reference", operations=None, pannes_connues=None):
    """Écrit les fichiers de SLI et rend la liste des objectifs non tenus."""
    echantillons = lire_csv(jtl)
    if not echantillons:
        raise ValueError("Aucun échantillon dans les résultats.")
    sortie = Path(sortie)
    sortie.mkdir(parents=True, exist_ok=True)
    tous_les_slo = lire_csv(fichier_slo)
    ecrire_statistiques(sortie, echantillons, classes_des_slo(tous_les_slo))
    mesurables = [s for s in tous_les_slo if s["mesurable_par_jmeter"] == "oui"]
    juges, pannes = retirer_pannes_connues(echantillons, lire_csv(pannes_connues) if pannes_connues else [])
    mesures = mesures_des_slo(mesurables, juges, duree_de(echantillons), profil)
    oubliees = []
    if operations:
        couverture, oubliees = mesure_de_couverture(lire_csv(operations), echantillons)
        mesures.append(couverture)
    ecrire_csv(sortie / "sli-mesures.csv", mesures)
    afficher(mesures, oubliees, pannes)
    return [m["id"] for m in mesures if m["conforme"] == "non"]


def options(arguments):
    valeurs = {"profil": "reference", "operations": None, "pannes_connues": None}
    positionnels = []
    for argument in arguments:
        nom, egal, valeur = argument[2:].partition("=")
        nom = nom.replace("-", "_")
        if argument.startswith("--") and egal and nom in valeurs:
            valeurs[nom] = valeur
        else:
            positionnels.append(argument)
    return positionnels, valeurs


def main(arguments):
    positionnels, valeurs = options(arguments)
    if len(positionnels) != 3:
        print(__doc__, file=sys.stderr)
        return 2
    try:
        en_defaut = analyser(*positionnels, **valeurs)
    except ValueError as erreur:
        print(erreur, file=sys.stderr)
        return 2
    if en_defaut:
        print("SLO non tenus : " + ", ".join(en_defaut))
        return 1
    return 0


if __name__ == "__main__":  # pragma: no cover — point d'entrée, éprouvé par main() dans les essais
    sys.exit(main(sys.argv[1:]))
