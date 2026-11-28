"""Essais de l'analyse des SLI : chaque décision du verdict, sur des résultats JMeter construits à la main."""
import contextlib
import csv
import importlib.util
import io
import math
import tempfile
import unittest
from pathlib import Path

OUTILS = Path(__file__).resolve().parent.parent
PERFORMANCE = OUTILS.parent
_SPEC = importlib.util.spec_from_file_location("analyser_sli", OUTILS / "analyser-sli.py")
sli = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(sli)

ENTETE_JTL = ["timeStamp", "elapsed", "label", "responseCode", "success"]


def echantillon(libelle, duree=100, code="200", instant=0, succes=None):
    reussi = succes if succes is not None else ("true" if code.startswith("2") else "false")
    return {"timeStamp": str(instant), "elapsed": str(duree), "label": libelle,
            "responseCode": code, "success": reussi}


def slo(identifiant, mesure, seuil, echantillons, classe=""):
    return {"id": identifiant, "indicateur": f"Indicateur {identifiant}", "mesure": mesure, "seuil": seuil,
            "unite": "ms", "echantillons": echantillons, "mesurable_par_jmeter": "oui", "classe": classe}


def ecrire(chemin, lignes, champs):
    with open(chemin, "w", newline="", encoding="utf-8") as fichier:
        ecrivain = csv.DictWriter(fichier, fieldnames=champs)
        ecrivain.writeheader()
        ecrivain.writerows(lignes)


class Percentile(unittest.TestCase):

    def test_rang_le_plus_proche(self):
        self.assertEqual(sli.percentile([5, 1, 4, 2, 3], 50), 3)
        self.assertEqual(sli.percentile(list(range(1, 101)), 95), 95)
        self.assertEqual(sli.percentile([7], 0), 7)

    def test_sans_valeur(self):
        self.assertTrue(math.isnan(sli.percentile([], 95)))


class ErreurServeur(unittest.TestCase):

    def test_cinq_cents_et_absence_de_reponse(self):
        self.assertTrue(sli.est_erreur_serveur("503"))
        self.assertTrue(sli.est_erreur_serveur("Non HTTP response code: java.net.ConnectException"))
        self.assertFalse(sli.est_erreur_serveur("404"))
        self.assertFalse(sli.est_erreur_serveur("200"))


class Selection(unittest.TestCase):

    def test_un_slo_ne_retient_pas_son_homonyme_plus_long(self):
        self.assertTrue(sli.est_retenu("SLO-1", "SLO-1 · GET /api/x"))
        self.assertFalse(sli.est_retenu("SLO-1", "SLO-13 · export · Rapports · GET /api/x"))
        self.assertFalse(sli.est_retenu("SLO-3", "Session · GET /api/session"))

    def test_joker_et_prefixe_d_adresse(self):
        self.assertTrue(sli.est_retenu("SLO-*", "SLO-13 · export · Rapports · GET /api/x"))
        self.assertTrue(sli.est_retenu("SLO-4 · POST /api/ingestion", "SLO-4 · POST /api/ingestion/mesures"))


class Classes(unittest.TestCase):
    CLASSES = {"SLO-3": "lecture", "SLO-4": "ecriture"}

    def test_classe_portee_par_l_etiquette_de_l_inventaire(self):
        self.assertEqual(sli.classe_de("SLO-13 · export · Rapports · GET /api/r", self.CLASSES), "export")

    def test_classe_tenue_du_slo_pour_le_scenario_de_charge(self):
        self.assertEqual(sli.classe_de("SLO-3 · GET /api/taches", self.CLASSES), "lecture")
        self.assertEqual(sli.classe_de("Session · POST /api/session", self.CLASSES), sli.HORS_SLO)

    def test_classes_lues_dans_les_slo(self):
        slos = [slo("SLO-3", "p95", "800", "SLO-3", "lecture"), slo("SLO-1", "disponibilite", "99.9", "SLO-*")]
        self.assertEqual(sli.classes_des_slo(slos), {"SLO-3": "lecture"})

    def test_domaine_seulement_pour_l_inventaire(self):
        self.assertEqual(sli.domaine_de("SLO-3 · lecture · Dossier · GET /api/d"), "Dossier")
        self.assertIsNone(sli.domaine_de("SLO-3 · GET /api/taches"))


class Indicateurs(unittest.TestCase):

    def test_volumetrie_erreurs_et_part_utile(self):
        groupe = [echantillon("a", 10), echantillon("a", 30, "404"), echantillon("a", 20, "500"),
                  echantillon("a", 40, "Non HTTP")]
        resultat = sli.indicateurs(groupe)
        self.assertEqual(resultat["requetes"], 4)
        self.assertEqual(resultat["echecs"], 3)
        self.assertEqual(resultat["erreurs_5xx"], 2)
        self.assertEqual(resultat["part_2xx_pct"], 25.0)
        self.assertEqual(resultat["p50_ms"], 20)
        self.assertEqual(resultat["max_ms"], 40)

    def test_regroupement_ignore_ce_qui_n_a_pas_de_cle(self):
        lignes = sli.statistiques_par([echantillon("SLO-3 · lecture · D · GET /x"), echantillon("SLO-3 · GET /y")],
                                      sli.domaine_de, "domaine")
        self.assertEqual([ligne["domaine"] for ligne in lignes], ["D"])

    def test_par_requete_trie_par_echantillonneur(self):
        lignes = sli.statistiques_par_requete([echantillon("b"), echantillon("a"), echantillon("b")])
        self.assertEqual([(l["echantillonneur"], l["requetes"]) for l in lignes], [("a", 1), ("b", 2)])


class Mesures(unittest.TestCase):
    ECHANTILLONS = [echantillon("SLO-3 · GET /a", 100), echantillon("SLO-3 · GET /a", 900),
                    echantillon("SLO-4 · POST /api/ingestion/mesures", 50, "202"),
                    echantillon("SLO-4 · POST /api/ingestion/mesures", 60, "503")]

    def test_percentile(self):
        self.assertEqual(sli.mesurer(slo("SLO-3", "p95", "800", "SLO-3"), self.ECHANTILLONS, 1), (900, 2))

    def test_disponibilite_et_erreurs(self):
        self.assertEqual(sli.mesurer(slo("SLO-1", "disponibilite", "99.9", "SLO-*"), self.ECHANTILLONS, 1),
                         (75.0, 4))
        self.assertEqual(sli.mesurer(slo("SLO-12", "erreurs_max", "0.1", "SLO-*"), self.ECHANTILLONS, 1),
                         (25.0, 4))

    def test_debit_des_seules_reussites(self):
        mesure = slo("SLO-11", "debit_min", "20", "SLO-4 · POST /api/ingestion")
        self.assertEqual(sli.mesurer(mesure, self.ECHANTILLONS, 2), (0.5, 2))

    def test_sans_echantillon(self):
        self.assertEqual(sli.mesurer(slo("SLO-13", "p95", "5000", "SLO-13"), self.ECHANTILLONS, 1), (None, 0))

    def test_mesure_inconnue(self):
        with self.assertRaises(ValueError):
            sli.mesurer(slo("SLO-3", "moyenne", "1", "SLO-3"), self.ECHANTILLONS, 1)

    def test_sens_du_seuil(self):
        self.assertTrue(sli.est_conforme(slo("x", "p95", "800", ""), 800))
        self.assertFalse(sli.est_conforme(slo("x", "erreurs_max", "0.1", ""), 0.2))
        self.assertTrue(sli.est_conforme(slo("x", "disponibilite", "99.9", ""), 99.95))
        self.assertFalse(sli.est_conforme(slo("x", "debit_min", "20", ""), 19))


class Verdict(unittest.TestCase):

    def test_debit_non_juge_sous_charge_volontairement_faible(self):
        debit = slo("SLO-11", "debit_min", "20", "")
        self.assertEqual(sli.verdict(debit, 1.0, "fumee"), "non évalué (fumee)")
        self.assertEqual(sli.verdict(debit, 1.0, "inventaire"), "non évalué (inventaire)")
        self.assertEqual(sli.verdict(debit, 1.0, "reference"), "non")

    def test_slo_non_mesure_est_non_tenu_s_il_est_du_scenario(self):
        latence = {**slo("SLO-3", "p95", "800", ""), "scenarios": "charge;inventaire"}
        export = {**slo("SLO-13", "p95", "5000", ""), "scenarios": "inventaire"}
        self.assertEqual(sli.verdict(latence, None, "fumee"), "non")
        self.assertEqual(sli.verdict(export, None, "inventaire"), "non")
        self.assertEqual(sli.verdict(export, None, "reference"), "non mesuré (scénario charge)")
        self.assertEqual(sli.verdict(slo("SLO-3", "p95", "800", ""), 10, "fumee"), "oui")

    def test_ligne_sans_valeur(self):
        ligne = sli.ligne_de_mesure(slo("SLO-3", "p95", "800", ""), None, 0, "non")
        self.assertEqual(ligne["valeur"], "")


class Couverture(unittest.TestCase):
    OPERATIONS = [{"methode": "GET", "chemin": "/api/a"}, {"methode": "DELETE", "chemin": "/api/a/{id}"}]

    def test_operation_oubliee(self):
        ligne, oubliees = sli.mesure_de_couverture(self.OPERATIONS, [echantillon("SLO-3 · lecture · A · GET /api/a"),
                                                                     echantillon("Préparation · DELETE /api/a/{id}")])
        self.assertEqual(oubliees, ["DELETE /api/a/{id}"])
        self.assertEqual((ligne["valeur"], ligne["conforme"]), (50.0, "non"))

    def test_couverture_complete(self):
        vus = [echantillon("SLO-3 · lecture · A · GET /api/a"), echantillon("SLO-4 · ecriture · A · DELETE /api/a/{id}")]
        ligne, oubliees = sli.mesure_de_couverture(self.OPERATIONS, vus)
        self.assertEqual((ligne["valeur"], ligne["conforme"], oubliees), (100.0, "oui", []))


class Options(unittest.TestCase):

    def test_options_nommees_et_positionnelles(self):
        positionnels, valeurs = sli.options(["a", "--profil=fumee", "b", "--operations=o-1.csv", "--inconnue=1",
                                             "--pannes-connues=p-h2.csv"])
        self.assertEqual(positionnels, ["a", "b", "--inconnue=1"])
        self.assertEqual(valeurs, {"profil": "fumee", "operations": "o-1.csv", "pannes_connues": "p-h2.csv"})

    def test_duree_jamais_nulle(self):
        self.assertEqual(sli.duree_de([echantillon("a", instant=5)]), 1)
        self.assertEqual(sli.duree_de([echantillon("a", instant=0), echantillon("a", instant=3000)]), 3.0)


class DeBoutEnBout(unittest.TestCase):
    """main() sur de vrais fichiers : ce que lit la porte de livraison."""

    def setUp(self):
        self.dossier = Path(tempfile.mkdtemp())
        self.jtl = self.dossier / "resultats.jtl"
        self.operations = self.dossier / "operations.csv"
        ecrire(self.operations, [{"methode": "GET", "chemin": "/api/a"}], ["methode", "chemin"])

    def lancer(self, *arguments):
        sortie = io.StringIO()
        with contextlib.redirect_stdout(sortie), contextlib.redirect_stderr(sortie):
            code = sli.main([str(a) for a in arguments])
        return code, sortie.getvalue()

    def test_slo_du_depot_tenus_sur_un_inventaire_sain(self):
        ecrire(self.jtl, [echantillon("SLO-3 · lecture · A · GET /api/a", 80, instant=0),
                          echantillon("SLO-4 · POST /api/ingestion/mesures", 90, "202", instant=1000),
                          echantillon("SLO-13 · export · R · GET /api/r", 900, instant=1500),
                          echantillon("SLO-14 · authentification · S · POST /api/session", 300, "401", instant=1600),
                          echantillon("SLO-15 · public · P · GET /api/p", 30, instant=2000),
                          echantillon("SLO-4 · ecriture · A · POST /api/a", 30, "400", instant=2500)], ENTETE_JTL)
        code, texte = self.lancer(self.jtl, PERFORMANCE / "slo" / "slo.csv", self.dossier / "sortie",
                                  "--profil=inventaire", f"--operations={self.operations}")
        self.assertEqual(code, 0, texte)
        classes = {l["classe"] for l in sli.lire_csv(self.dossier / "sortie" / "sli-par-classe.csv")}
        self.assertEqual(classes, {"lecture", "ecriture", "export", "authentification", "public"})
        mesures = {l["id"]: l["conforme"] for l in sli.lire_csv(self.dossier / "sortie" / "sli-mesures.csv")}
        self.assertEqual(mesures["SLO-11"], "non évalué (inventaire)")
        self.assertEqual(mesures["COUVERTURE"], "oui")
        self.assertTrue((self.dossier / "sortie" / "sli-par-domaine.csv").exists())

    def test_slo_non_tenu_fait_echouer(self):
        ecrire(self.jtl, [echantillon("SLO-3 · GET /api/a", 5000)], ENTETE_JTL)
        code, texte = self.lancer(self.jtl, PERFORMANCE / "slo" / "slo.csv", self.dossier / "sortie",
                                  f"--operations={self.operations}")
        self.assertEqual(code, 1)
        self.assertIn("SLO-3", texte)
        self.assertFalse((self.dossier / "sortie" / "sli-par-domaine.csv").exists())

    def test_operation_non_echantillonnee_nommee(self):
        ecrire(self.jtl, [echantillon("SLO-3 · lecture · A · GET /api/b", 10)], ENTETE_JTL)
        code, texte = self.lancer(self.jtl, PERFORMANCE / "slo" / "slo.csv", self.dossier / "sortie",
                                  "--profil=fumee", f"--operations={self.operations}")
        self.assertEqual(code, 1)
        self.assertIn("opération non échantillonnée : GET /api/a", texte)

    def test_panne_connue_de_l_environnement_hors_slo(self):
        pannes = self.dossier / "pannes.csv"
        ecrire(pannes, [{"operation": "GET /api/r", "raison": "SQL propre à PostgreSQL"}], ["operation", "raison"])
        ecrire(self.jtl, [echantillon("SLO-3 · lecture · A · GET /api/a", 10),
                          echantillon("SLO-13 · export · R · GET /api/r", 10, "500")], ENTETE_JTL)
        code, texte = self.lancer(self.jtl, PERFORMANCE / "slo" / "slo.csv", self.dossier / "sortie",
                                  "--profil=inventaire", f"--pannes-connues={pannes}")
        self.assertIn("panne connue de l'environnement, hors SLO : GET /api/r — SQL propre à PostgreSQL", texte)
        mesures = {l["id"]: l for l in sli.lire_csv(self.dossier / "sortie" / "sli-mesures.csv")}
        self.assertEqual(mesures["SLO-12"]["valeur"], "0.0")
        self.assertEqual(mesures["SLO-13"]["conforme"], "non")
        self.assertEqual(code, 1)

    def test_resultats_vides_et_usage(self):
        ecrire(self.jtl, [], ENTETE_JTL)
        self.assertEqual(self.lancer(self.jtl, "slo.csv", self.dossier)[0], 2)
        code, texte = self.lancer(self.jtl)
        self.assertEqual(code, 2)
        self.assertIn("Usage", texte)


if __name__ == "__main__":
    unittest.main()
