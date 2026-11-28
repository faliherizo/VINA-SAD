"""Les documents d'architecture reprennent les seuils de slo/slo.csv et les cibles de slo/sla.csv sans s'en écarter.

Les fichiers CSV font foi : la porte (analyser-sli.py) les lit. Un document qui afficherait un autre seuil
tromperait son lecteur sur ce que la porte applique; cet essai l'empêche.
"""
import csv
import re
import unittest
from pathlib import Path

PERFORMANCE = Path(__file__).resolve().parent.parent.parent
ARCHITECTURE = PERFORMANCE.parent.parent / "docs" / "XX977349-261102" / "analyse" / "02_architecture"
DOCUMENT_10 = ARCHITECTURE / "10_sla_sli_slo_essais_de_charge.md"
DOCUMENT_18 = ARCHITECTURE / "18_sli_slo_sla_par_classe_d_operation.md"
LIGNE = re.compile(r"^\| ((?:SLO|SLA)-\d+) \|(.*)$")


def lire(nom):
    with open(PERFORMANCE / "slo" / nom, newline="", encoding="utf-8") as fichier:
        return {ligne["id"]: ligne for ligne in csv.DictReader(fichier)}


def lignes_du_tableau(document):
    """{identifiant: [texte de chaque ligne de tableau qui commence par lui]}."""
    lignes = {}
    for texte in document.read_text(encoding="utf-8").splitlines():
        trouve = LIGNE.match(texte)
        if trouve:
            lignes.setdefault(trouve.group(1), []).append(trouve.group(2).replace(" ", " "))
    return lignes


def en_francais(seuil):
    """« 1500 » → « 1 500 », « 99.9 » → « 99,9 » : la forme que prennent les nombres dans les documents."""
    entier, _, decimales = seuil.partition(".")
    groupes = f"{int(entier):,}".replace(",", " ")
    return groupes + ("," + decimales if decimales else "")


class Seuils(unittest.TestCase):

    def setUp(self):
        self.slo = lire("slo.csv")
        self.sla = lire("sla.csv")

    def test_forme_francaise(self):
        self.assertEqual(en_francais("1500"), "1 500")
        self.assertEqual(en_francais("99.9"), "99,9")
        self.assertEqual(en_francais("60000"), "60 000")

    def verifier_les_seuils(self, document):
        for identifiant, lignes in lignes_du_tableau(document).items():
            if not identifiant.startswith("SLO"):
                continue
            slo = self.slo[identifiant]
            attendu = f"{en_francais(slo['seuil'])} {slo['unite']}"
            for ligne in lignes:
                self.assertIn(attendu, ligne, f"{document.name} : {identifiant} doit afficher {attendu}")

    def verifier_les_engagements(self, document):
        for identifiant, lignes in lignes_du_tableau(document).items():
            if not identifiant.startswith("SLA"):
                continue
            sla = self.sla[identifiant]
            for ligne in lignes:
                self.assertIn(sla["cible"], ligne, f"{document.name} : {identifiant} doit afficher {sla['cible']}")
                for slo in filter(lambda s: s != "—", sla["slo_associe"].split(";")):
                    self.assertIn(slo, ligne, f"{document.name} : {identifiant} est protégé par {slo}")

    def test_document_10(self):
        self.verifier_les_seuils(DOCUMENT_10)
        self.verifier_les_engagements(DOCUMENT_10)
        self.assertEqual(set(self.slo) | set(self.sla), set(lignes_du_tableau(DOCUMENT_10)))

    def test_document_18(self):
        self.verifier_les_seuils(DOCUMENT_18)
        self.verifier_les_engagements(DOCUMENT_18)
        lignes = lignes_du_tableau(DOCUMENT_18)
        mesures_par_essai = {i for i, s in self.slo.items() if s["scenarios"]}
        self.assertLessEqual(mesures_par_essai | set(self.sla), set(lignes))

    def test_fenetre_et_budget_du_document_18(self):
        for identifiant, lignes in lignes_du_tableau(DOCUMENT_18).items():
            if identifiant.startswith("SLO"):
                slo = self.slo[identifiant]
                for attendu in (slo["fenetre"], slo["budget_erreur"]):
                    self.assertIn(attendu, lignes[0], f"{identifiant} : {attendu}")


if __name__ == "__main__":
    unittest.main()
