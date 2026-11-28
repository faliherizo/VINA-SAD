"""Assemble le scénario « inventaire » : une préparation qui recense des identifiants réels, puis un groupe de fils
par classe d'opération (lecture, export, public, authentification, écriture), un contrôleur par domaine métier.
"""
import json
from dataclasses import dataclass, field

from . import jmx
from .classement import (CIBLE_INEXISTANTE, CREATION, DONNEE_CREEE, ECRITURE, REFUS_DE_VALIDATION, Inventaire,
                         classe_de, collection_de, domaine_de, premiere)
from .donnees import INCONNU, Composeur, valeur_scalaire, variable_de

UUID_INEXISTANT = "00000000-0000-4000-8000-00000000dead"
SEPARATEUR = " · "
ORDRE_DES_CLASSES = ("lecture", "export", "public", "authentification", "ecriture")
PHASES_D_ECRITURE = ("Création", "Modification", "Suppression")
# JSON d'abord; les exports (CSV, PDF, tableur) répondent 406 à qui n'accepte que du JSON.
ACCEPTE = "application/json, */*;q=0.1"
STATUTS_ADMIS = "[1-4][0-9][0-9]"
PIECE_JOINTE = ("${donnees}/piece-jointe.txt", "text/plain")
# Premier champ scalaire trouvé en largeur, parmi les candidats (args[1..]), rangé dans la variable args[0] et
# partagé entre les groupes de fils : une liste paginée, une liste nue ou un objet unique conviennent également.
EXTRACTION = """def valeur = null
try {
  def file = [new groovy.json.JsonSlurper().parseText(prev.getResponseDataAsString())]
  while (valeur == null && !file.isEmpty()) {
    def noeud = file.remove(0)
    if (noeud instanceof Map) {
      def champ = args[1..-1].find { c -> noeud[c] instanceof String || noeud[c] instanceof Number }
      if (champ) { valeur = noeud[champ].toString() } else { file.addAll(noeud.values()) }
    } else if (noeud instanceof List) { file.addAll(noeud) }
  }
} catch (ignored) { }
if (valeur != null) { vars.put(args[0], valeur); props.put(args[0], valeur) }"""
# En mode « entetes », l'identité tient aux en-têtes de chaque requête; un témoin de session laissé par la réponse
# précédente supplanterait ces en-têtes (et l'API répond alors 401). Le témoin ne sert qu'au mode « session ».
SANS_TEMOIN_EN_MODE_ENTETES = ("if (props.get('authentification') != 'session' && sampler.getCookieManager() != null) "
                               "{ sampler.getCookieManager().clear() }")
ROLES = ("ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION,ROLE_TS_PILOTAGE,ROLE_TS_ADMINISTRATION,ROLE_TS_EXTRACTION,"
         "ROLE_TS_PARC,ROLE_TS_SUPER_ADMIN")


@dataclass
class Echantillon:
    operation: object
    classe: str
    slo: str
    domaine: str
    strategie: str
    chemin: str = ""
    requete: dict = field(default_factory=dict)
    type_de_corps: str | None = None
    cree: str | None = None

    @property
    def nom(self):
        return SEPARATEUR.join((self.slo, self.classe, self.domaine, self.operation.cle))

    @property
    def phase(self):
        if self.strategie == CREATION:
            return 0
        return 2 if self.operation.methode == "DELETE" else 1


@dataclass(frozen=True)
class Regles:
    classes: list
    sensibles: list
    valeurs: dict
    slo_par_classe: dict


class Generateur:
    def __init__(self, description, regles):
        self.description = description
        self.regles = regles
        self.inventaire = Inventaire(description.operations())
        self.composeur = Composeur(description, regles.valeurs)
        self.recensements = {}

    # ------------------------------------------------------------------ valeurs des paramètres de chemin
    def valeur_inconnue(self, schema):
        nature = self.description.resoudre(schema)
        if nature.get("type") in ("integer", "number"):
            return "999999999"
        return INCONNU if nature.get("format") == "uuid" or not nature else "inexistant-perf"

    def valeur_reelle(self, operation, nom, schema):
        """Valeur nommée, sinon identifiant recensé dans la collection parente, sinon valeur déduite du type."""
        if nom in self.regles.valeurs:
            return self.regles.valeurs[nom]
        collection = collection_de(operation.chemin, nom)
        if self.inventaire.existe("GET", collection):
            variable = variable_de("id_", collection)
            self.recensements.setdefault(variable, (collection, nom))
            return "${__P(" + variable + "," + self.valeur_inconnue(schema) + ")}"
        return str(valeur_scalaire(self.description.resoudre(schema)))

    def valeur_de_chemin(self, operation, nom, strategie, est_la_cible):
        schema = next((p.schema for p in operation.du("path") if p.nom == nom), {})
        if strategie == REFUS_DE_VALIDATION or (strategie == CIBLE_INEXISTANTE and
                                                (est_la_cible or self.est_sensible(operation))):
            return self.valeur_inconnue(schema)
        if strategie == DONNEE_CREEE and est_la_cible:
            return "${" + variable_de("cree_", collection_de(operation.chemin, nom)) + "}"
        return self.valeur_reelle(operation, nom, schema)

    def chemin_concret(self, operation, strategie):
        noms = operation.parametres_de_chemin()
        chemin = operation.chemin
        for rang, nom in enumerate(noms):
            valeur = self.valeur_de_chemin(operation, nom, strategie, rang == len(noms) - 1)
            chemin = chemin.replace("{" + nom + "}", valeur, 1)
        return chemin

    def est_sensible(self, operation):
        return premiere(self.regles.sensibles, operation) is not None

    # ------------------------------------------------------------------ requête
    def requete(self, operation, strategie):
        arguments = [(p.nom, str(self.composeur.valeur(p.nom, p.schema)))
                     for p in operation.du("query") if p.requis]
        if operation.corps is None and operation.type_de_corps is None:
            return {"arguments": arguments}
        if strategie == REFUS_DE_VALIDATION:
            return {"arguments": arguments, "corps": self.composeur.corps_refuse(operation.corps)}
        if operation.type_de_corps == "multipart/form-data":
            return self.multipart(operation, arguments)
        if operation.type_de_corps.endswith("json"):
            return {"arguments": arguments, "corps": self.composeur.corps_json(operation.corps)}
        return {"arguments": arguments, "corps": "essai"}

    def multipart(self, operation, arguments):
        fichiers, champs = [], list(arguments)
        for nom, schema in self.description.resoudre(operation.corps).get("properties", {}).items():
            resolu = self.description.resoudre(schema)
            if resolu.get("format") == "binary" or resolu.get("items", {}).get("format") == "binary":
                fichiers.append((nom, *PIECE_JOINTE))
            else:
                exemple = self.composeur.exemple(resolu, nom)
                champs.append((nom, exemple if isinstance(exemple, str) else json.dumps(exemple)))
        return {"arguments": champs, "fichiers": fichiers}

    # ------------------------------------------------------------------ échantillons
    def echantillon(self, operation):
        classe = classe_de(operation, self.regles.classes)
        strategie = self.inventaire.strategie(operation, self.regles.sensibles)
        resultat = Echantillon(operation, classe, self.regles.slo_par_classe[classe], domaine_de(operation),
                               strategie)
        resultat.chemin = self.chemin_concret(operation, strategie)
        resultat.requete = self.requete(operation, strategie)
        resultat.type_de_corps = operation.type_de_corps
        if strategie == CREATION:
            resultat.cree = variable_de("cree_", operation.chemin)
        return resultat

    def echantillons(self):
        return [self.echantillon(operation) for operation in self.inventaire.operations]


# ---------------------------------------------------------------------- éléments du plan
def echantillonneur(echantillon):
    enfants = [jmx.statut("Pas d'erreur serveur", STATUTS_ADMIS)]
    if echantillon.requete.get("corps") is not None:
        enfants.insert(0, jmx.entetes("Type du corps", [("Content-Type", echantillon.type_de_corps)]))
    if echantillon.cree:
        enfants.append(extraction("Identifiant créé", echantillon.cree, "id"))
    return jmx.requete(echantillon.nom, echantillon.operation.methode, echantillon.chemin, echantillon.requete,
                       enfants)


def extraction(nom, variable, *candidats):
    return jmx.script_apres(nom, EXTRACTION, " ".join((variable,) + candidats + ("id", "identifiant", "code")))


def entetes_d_identite():
    return jmx.entetes("En-têtes d'identité", [
        ("Accept", ACCEPTE),
        ("X-Telesoin-Utilisateur", "${__P(utilisateurInventaire,admin.capitale)}"),
        ("X-Telesoin-Etablissement", "${__P(etablissement,SQ-CN)}"),
        ("X-Telesoin-Roles", "${__P(rolesInventaire," + ROLES.replace(",", "\\,") + ")}"),
        ("X-XSRF-TOKEN", "${COOKIE_XSRF-TOKEN}")])


def connexion():
    """Mode « session » : une connexion réelle par fil, jeton anti-rejeu lu dans le témoin."""
    corps = '{"identifiant":"${__P(utilisateurInventaire,admin.capitale)}","motDePasse":"${__P(motDePasse,)}"}'
    lecture = jmx.requete("Session · GET /api/session (jeton anti-rejeu)", "GET", "/api/session", {}, [])
    ouverture = jmx.requete("Session · POST /api/session", "POST", "/api/session", {"corps": corps},
                            [jmx.entetes("Type du corps", [("Content-Type", "application/json")]),
                             jmx.statut("Session ouverte", "200")])
    return jmx.si("Mode session seulement", "${__groovy(props.get('authentification') == 'session',)}",
                  [jmx.une_fois("Connexion unique par fil", [lecture, ouverture])])


def par_domaine(echantillons):
    domaines = sorted({e.domaine for e in echantillons})
    return [jmx.controleur(domaine, [echantillonneur(e) for e in echantillons if e.domaine == domaine])
            for domaine in domaines]


def groupe_de_classe(classe, echantillons):
    retenus = [e for e in echantillons if e.classe == classe]
    if classe == ECRITURE:
        corps = [jmx.controleur(phase, par_domaine([e for e in retenus if e.phase == rang]))
                 for rang, phase in enumerate(PHASES_D_ECRITURE)]
    else:
        corps = par_domaine(retenus)
    prelude = [jmx.pause("Cadence", "${__P(pauseInventaireMs,100)}")]
    if classe == "public":
        prelude.append(jmx.entetes("Sans identité", [("Accept", ACCEPTE)]))
    else:
        prelude += [entetes_d_identite(), connexion()]
    return jmx.groupe("ThreadGroup", f"Inventaire — {classe} ({len(retenus)} opérations)",
                      "${__P(filsInventaire,1)}", "${__P(iterationsInventaire,1)}", prelude + corps)


def recensements_complets(generateur):
    """Les collections à recenser, parents compris (une collection imbriquée exige l'identifiant de son parent)."""
    connus = {}
    while len(connus) != len(generateur.recensements):
        for variable, collection in list(generateur.recensements.items()):
            if variable not in connus:
                operation = generateur.inventaire.operation("GET", collection[0])
                generateur.chemin_concret(operation, "identifiants-recenses")
                connus[variable] = collection
    return sorted(connus.items(), key=lambda v: (v[1][0].count("{"), v[1][0]))


def preparation(generateur):
    """Recense un identifiant réel par collection lisible, de la plus courte à la plus imbriquée."""
    etapes = []
    for variable, (collection, nom) in recensements_complets(generateur):
        operation = generateur.inventaire.operation("GET", collection)
        etapes.append(jmx.requete(f"Préparation · GET {collection}", "GET",
                                  generateur.chemin_concret(operation, "identifiants-recenses"),
                                  generateur.requete(operation, "identifiants-recenses"),
                                  [extraction("Premier identifiant", variable, nom)]))
    return jmx.groupe("SetupThreadGroup", "Préparation — recensement des identifiants de l'établissement", "1", "1",
                      [entetes_d_identite(), connexion()] + etapes)


def plan_d_inventaire(generateur):
    echantillons = generateur.echantillons()
    variables = [("hote", "${__P(hote,localhost)}"), ("port", "${__P(port,18080)}"),
                 ("protocole", "${__P(protocole,http)}"), ("donnees", "${__P(donnees,donnees)}"),
                 ("inconnu", UUID_INEXISTANT)]
    variables += sorted({(e.cree, UUID_INEXISTANT) for e in echantillons if e.cree}
                        | {(v, UUID_INEXISTANT) for v in _cibles_creees(echantillons)})
    groupes = [preparation(generateur)] + [groupe_de_classe(c, echantillons) for c in ORDRE_DES_CLASSES]
    commentaire = ("ENGENDRÉ par outils/generer-plan-inventaire.py depuis openapi/telesoin-openapi.json — ne pas "
                   "modifier à la main. Chaque opération de l'API, à faible cadence (ADR-0163).")
    contenu = jmx.plan("TéléSoin — inventaire de toutes les opérations", commentaire, variables,
                       [jmx.temoins("Témoins (session, anti-rejeu)"),
                        jmx.script_avant("Témoins réservés au mode session", SANS_TEMOIN_EN_MODE_ENTETES)] + groupes, en_serie=True)
    return contenu, echantillons


def _cibles_creees(echantillons):
    return {morceau[2:-1] for e in echantillons for morceau in e.chemin.split("/") if morceau.startswith("${cree_")}


def operations_csv(echantillons):
    lignes = ["methode,chemin,classe,slo,domaine,strategie"]
    lignes += [",".join((e.operation.methode, e.operation.chemin, e.classe, e.slo, e.domaine, e.strategie))
               for e in echantillons]
    return "\n".join(lignes) + "\n"
