# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-consignation-des-plans-et-des-mesures.md
Fonctionnalité: Plans et mesures sous les règles de consignation, types de plan ciblés (Devis 4.1, 4.9, ADR-0056)
  Un type de plan et un paramètre mesuré se règlent comme un type de note ou un formulaire : la règle dit quels
  champs d'exercice les consignent, et le refus nomme le geste réservé. Un type de plan se cible comme un
  formulaire enrichi.

  Scénario: CP-01 — sans règle, un type de plan et un paramètre restent ouverts
    Étant donné aucune règle définie pour un type de plan ni pour un paramètre
    Quand un compte sans champ d'exercice rédige ce plan puis saisit ce paramètre
    Alors les deux lui sont ouverts

  Plan du scénario: CP-02 à CP-04 — une règle réservée au champ « infirmière »
    Étant donné une règle de nature "<nature>" réservée au champ "INFIRMIERE"
    Quand un compte du champ "<champ>" veut consigner cette information
    Alors la consignation lui est <decision>, avec le geste "<geste>"

    Exemples:
      | nature              | champ          | decision | geste                                  |
      | TYPE_DE_PLAN        | TRAVAIL_SOCIAL | refusée  | rédiger ce type de plan d'intervention |
      | PARAMETRE_DE_MESURE | TRAVAIL_SOCIAL | refusée  | saisir ce paramètre pour un usager     |
      | PARAMETRE_DE_MESURE | INFIRMIERE     | ouverte  | saisir ce paramètre pour un usager     |

  Scénario: CP-05 — un type de plan sans ciblage est proposé partout
    Étant donné un type de plan sans ciblage
    Quand la situation de rédaction est inconnue
    Alors le type est proposé

  Scénario: CP-06 — un type ciblé n'est pas proposé hors de sa profession et de son contexte
    Étant donné un type de plan ciblé sur la profession "INFIRMIERE" et le contexte "DOMICILE"
    Quand une personne de profession "TRAVAILLEUR_SOCIAL" rédige sans contexte déclaré
    Alors le type n'est pas proposé, pour les motifs "profession hors de : INFIRMIERE" et "contexte d'intervention hors de : DOMICILE"
    Et l'ouverture d'un plan de ce type est refusée

  Scénario: CP-07 — un type ciblé est proposé dans la situation visée
    Étant donné un type de plan ciblé sur la profession "INFIRMIERE" et le contexte "DOMICILE"
    Quand une personne de profession "INFIRMIERE" rédige dans le contexte "DOMICILE"
    Alors le type est proposé
