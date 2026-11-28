#!/usr/bin/env python3
"""Lit l'orchestrateur Azure DevOps et ses gabarits, et passe leurs scripts bash à shellcheck (ADR-0162).

    python3 telesoin/deploiement/pipeline/verifier-azure-devops.py azure-pipelines.yml .azure-pipelines/gabarits/*.yml

Azure DevOps n'a pas d'analyseur hors ligne comme actionlint : un YAML illisible, ou un script « bash » /
« inlineScript » fautif, ne se verrait qu'à la première exécution. Les expressions de gabarit ${{ … }} sont
remplacées par une valeur neutre avant l'analyse. Code de retour : nombre de fichiers ou scripts en faute.
"""
import re
import subprocess
import sys

import yaml

CLES_DE_SCRIPT = ("bash", "inlineScript")


def scripts(noeud):
    if isinstance(noeud, dict):
        for cle, valeur in noeud.items():
            if cle in CLES_DE_SCRIPT and isinstance(valeur, str):
                yield valeur
            else:
                yield from scripts(valeur)
    elif isinstance(noeud, list):
        for element in noeud:
            yield from scripts(element)


def fautes_du_script(script):
    neutre = re.sub(r"\$\{\{[^}]*\}\}", "PARAMETRE", script)
    resultat = subprocess.run(["shellcheck", "-s", "bash", "-S", "warning", "-"],
                              input="#!/usr/bin/env bash\n" + neutre, capture_output=True, text=True, check=False)
    return resultat.stdout if resultat.returncode else ""


def main(fichiers):
    fautes = 0
    for fichier in fichiers:
        try:
            with open(fichier, encoding="utf-8") as flux:
                document = yaml.safe_load(flux)
        except yaml.YAMLError as erreur:
            print(f"{fichier} : YAML illisible — {erreur}")
            fautes += 1
            continue
        for rang, script in enumerate(scripts(document), start=1):
            sortie = fautes_du_script(script)
            if sortie:
                print(f"{fichier}, script {rang} :\n{sortie}")
                fautes += 1
        print(f"{fichier} : lu")
    return fautes


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
