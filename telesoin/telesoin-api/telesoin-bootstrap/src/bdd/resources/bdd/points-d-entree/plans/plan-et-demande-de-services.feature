# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-493-plan-et-demande-de-services.md
@US-493
Fonctionnalité: Le plan d'intervention lié à sa demande de services (Devis 4.2, US-493, ADR-0124)
  Le plan découle d'une demande de son usager, choisie parmi celles que la personne peut lire, vérifiée au
  serveur dans la vraie base, et nommée des deux côtés sans qu'un module lise les tables de l'autre.

  Contexte:
    Étant donné un établissement neuf où Louise et Rita ont chacune une demande de services

  Scénario: CE-01 — les demandes proposées sont celles de l'usagère, nommées
    Quand l'intervenante demande les demandes d'où un plan de Louise peut découler
    Alors le lien répond 200
    Et une seule demande est proposée : « Soins infirmiers — Soins de plaie », à l'état « Reçue »

  Scénario: CE-02 — le plan ouvert sur la demande de Louise se lit des deux côtés
    Quand l'intervenante ouvre un plan de Louise sur la demande de Louise
    Alors le lien répond 201
    Et le plan relu nomme sa demande « Soins infirmiers — Soins de plaie »
    Et la demande relue nomme le plan « PI de Louise »

  Scénario: CE-03 — la demande d'une autre usagère est refusée
    Quand l'intervenante ouvre un plan de Louise sur la demande de Rita
    Alors le lien répond 422
    Et le refus dit « concerne un autre usager »
    Et Louise n'a aucun plan

  Scénario: CE-04 — la demande d'un autre établissement est introuvable
    Étant donné une demande de services reçue dans un autre établissement
    Quand l'intervenante ouvre un plan de Louise sur la demande de l'autre établissement
    Alors le lien répond 422
    Et le refus dit « introuvable dans votre établissement »
    Et Louise n'a aucun plan

  Scénario: CE-05 — un usager ne lit pas les demandes d'origine possibles
    Quand un usager demande les demandes d'où un plan de Louise peut découler
    Alors le lien répond 403

  Scénario: CE-06 — un usager inconnu est introuvable
    Quand l'intervenante demande les demandes d'origine possibles d'un usager inconnu
    Alors le lien répond 404

  Scénario: CE-07 — un identifiant mal formé est refusé à la frontière
    Quand l'intervenante demande les demandes d'origine possibles de "pas-un-uuid"
    Alors le lien répond 400
