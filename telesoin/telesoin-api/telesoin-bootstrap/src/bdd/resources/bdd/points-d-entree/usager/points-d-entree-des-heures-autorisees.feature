# language: fr
# US-559 — cas d'essai : src/bdd/cas-d-essai/US-559-points-d-entree-des-heures-autorisees.md
Fonctionnalité: Points d'entrée des heures autorisées CES/AAD au dossier (addenda 1 Q27, Q37; US-559)

  Contexte:
    Étant donné un établissement neuf où l'usagère en allocation directe est inscrite

  Scénario: CE-01 et CE-02 — les heures inscrites par l'intervenante, relues par le pilotage
    Quand l'intervenante autorise "12" heures par semaine de "SOINS_INFIRMIERS"
    Alors les heures autorisées répondent 201
    Et la réponse des heures autorisées contient "EN_VIGUEUR"
    Quand le pilotage lit les heures autorisées
    Alors les heures autorisées répondent 200
    Et la réponse des heures autorisées contient "Soins infirmiers"
    Et la réponse des heures autorisées contient "D-2026-118"

  Scénario: CE-03 — une décision nouvelle remplace l'ancienne
    Étant donné "12" heures par semaine autorisées à l'usagère
    Quand l'intervenante autorise "15" heures par semaine en remplacement des précédentes
    Alors les heures autorisées répondent 201
    Et la réponse des heures autorisées contient "REMPLACEE"

  Scénario: CE-04 — un jour illisible est refusé
    Quand l'intervenante autorise "12" heures par semaine depuis "pas-une-date"
    Alors les heures autorisées répondent 400

  Scénario: CE-05 — le pilotage ne modifie pas la fiche
    Quand le pilotage autorise "12" heures par semaine
    Alors les heures autorisées répondent 403

  Scénario: CE-06 — un usager inconnu est introuvable
    Quand le pilotage lit les heures autorisées d'un usager inconnu
    Alors les heures autorisées répondent 404

  Scénario: CE-07 — plus d'heures que la semaine n'en compte, refusé en clair
    Quand l'intervenante autorise "169" heures par semaine de "SOINS_INFIRMIERS"
    Alors les heures autorisées répondent 422
    Et la réponse des heures autorisées contient "On n'autorise pas plus d'heures que la période n'en compte."

  Scénario: CE-08 — un autre établissement ne voit pas l'usagère
    Étant donné "12" heures par semaine autorisées à l'usagère
    Quand le pilotage d'un autre établissement lit les heures autorisées de l'usagère
    Alors les heures autorisées répondent 404

  Scénario: CE-09 — des heures effectuées glissées dans la requête ne sont pas reçues
    Quand l'intervenante autorise "12" heures par semaine en y joignant "30" heures effectuées
    Alors les heures autorisées répondent 201
    Et la réponse des heures autorisées ne porte aucune heure effectuée
