#!/usr/bin/env python3
"""Engendre le scénario JMeter « inventaire » (toutes les opérations de l'API) depuis l'instantané OpenAPI.

Usage : python3 -I outils/generer-plan-inventaire.py [--verifier]

Lit  : openapi/telesoin-openapi.json, slo/slo.csv, jmeter/inventaire/{classes,sensibles,valeurs}.csv
Écrit : jmeter/telesoin-inventaire.jmx, jmeter/inventaire/operations.csv

Avec --verifier, n'écrit rien : sort en 1 si les fichiers versionnés diffèrent de ce que l'instantané engendre
(plan modifié à la main, ou instantané rafraîchi sans régénération).
"""
import csv
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from inventaire.classement import lire_regles  # noqa: E402
from inventaire.donnees import lire_valeurs  # noqa: E402
from inventaire.openapi import Description  # noqa: E402
from inventaire.plan import Generateur, Regles, operations_csv, plan_d_inventaire  # noqa: E402

PERFORMANCE = Path(__file__).resolve().parent.parent
INSTANTANE = PERFORMANCE / "openapi" / "telesoin-openapi.json"
REGLES = PERFORMANCE / "jmeter" / "inventaire"
PLAN = PERFORMANCE / "jmeter" / "telesoin-inventaire.jmx"
OPERATIONS = REGLES / "operations.csv"


def slo_par_classe(chemin):
    with open(chemin, newline="", encoding="utf-8") as fichier:
        return {ligne["classe"]: ligne["id"] for ligne in csv.DictReader(fichier) if ligne.get("classe")}


def engendrer(racine=PERFORMANCE):
    """Rend {fichier: contenu attendu} pour l'instantané et les règles de « racine »."""
    regles_dir = racine / "jmeter" / "inventaire"
    regles = Regles(classes=lire_regles(regles_dir / "classes.csv", "classe"),
                    sensibles=lire_regles(regles_dir / "sensibles.csv", "raison"),
                    valeurs=lire_valeurs(regles_dir / "valeurs.csv"),
                    slo_par_classe=slo_par_classe(racine / "slo" / "slo.csv"))
    description = Description(json.loads((racine / "openapi" / "telesoin-openapi.json").read_text(encoding="utf-8")))
    contenu, echantillons = plan_d_inventaire(Generateur(description, regles))
    return {racine / "jmeter" / "telesoin-inventaire.jmx": contenu,
            regles_dir / "operations.csv": operations_csv(echantillons)}


def main(arguments, racine=PERFORMANCE):
    fichiers = engendrer(racine)
    if "--verifier" in arguments:
        perimes = [str(c.relative_to(racine)) for c, attendu in fichiers.items()
                   if not c.exists() or c.read_text(encoding="utf-8") != attendu]
        for chemin in perimes:
            print(f"périmé : {chemin} — relancer outils/generer-plan-inventaire.py", file=sys.stderr)
        return 1 if perimes else 0
    for chemin, contenu in fichiers.items():
        chemin.write_text(contenu, encoding="utf-8")
    operations = fichiers[racine / "jmeter" / "inventaire" / "operations.csv"].count("\n") - 1
    print(f"{operations} opérations engendrées dans {PLAN.name}")
    return 0


if __name__ == "__main__":  # pragma: no cover — point d'entrée, éprouvé par main() dans les essais
    sys.exit(main(sys.argv[1:]))
