# language: fr
# US-557 — cas d'essai : src/bdd/cas-d-essai/US-557-points-d-entree-des-evaluations-du-rsipa.md
Fonctionnalité: Points d'entrée de l'import des évaluations du RSIPA d'un fichier CSV (addenda 1 Q13; US-557)

  Contexte:
    Étant donné un établissement neuf où Louise et Marc portent leur identifiant RSIPA

  Scénario: CE-01 — l'essai à blanc dit ce qui sera versé, sans rien verser
    Quand l'inscription essaie le fichier RSIPA de la ligne sûre de Louise
    Alors l'import RSIPA répond 200
    Et la réponse de l'import RSIPA contient "A_VERSER"
    Et aucune évaluation RSIPA n'est versée

  Scénario: CE-02 — le versement porte l'évaluation à la fiche, avec sa provenance
    Quand l'inscription verse le fichier RSIPA de la ligne sûre de Louise
    Alors l'import RSIPA répond 201
    Quand l'intervenante lit les évaluations RSIPA de Louise
    Alors l'import RSIPA répond 200
    Et la réponse de l'import RSIPA contient "\"profil\":7"
    Et la réponse de l'import RSIPA contient "\"source\":\"RSIPA\""
    Et la réponse de l'import RSIPA contient "export-rsipa.csv"

  Scénario: CE-03 — un second versement du même fichier ne verse rien de plus
    Étant donné le fichier RSIPA de la ligne sûre de Louise déjà versé
    Quand l'inscription verse le fichier RSIPA de la ligne sûre de Louise
    Alors l'import RSIPA répond 201
    Et la réponse de l'import RSIPA contient "\"dejaVersees\":1"
    Et la réponse de l'import RSIPA contient "\"versees\":0"

  Scénario: CE-04 — une ligne ambiguë tranchée pour Marc est versée à sa fiche
    Quand l'inscription verse la ligne RSIPA ambiguë tranchée pour Marc
    Alors l'import RSIPA répond 201
    Quand l'intervenante lit les évaluations RSIPA de Marc
    Alors la réponse de l'import RSIPA contient "\"profil\":9"

  Scénario: CE-05 — l'intervenante n'importe pas
    Quand l'intervenante essaie le fichier RSIPA de la ligne sûre de Louise
    Alors l'import RSIPA répond 403

  Scénario: CE-06 — un fichier vide est refusé en clair
    Quand l'inscription essaie un fichier RSIPA vide
    Alors l'import RSIPA répond 422
    Et la réponse de l'import RSIPA contient "Le fichier est vide."

  Scénario: CE-07 — un autre établissement ne voit pas les évaluations
    Étant donné le fichier RSIPA de la ligne sûre de Louise déjà versé
    Quand le pilotage d'un autre établissement lit les évaluations RSIPA de Louise
    Alors l'import RSIPA répond 404

  Scénario: CE-08 — l'établissement décrit le format de son export
    Quand l'inscription décrit un format RSIPA séparé par des virgules
    Alors l'import RSIPA répond 201
    Et la réponse de l'import RSIPA contient "\"version\":1"
