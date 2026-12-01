# language: fr
# US-558 — cas d'essai : src/bdd/cas-d-essai/US-558-points-d-entree-du-milieu-de-vie.md
Fonctionnalité: Points d'entrée du milieu de vie et du lieu d'intervention par défaut (addenda 1 Q15; US-558)

  Contexte:
    Étant donné un établissement neuf où l'usagère est inscrite

  Scénario: CE-01 et CE-02 — le domicile déclaré par l'intervenante, relu par le pilotage
    Quand l'intervenante déclare le milieu "DOMICILE" au "12, rue des Érables, Gaspé"
    Alors le milieu de vie répond 201
    Et la réponse du milieu de vie contient "Domicile"
    Quand le pilotage lit le milieu de vie
    Alors le milieu de vie répond 200
    Et la réponse du milieu de vie contient "12, rue des Érables, Gaspé"

  Scénario: CE-03 — un jour illisible est refusé
    Quand l'intervenante déclare le milieu "DOMICILE" au "12, rue des Érables" depuis "pas-une-date"
    Alors le milieu de vie répond 400

  Scénario: CE-04 — le pilotage ne modifie pas la fiche
    Quand le pilotage déclare le milieu "DOMICILE" au "12, rue des Érables"
    Alors le milieu de vie répond 403

  Scénario: CE-05 — un usager inconnu est introuvable
    Quand le pilotage lit le milieu de vie d'un usager inconnu
    Alors le milieu de vie répond 404

  Scénario: CE-06 — un milieu sans adresse est refusé, en clair
    Quand l'intervenante déclare le milieu "DOMICILE" au ""
    Alors le milieu de vie répond 422
    Et la réponse du milieu de vie contient "Un milieu de vie a une adresse"

  Scénario: CE-07 — la planification lit le lieu par défaut
    Étant donné le milieu "DOMICILE" déclaré au "12, rue des Érables, Gaspé"
    Quand le pilotage lit le lieu par défaut de l'usagère
    Alors le milieu de vie répond 200
    Et la réponse du milieu de vie contient "12, rue des Érables, Gaspé"

  Scénario: CE-08 — un jour illisible est refusé
    Quand le pilotage lit le lieu par défaut de l'usagère au jour "pas-une-date"
    Alors le milieu de vie répond 400

  Scénario: CE-09 — l'intervenante ne planifie pas
    Quand l'intervenante lit le lieu par défaut de l'usagère
    Alors le milieu de vie répond 403

  Scénario: CE-10 — un autre établissement ne voit pas l'usagère
    Quand le pilotage d'un autre établissement lit le lieu par défaut de l'usagère
    Alors le milieu de vie répond 404

  Scénario: CE-11 — une visite planifiée sans lieu se fait au milieu de vie
    Étant donné le milieu "DOMICILE" déclaré au "12, rue des Érables, Gaspé"
    Quand le pilotage planifie une visite à l'usagère sans lieu
    Alors le milieu de vie répond 201
    Et l'occurrence planifiée a lieu au "12, rue des Érables, Gaspé"
