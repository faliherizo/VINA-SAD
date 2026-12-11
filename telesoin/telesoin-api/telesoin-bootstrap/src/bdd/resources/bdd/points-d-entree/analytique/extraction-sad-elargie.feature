# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-619-extraction-pseudonymisee-sad-elargie.md
@extraction-sad-elargie
Fonctionnalité: Extraction pseudonymisée SAD élargie (critères 11.1 et 11.3, ADR-0222)
  Plans, évaluations, notes, orientations, mandats et heures autorisées, lus par le constructeur de rapports et le flux
  OData sous pseudonyme salé, dans l'établissement seul; application démarrée sur PostgreSQL.

  Contexte:
    Étant donné un établissement au dossier SAD complet, constructeur de rapports activé

  # GET /api/rapports/analytique/catalogue
  Scénario: CE-01 — le catalogue offre les six vues SAD
    Quand le pilote lit le catalogue des vues SAD
    Alors l'extraction SAD répond 200
    Et le catalogue contient les vues SAD "plans, evaluations, notes, orientations, mandats, heures_autorisees"

  # POST /api/rapports/analytique/apercu
  Plan du scénario: CE-02 — le pilote compte les <vue> par « <colonne> »
    Quand le pilote compte "<vue>" par "<colonne>"
    Alors l'extraction SAD répond 200
    Et le compte SAD donne <nombre> pour "<valeur>"

    Exemples:
      | vue               | colonne            | valeur                                 | nombre |
      | plans             | type_de_plan       | Plan d'intervention interdisciplinaire | 2      |
      | evaluations       | type_evaluation    | Réévaluation                           | 2      |
      | notes             | type_de_note       | Suivi à domicile                       | 2      |
      | orientations      | statut             | ACCEPTEE                               | 1      |
      | mandats           | type_de_partenaire | Entreprise d'économie sociale          | 1      |
      | heures_autorisees | service            | Aide à domicile                        | 2      |

  # POST /api/rapports/analytique/csv
  Plan du scénario: CE-03 — l'export CSV complet des <vue> ne laisse sortir ni identité ni texte libre
    Quand le pilote exporte en CSV toutes les colonnes de "<vue>"
    Alors l'extraction SAD répond 200
    Et l'extraction SAD ne contient ni identifiant brut, ni nom, ni NAM, ni texte libre
    Et l'extraction SAD porte le pseudonyme de l'usager

    Exemples:
      | vue               |
      | plans             |
      | evaluations       |
      | notes             |
      | orientations      |
      | mandats           |
      | heures_autorisees |

  Scénario: CE-04 — le résumé d'une note n'est pas une colonne extractible
    Quand le pilote compte "notes" par "resume"
    Alors l'extraction SAD répond 422

  Scénario: CE-05 — un autre établissement ne compte rien du dossier
    Quand le pilote d'un autre établissement compte "plans" par "type_de_plan"
    Alors l'extraction SAD répond 200
    Et le compte SAD est vide

  Scénario: CE-06 — une intervenante n'extrait pas les mandats
    Quand une intervenante compte "mandats" par "service"
    Alors l'extraction SAD répond 403

  # GET /api/analytique/odata/{ensemble}
  Scénario: CE-07 — l'outil de BI lit les heures autorisées par le flux OData, sous pseudonyme
    Étant donné un compte de lecture SAD ouvert avec le flux OData activé
    Quand l'outil de BI lit l'ensemble SAD "heures_autorisees"
    Alors l'extraction SAD répond 200
    Et l'extraction SAD ne contient ni identifiant brut, ni nom, ni NAM, ni texte libre
    Et l'extraction SAD porte le pseudonyme de l'usager
