"""Lecture des opérations d'une description OpenAPI 3 : verbe, gabarit d'adresse, paramètres, corps."""
import re
from dataclasses import dataclass

VERBES = ("get", "post", "put", "patch", "delete")
PROFONDEUR_MAXIMALE = 8
TYPES_DE_CORPS_PREFERES = ("application/json", "multipart/form-data")
PARAMETRE_DE_CHEMIN = re.compile(r"\{([^}]+)\}")


@dataclass(frozen=True)
class Parametre:
    nom: str
    emplacement: str  # path, query ou header
    schema: dict
    requis: bool


@dataclass(frozen=True)
class Operation:
    methode: str
    chemin: str
    etiquettes: tuple
    parametres: tuple
    corps: dict | None
    type_de_corps: str | None

    @property
    def cle(self):
        return f"{self.methode} {self.chemin}"

    @property
    def ecrit(self):
        return self.methode != "GET"

    def du(self, emplacement):
        return [p for p in self.parametres if p.emplacement == emplacement]

    def parametres_de_chemin(self):
        """Dans l'ordre de l'adresse : le dernier désigne la ressource visée, les autres ses parents."""
        return PARAMETRE_DE_CHEMIN.findall(self.chemin)


class Description:
    """Une description OpenAPI dont les références ($ref, allOf, oneOf, anyOf) se résolvent à la demande."""

    def __init__(self, document):
        self.document = document

    def resoudre(self, noeud, profondeur=0):
        if not isinstance(noeud, dict) or profondeur > PROFONDEUR_MAXIMALE:
            return {}
        if "$ref" in noeud:
            return self.resoudre(self._cible(noeud["$ref"]), profondeur + 1)
        if "allOf" in noeud:
            return self._fusion(noeud["allOf"], profondeur)
        for variante in ("oneOf", "anyOf"):
            if noeud.get(variante):
                return self.resoudre(noeud[variante][0], profondeur + 1)
        return noeud

    def _cible(self, reference):
        noeud = self.document
        for partie in reference.lstrip("#/").split("/"):
            noeud = noeud.get(partie, {})
        return noeud

    def _fusion(self, parties, profondeur):
        proprietes, requis = {}, []
        for partie in parties:
            resolue = self.resoudre(partie, profondeur + 1)
            proprietes.update(resolue.get("properties", {}))
            requis.extend(resolue.get("required", []))
        return {"type": "object", "properties": proprietes, "required": requis}

    def operations(self):
        lues = []
        for chemin, element in self.document.get("paths", {}).items():
            for verbe in VERBES:
                if verbe in element:
                    lues.append(self._operation(chemin, verbe, element[verbe], element.get("parameters", [])))
        return sorted(lues, key=lambda o: (o.chemin, VERBES.index(o.methode.lower())))

    def _operation(self, chemin, verbe, operation, communs):
        parametres = []
        for brut in list(communs) + list(operation.get("parameters", [])):
            resolu = self.resoudre(brut)
            if resolu.get("in") in ("path", "query", "header"):
                parametres.append(Parametre(resolu["name"], resolu["in"], self.resoudre(resolu.get("schema", {})),
                                            bool(resolu.get("required", False))))
        type_de_corps, corps = self._corps(operation.get("requestBody", {}))
        return Operation(verbe.upper(), chemin, tuple(operation.get("tags", [])), tuple(parametres), corps,
                         type_de_corps)

    def _corps(self, demande):
        contenus = self.resoudre(demande).get("content", {})
        if not contenus:
            return None, None
        preferes = [t for t in TYPES_DE_CORPS_PREFERES if t in contenus]
        choisi = preferes[0] if preferes else sorted(contenus)[0]
        return choisi, self.resoudre(contenus[choisi].get("schema", {}))
