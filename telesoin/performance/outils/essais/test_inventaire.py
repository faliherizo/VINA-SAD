"""Essais du générateur du scénario « inventaire » : lecture OpenAPI, classement, données, plan, et la règle qui
fait échouer la vérification quand le plan versionné n'est plus celui que l'instantané engendre."""
import contextlib
import importlib.util
import io
import json
import re
import shutil
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

OUTILS = Path(__file__).resolve().parent.parent
PERFORMANCE = OUTILS.parent
sys.path.insert(0, str(OUTILS))

from inventaire import classement, donnees, jmx  # noqa: E402
from inventaire.classement import Inventaire, Regle  # noqa: E402
from inventaire.openapi import Description  # noqa: E402
from inventaire.plan import (UUID_INEXISTANT, Generateur, Regles, operations_csv,  # noqa: E402
                             plan_d_inventaire)

_SPEC = importlib.util.spec_from_file_location("generer", OUTILS / "generer-plan-inventaire.py")
generer = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(generer)

UUID = {"type": "string", "format": "uuid"}
CORPS_NOTE = {"content": {"application/json": {"schema": {"$ref": "#/components/schemas/Note"}}}}
DOCUMENT = {
    "openapi": "3.0.1",
    "paths": {
        "/api/usagers": {"get": {"tags": ["usagers-controller"]},
                         "post": {"tags": ["usagers-controller"], "requestBody": CORPS_NOTE}},
        "/api/usagers/{usager}": {"parameters": [{"name": "usager", "in": "path", "required": True, "schema": UUID}],
                                  "get": {"tags": ["usagers-controller"]},
                                  "delete": {"tags": ["usagers-controller"]}},
        "/api/usagers/{usager}/notes": {
            "get": {"parameters": [{"name": "usager", "in": "path", "schema": UUID},
                                   {"name": "debut", "in": "query", "required": True,
                                    "schema": {"type": "string", "format": "date"}},
                                   {"name": "page", "in": "query", "schema": {"type": "integer"}}]},
            "post": {"parameters": [{"name": "usager", "in": "path", "schema": UUID}], "requestBody": CORPS_NOTE}},
        "/api/usagers/{usager}/notes/{note}/retrait": {
            "post": {"parameters": [{"$ref": "#/components/parameters/Usager"},
                                    {"name": "note", "in": "path", "schema": {"type": "integer"}},
                                    {"name": "X-Trace", "in": "header", "schema": {"type": "string"}},
                                    {"name": "ignore", "in": "cookie"}]}},
        "/api/alertes/{alerte}/prise-en-charge": {
            "post": {"parameters": [{"name": "alerte", "in": "path", "schema": {"type": "string"}}]}},
        "/api/parametres": {"put": {"requestBody": {"content": {"application/json": {
            "schema": {"type": "array", "items": {"type": "string"}}}}}}},
        "/api/epurations": {"post": {"requestBody": CORPS_NOTE}},
        "/api/epurations/{epuration}/approbation": {
            "post": {"parameters": [{"name": "epuration", "in": "path", "schema": {}}]}},
        "/api/pieces": {"post": {"requestBody": {"content": {"multipart/form-data": {"schema": {
            "type": "object", "properties": {"fichier": {"type": "string", "format": "binary"},
                                             "lot": {"type": "array", "items": {"type": "string", "format": "binary"}},
                                             "titre": {"type": "string"},
                                             "meta": {"type": "object", "properties": {"n": {"type": "integer"}}}}}}}}}},
        "/api/import": {"post": {"requestBody": {"content": {"text/csv": {"schema": {"type": "string"}}}}}},
        "/api/session": {"post": {"requestBody": CORPS_NOTE}, "delete": {}},
        "/api/rapports/export": {"get": {}},
        "/api/public/libelles": {"get": {}},
        "/": {"get": {}},
    },
    "components": {
        "parameters": {"Usager": {"name": "usager", "in": "path", "required": True, "schema": UUID}},
        "schemas": {
            "Note": {"allOf": [{"$ref": "#/components/schemas/Base"},
                               {"type": "object", "required": ["texte"], "properties": {
                                   "texte": {"type": "string", "minLength": 8, "maxLength": 6},
                                   "gravite": {"type": "string", "enum": ["BASSE", "HAUTE"]},
                                   "valeur": {"type": "number", "minimum": 3},
                                   "visible": {"type": "boolean"},
                                   "quand": {"type": "string", "format": "date-time"},
                                   "courriel": {"type": "string", "format": "email"},
                                   "lien": {"type": "string", "format": "uri"},
                                   "exemple": {"type": "string", "example": "E-1"},
                                   "usager": UUID,
                                   "variante": {"oneOf": [{"type": "integer"}, {"type": "string"}]},
                                   "etiquettes": {"type": "array", "items": {"type": "string"}}}}]},
            "Base": {"type": "object", "properties": {"id": UUID}},
        },
    },
}


def regles():
    def regle(motif, valeur):
        return Regle(re.compile(motif), valeur, "essai")
    return Regles(classes=[regle("^GET /api/public", "public"), regle("^[A-Z]+ /api/session", "authentification"),
                           regle("^GET .*/export$", "export"), regle("^POST /api/(pieces|import)$", "export")],
                  sensibles=[regle("^POST /api/epurations", "")],
                  valeurs={"debut": "${__time(yyyy-MM-dd,)}"},
                  slo_par_classe={"lecture": "SLO-3", "ecriture": "SLO-4", "export": "SLO-13",
                                  "authentification": "SLO-14", "public": "SLO-15"})


def generateur():
    return Generateur(Description(DOCUMENT), regles())


def par_cle(echantillons):
    return {e.operation.cle: e for e in echantillons}


class LectureOpenApi(unittest.TestCase):

    def setUp(self):
        self.description = Description(DOCUMENT)
        self.operations = {o.cle: o for o in self.description.operations()}

    def test_toutes_les_operations_lues_dans_un_ordre_stable(self):
        cles = [o.cle for o in self.description.operations()]
        self.assertEqual(len(cles), 18)
        self.assertEqual(cles[0], "GET /")
        self.assertLess(cles.index("GET /api/usagers"), cles.index("POST /api/usagers"))

    def test_parametres_communs_references_et_emplacements(self):
        retrait = self.operations["POST /api/usagers/{usager}/notes/{note}/retrait"]
        self.assertEqual([(p.nom, p.emplacement) for p in retrait.parametres],
                         [("usager", "path"), ("note", "path"), ("X-Trace", "header")])
        self.assertEqual(retrait.parametres_de_chemin(), ["usager", "note"])
        self.assertTrue(self.operations["GET /api/usagers/{usager}"].parametres[0].requis)

    def test_corps_prefere_et_type_de_secours(self):
        self.assertEqual(self.operations["POST /api/pieces"].type_de_corps, "multipart/form-data")
        self.assertEqual(self.operations["POST /api/import"].type_de_corps, "text/csv")
        self.assertIsNone(self.operations["DELETE /api/session"].corps)
        self.assertFalse(self.operations["GET /api/usagers"].ecrit)

    def test_resolution_allof_oneof_et_profondeur(self):
        note = self.description.resoudre({"$ref": "#/components/schemas/Note"})
        self.assertIn("id", note["properties"])
        self.assertEqual(note["required"], ["texte"])
        self.assertEqual(self.description.resoudre({"anyOf": [{"type": "boolean"}]}), {"type": "boolean"})
        self.assertEqual(self.description.resoudre({"type": "string"}, profondeur=99), {})
        self.assertEqual(self.description.resoudre("pas un schéma"), {})


class Classement(unittest.TestCase):

    def setUp(self):
        self.inventaire = Inventaire(Description(DOCUMENT).operations())
        self.operations = {o.cle: o for o in self.inventaire.operations}

    def strategie(self, cle):
        return self.inventaire.strategie(self.operations[cle], regles().sensibles)

    def test_classe_par_regle_puis_par_verbe(self):
        self.assertEqual(classement.classe_de(self.operations["GET /api/public/libelles"], regles().classes), "public")
        self.assertEqual(classement.classe_de(self.operations["GET /api/usagers"], []), "lecture")
        self.assertEqual(classement.classe_de(self.operations["DELETE /api/usagers/{usager}"], []), "ecriture")

    def test_domaine_par_etiquette_puis_par_segment(self):
        self.assertEqual(classement.domaine_de(self.operations["GET /api/usagers"]), "usagers")
        self.assertEqual(classement.domaine_de(self.operations["PUT /api/parametres"]), "parametres")
        self.assertEqual(classement.domaine_de(self.operations["GET /"]), "racine")

    def test_strategies_de_donnees(self):
        self.assertEqual(self.strategie("GET /api/usagers/{usager}"), classement.IDENTIFIANTS_RECENSES)
        self.assertEqual(self.strategie("POST /api/usagers"), classement.CREATION)
        self.assertEqual(self.strategie("POST /api/usagers/{usager}/notes"), classement.CREATION)
        self.assertEqual(self.strategie("DELETE /api/usagers/{usager}"), classement.DONNEE_CREEE)
        self.assertEqual(self.strategie("POST /api/usagers/{usager}/notes/{note}/retrait"), classement.DONNEE_CREEE)
        self.assertEqual(self.strategie("POST /api/alertes/{alerte}/prise-en-charge"), classement.CIBLE_INEXISTANTE)
        self.assertEqual(self.strategie("PUT /api/parametres"), classement.REFUS_DE_VALIDATION)

    def test_sensibles_jamais_sur_une_donnee_reelle(self):
        self.assertEqual(self.strategie("POST /api/epurations"), classement.REFUS_DE_VALIDATION)
        self.assertEqual(self.strategie("POST /api/epurations/{epuration}/approbation"), classement.CIBLE_INEXISTANTE)

    def test_collection_de_la_ressource_visee(self):
        self.assertEqual(classement.collection_de("/api/a/{x}/b/{y}/c", "y"), "/api/a/{x}/b")

    def test_regles_lues_dans_les_fichiers_du_depot(self):
        classes = classement.lire_regles(PERFORMANCE / "jmeter" / "inventaire" / "classes.csv", "classe")
        self.assertTrue(all(r.valeur in ("public", "authentification", "export") for r in classes))
        self.assertTrue(all(r.raison for r in classement.lire_regles(
            PERFORMANCE / "jmeter" / "inventaire" / "sensibles.csv", "raison")))


class Donnees(unittest.TestCase):

    def setUp(self):
        self.composeur = donnees.Composeur(Description(DOCUMENT), {"usager": "U-1"})

    def test_valeurs_scalaires_par_type_et_format(self):
        self.assertEqual(donnees.valeur_scalaire({"example": 7}), 7)
        self.assertEqual(donnees.valeur_scalaire({"enum": ["A", "B"]}), "A")
        self.assertEqual(donnees.valeur_scalaire({"type": "integer", "minimum": 5}), 5)
        self.assertFalse(donnees.valeur_scalaire({"type": "boolean"}))
        self.assertEqual(donnees.valeur_scalaire({"type": "string", "format": "uuid"}), donnees.INCONNU)
        self.assertEqual(donnees.valeur_scalaire({"type": "string", "minLength": 7}), "essaixx")
        self.assertEqual(donnees.valeur_scalaire({"type": "string", "maxLength": 2}), "es")

    def test_corps_compose_avec_les_valeurs_nommees(self):
        corps = json.loads(self.composeur.corps_json({"$ref": "#/components/schemas/Note"}))
        self.assertEqual(corps["usager"], "U-1")
        self.assertEqual(corps["gravite"], "BASSE")
        self.assertEqual(corps["valeur"], 3)
        self.assertEqual(corps["etiquettes"], ["essai"])
        self.assertEqual(corps["quand"], donnees.MAINTENANT)

    def test_profondeur_bornee_et_corps_refuse(self):
        self.assertIsNone(self.composeur.exemple({"type": "string"}, profondeur=99))
        self.assertEqual(self.composeur.corps_refuse({"type": "array"}), "{}")
        self.assertEqual(self.composeur.corps_refuse(None), "[]")

    def test_variable_et_valeurs_du_depot(self):
        self.assertEqual(donnees.variable_de("id_", "/api/usagers/{usager}/notes"), "id_usagers_usager_notes")
        valeurs = donnees.lire_valeurs(PERFORMANCE / "jmeter" / "inventaire" / "valeurs.csv")
        self.assertEqual(valeurs["usager"], "11111111-1111-4111-8111-111111111111")


class Plan(unittest.TestCase):

    def setUp(self):
        self.generateur = generateur()
        self.contenu, self.echantillons = plan_d_inventaire(self.generateur)
        self.par_cle = par_cle(self.echantillons)

    def test_chaque_operation_a_son_echantillonneur_nomme_par_son_slo(self):
        racine = ET.fromstring(self.contenu)
        noms = {e.get("testname") for e in racine.iter("HTTPSamplerProxy")}
        for echantillon in self.echantillons:
            self.assertIn(echantillon.nom, noms)
        self.assertEqual(self.par_cle["GET /api/rapports/export"].nom,
                         "SLO-13 · export · rapports · GET /api/rapports/export")

    def test_lecture_sur_identifiants_recenses_et_valeurs_nommees(self):
        self.assertEqual(self.par_cle["GET /api/usagers/{usager}"].chemin,
                         "/api/usagers/${__P(id_usagers," + donnees.INCONNU + ")}")
        notes = self.par_cle["GET /api/usagers/{usager}/notes"]
        self.assertEqual(notes.requete["arguments"], [("debut", "${__time(yyyy-MM-dd,)}")])
        self.assertIn("Préparation · GET /api/usagers", self.contenu)

    def test_suppression_sur_donnee_creee_par_le_plan(self):
        self.assertEqual(self.par_cle["DELETE /api/usagers/{usager}"].chemin, "/api/usagers/${cree_usagers}")
        self.assertEqual(self.par_cle["POST /api/usagers"].cree, "cree_usagers")
        retrait = self.par_cle["POST /api/usagers/{usager}/notes/{note}/retrait"]
        self.assertEqual(retrait.chemin, "/api/usagers/${__P(id_usagers," + donnees.INCONNU
                         + ")}/notes/${cree_usagers_usager_notes}/retrait")
        self.assertIn('<stringProp name="Argument.name">cree_usagers</stringProp>', self.contenu)

    def test_cibles_inexistantes_et_corps_refuses(self):
        self.assertEqual(self.par_cle["POST /api/alertes/{alerte}/prise-en-charge"].chemin,
                         "/api/alertes/inexistant-perf/prise-en-charge")
        self.assertEqual(self.par_cle["POST /api/epurations/{epuration}/approbation"].chemin,
                         "/api/epurations/" + donnees.INCONNU + "/approbation")
        self.assertEqual(self.par_cle["PUT /api/parametres"].requete["corps"], "{}")
        self.assertEqual(self.par_cle["POST /api/epurations"].requete["corps"], "[]")
        self.assertEqual(self.generateur.valeur_inconnue({"type": "integer"}), "999999999")

    def test_televersement_et_corps_bruts(self):
        pieces = self.par_cle["POST /api/pieces"].requete
        self.assertEqual([f[0] for f in pieces["fichiers"]], ["fichier", "lot"])
        self.assertEqual(dict(pieces["arguments"]), {"titre": "essai", "meta": '{"n": 1}'})
        self.assertEqual(self.par_cle["POST /api/import"].requete["corps"], "essai")
        self.assertIn("HTTPSampler.DO_MULTIPART_POST", self.contenu)

    def test_groupes_par_classe_en_serie_et_phases_d_ecriture(self):
        racine = ET.fromstring(self.contenu)
        groupes = [g.get("testname") for g in racine.iter("ThreadGroup")]
        self.assertEqual([g.split(" (")[0] for g in groupes],
                         ["Inventaire — " + c for c in ("lecture", "export", "public", "authentification",
                                                         "ecriture")])
        self.assertEqual(len(list(racine.iter("SetupThreadGroup"))), 1)
        self.assertIn('<boolProp name="TestPlan.serialize_threadgroups">true</boolProp>', self.contenu)
        phases = [c.get("testname") for c in racine.iter("GenericController")][-9:]
        self.assertIn("Suppression", phases)
        self.assertEqual(self.par_cle["DELETE /api/usagers/{usager}"].phase, 2)
        self.assertEqual(self.par_cle["POST /api/usagers"].phase, 0)

    def test_assertion_sans_erreur_serveur_et_identite_du_groupe_public(self):
        self.assertIn("[1-4][0-9][0-9]", self.contenu)
        self.assertIn("Sans identité", self.contenu)
        self.assertIn(UUID_INEXISTANT, self.contenu)

    def test_inventaire_csv(self):
        lignes = operations_csv(self.echantillons).splitlines()
        self.assertEqual(lignes[0], "methode,chemin,classe,slo,domaine,strategie")
        self.assertEqual(len(lignes), 19)


class Jmx(unittest.TestCase):

    def test_echappement_et_requete_sans_corps(self):
        self.assertEqual(jmx.chaine("n", "<a&b>"), '<stringProp name="n">&lt;a&amp;b&gt;</stringProp>')
        requete = jmx.requete("R", "GET", "/x", {}, [])
        self.assertNotIn("postBodyRaw", requete)
        ET.fromstring("<r>" + requete + "</r>")


class Generation(unittest.TestCase):
    """La porte : le plan versionné est exactement celui qu'engendre l'instantané versionné."""

    def lancer(self, arguments, racine):
        sortie = io.StringIO()
        with contextlib.redirect_stdout(sortie), contextlib.redirect_stderr(sortie):
            code = generer.main(arguments, racine)
        return code, sortie.getvalue()

    def test_plan_du_depot_a_jour(self):
        code, texte = self.lancer(["--verifier"], PERFORMANCE)
        self.assertEqual(code, 0, texte)

    def test_chaque_operation_de_l_instantane_a_un_echantillonneur(self):
        document = json.loads((PERFORMANCE / "openapi" / "telesoin-openapi.json").read_text(encoding="utf-8"))
        attendues = {f"{m.upper()} {c}" for c, e in document["paths"].items() for m in e
                     if m in ("get", "post", "put", "patch", "delete")}
        plan = (PERFORMANCE / "jmeter" / "telesoin-inventaire.jmx").read_text(encoding="utf-8")
        noms = {n.split(" · ")[-1] for n in re.findall(r'testname="(SLO-[^"]+)"', plan)}
        self.assertEqual(attendues - noms, set())

    def test_verification_echoue_sur_un_plan_perime_puis_regeneration(self):
        racine = Path(tempfile.mkdtemp())
        for dossier in ("openapi", "slo", "jmeter/inventaire"):
            shutil.copytree(PERFORMANCE / dossier, racine / dossier, dirs_exist_ok=True)
        code, texte = self.lancer(["--verifier"], racine)
        self.assertEqual(code, 1)
        self.assertIn("périmé : jmeter/telesoin-inventaire.jmx", texte)
        self.assertEqual(self.lancer([], racine)[0], 0)
        self.assertEqual(self.lancer(["--verifier"], racine)[0], 0)


if __name__ == "__main__":
    unittest.main()
