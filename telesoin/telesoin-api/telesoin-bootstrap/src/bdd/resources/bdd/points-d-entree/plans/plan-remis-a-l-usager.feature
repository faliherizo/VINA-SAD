# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-563-plan-remis-a-l-usager.md
@US-563
Fonctionnalité: Le plan remis à l'usager (Devis 4.2, addenda 1 Q19; ADR-0179)
  Le plan se remet à l'usager en format électronique ou imprimable : un PDF/A-2b, dans la version en vigueur ou celle
  qu'on désigne, en français ou en anglais, sous les droits de la lecture du plan, journalisé.

  Contexte:
    Étant donné un établissement neuf où le PTI de Louise a deux versions

  Scénario: CE-01 — par défaut, la version en vigueur, en français
    Quand l'intervenante remet le plan de Louise
    Alors la remise répond 200
    Et le document est un PDF « plan-d-intervention-v2.pdf », non mis en cache
    Et le document dit « Objectif : Cicatrisation complète »
    Et la remise est journalisée, Louise nommée

  Scénario: CE-02 — une version désignée, en anglais
    Quand le pilotage remet la version 1 du plan de Louise en "en"
    Alors la remise répond 200
    Et le document dit « Intervention plan handed to the user »
    Et le document dit « Caution: a more recent version of this plan is in effect »

  Scénario: CE-03 — une langue où le document n'est pas rédigé est refusée
    Quand l'intervenante remet le plan de Louise en "de"
    Alors la remise répond 422
    Et le refus de la remise dit « Le plan ne se remet pas en « de » »

  Scénario: CE-04 — une version absente ne se remet pas
    Quand l'intervenante remet la version 9 du plan de Louise
    Alors la remise répond 404

  Scénario: CE-05 — un numéro de version invalide est refusé
    Quand l'intervenante remet la version 0 du plan de Louise
    Alors la remise répond 400

  Scénario: CE-06 — refus par défaut
    Quand un compte d'usager remet le plan de Louise
    Alors la remise répond 403

  Scénario: CE-07 — cloisonnement des établissements
    Quand une intervenante d'un autre établissement remet le plan de Louise
    Alors la remise répond 404
