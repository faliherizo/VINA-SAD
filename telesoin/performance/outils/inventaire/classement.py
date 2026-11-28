"""Classe, domaine et stratégie de données de chaque opération.

La classe rattache l'opération à son SLO (colonne « classe » de slo/slo.csv). La stratégie dit sur quelles
données l'opération est exercée : jamais une suppression ni un acte sensible sur une donnée que le plan n'a pas
créée lui-même.
"""
import csv
import re
from dataclasses import dataclass

LECTURE, ECRITURE = "lecture", "ecriture"

# Stratégies de données.
CREATION = "creation"
DONNEE_CREEE = "donnee-creee-par-le-plan"
CIBLE_INEXISTANTE = "cible-inexistante"
REFUS_DE_VALIDATION = "refus-de-validation"
IDENTIFIANTS_RECENSES = "identifiants-recenses"


@dataclass(frozen=True)
class Regle:
    motif: re.Pattern
    valeur: str
    raison: str

    def s_applique(self, operation):
        return bool(self.motif.search(operation.cle))


def lire_regles(chemin, colonne):
    """Règles « motif;<colonne>;raison » : la première qui correspond l'emporte."""
    with open(chemin, newline="", encoding="utf-8") as fichier:
        return [Regle(re.compile(ligne["motif"]), ligne.get(colonne, ""), ligne["raison"])
                for ligne in csv.DictReader(fichier, delimiter=";")]


def premiere(regles, operation):
    return next((regle for regle in regles if regle.s_applique(operation)), None)


def classe_de(operation, regles):
    regle = premiere(regles, operation)
    if regle:
        return regle.valeur
    return ECRITURE if operation.ecrit else LECTURE


def domaine_de(operation):
    """L'étiquette OpenAPI (contexte métier), à défaut le premier segment après « /api »."""
    if operation.etiquettes:
        return operation.etiquettes[0].removesuffix("-controller")
    segments = [s for s in operation.chemin.split("/") if s and s != "api"]
    return segments[0] if segments else "racine"


def collection_de(chemin, parametre):
    """« /api/a/{x}/b/{y}/c » et « y » → « /api/a/{x}/b » : la collection où vit la ressource visée."""
    return chemin.split("/{" + parametre + "}", 1)[0]


class Inventaire:
    """Les opérations d'une description, et ce que chacune peut lire ou créer pour les autres."""

    def __init__(self, operations):
        self.operations = operations
        self.cles = {operation.cle for operation in operations}

    def existe(self, methode, chemin):
        return f"{methode} {chemin}" in self.cles

    def operation(self, methode, chemin):
        return next(o for o in self.operations if o.cle == f"{methode} {chemin}")

    def strategie(self, operation, sensibles):
        if not operation.ecrit:
            return IDENTIFIANTS_RECENSES
        if premiere(sensibles, operation):
            return CIBLE_INEXISTANTE if operation.parametres_de_chemin() else REFUS_DE_VALIDATION
        if operation.methode == "POST" and self._cree(operation):
            return CREATION
        parametres = operation.parametres_de_chemin()
        if not parametres:
            # Modifier ou supprimer un singleton (paramétrage de l'établissement) altérerait l'environnement.
            return REFUS_DE_VALIDATION
        collection = collection_de(operation.chemin, parametres[-1])
        return DONNEE_CREEE if self.existe("POST", collection) else CIBLE_INEXISTANTE

    def _cree(self, operation):
        """Un POST crée quand il vise une collection : sans paramètre final, et lisible ou sans paramètre."""
        return not operation.chemin.endswith("}") and (
            self.existe("GET", operation.chemin) or not operation.parametres_de_chemin())
