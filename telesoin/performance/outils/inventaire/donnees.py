"""Valeurs des paramètres et corps des requêtes, composés depuis les schémas OpenAPI.

Les valeurs sont des expressions JMeter : un identifiant recensé à la préparation (propriété « id_… »), un
identifiant créé par le plan (variable « cree_… »), une valeur nommée (jmeter/inventaire/valeurs.csv), ou une
valeur déduite du type. Une valeur qui ne peut pas être réelle est un identifiant inexistant : la requête mesure
alors le chemin de refus, sans jamais toucher une donnée qui n'appartient pas au plan.
"""
import csv
import json
import re

INCONNU = "${inconnu}"
AUJOURD_HUI = "${__time(yyyy-MM-dd,)}"
MAINTENANT = "${__time(yyyy-MM-dd'T'HH:mm:ss.SSSXXX,)}"
PROFONDEUR_DU_CORPS = 6


def lire_valeurs(chemin):
    """« parametre;valeur;raison » : la valeur d'un nom de paramètre ou de champ, où qu'il apparaisse."""
    with open(chemin, newline="", encoding="utf-8") as fichier:
        return {ligne["parametre"]: ligne["valeur"] for ligne in csv.DictReader(fichier, delimiter=";")}


def variable_de(prefixe, chemin):
    """« id_ » + « /api/usagers/{usager}/notes » → « id_usagers_usager_notes » : un nom de variable JMeter sûr."""
    return prefixe + "_".join(re.findall(r"[A-Za-z0-9]+", chemin.removeprefix("/api")))


def valeur_scalaire(schema):
    """Une valeur plausible pour un schéma simple (chaîne, nombre, booléen)."""
    if "example" in schema and not isinstance(schema["example"], (dict, list)):
        return schema["example"]
    if schema.get("enum"):
        return schema["enum"][0]
    nature = schema.get("type", "string")
    if nature in ("integer", "number"):
        return max(1, schema.get("minimum", 1))
    if nature == "boolean":
        return False
    return chaine(schema)


def chaine(schema):
    formats = {"uuid": INCONNU, "date": AUJOURD_HUI, "date-time": MAINTENANT, "email": "essai@example.org",
               "uri": "https://example.org/essai", "binary": "essai"}
    if schema.get("format") in formats:
        return formats[schema["format"]]
    texte = "essai"
    longueur_minimale = schema.get("minLength", 0)
    if longueur_minimale > len(texte):
        texte = texte + "x" * (longueur_minimale - len(texte))
    if "maxLength" in schema:
        texte = texte[:max(1, schema["maxLength"])]
    return texte


class Composeur:
    """Compose valeurs et corps; « nommees » vient de valeurs.csv et l'emporte sur le type."""

    def __init__(self, description, nommees):
        self.description = description
        self.nommees = nommees

    def valeur(self, nom, schema):
        if nom in self.nommees:
            return self.nommees[nom]
        return valeur_scalaire(self.description.resoudre(schema))

    def exemple(self, schema, nom="", profondeur=0):
        schema = self.description.resoudre(schema)
        if profondeur > PROFONDEUR_DU_CORPS:
            return None
        if schema.get("type") == "array" or "items" in schema:
            return [self.exemple(schema.get("items", {}), nom, profondeur + 1)]
        if schema.get("type") == "object" or "properties" in schema:
            return {champ: self.exemple(sous_schema, champ, profondeur + 1)
                    for champ, sous_schema in schema.get("properties", {}).items()}
        return self.valeur(nom, schema)

    def corps_json(self, schema):
        return json.dumps(self.exemple(schema), ensure_ascii=False, separators=(",", ":"))

    def corps_refuse(self, schema):
        """Un corps du mauvais type : refusé à la lecture (400), quel que soit le cas d'utilisation."""
        schema = self.description.resoudre(schema or {})
        return "{}" if schema.get("type") == "array" else "[]"
