# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-413-charges-de-travail-et-de-cas.md
Fonctionnalité: Charges de travail et charges de cas (Devis 5.9, 5.10, US-413)
  La charge de travail compare, en minutes, ce qui a été planifié à ce qui a été rendu, pour l'équipe et pour
  chacun de ses intervenants. La charge de cas confie des usagers aux intervenants, par attributions datées
  en ajout seul, et se compare à la cible que l'établissement a fixée.

  Scénario: CE-01 — planifié contre réalisé, pour l'équipe et pour l'intervenante
    Étant donné dans la charge de l'équipe une activité de 60 minutes assignée à "inf.a", rendue en 45 minutes
    Et dans la charge de l'équipe une activité de 30 minutes que personne n'a encore
    Quand la charge de travail de l'équipe est calculée pour ses membres "inf.a"
    Alors la charge de l'équipe compte 90 minutes planifiées et 45 réalisées
    Et la charge non assignée compte 30 minutes planifiées
    Et la charge de "inf.a" compte 60 minutes planifiées et 45 réalisées

  Scénario: CE-02 — une intervention conjointe compte une fois pour l'équipe, une fois pour chacun
    Étant donné dans la charge de l'équipe une activité de 60 minutes assignée à "inf.a,inf.b", jamais rendue
    Quand la charge de travail de l'équipe est calculée pour ses membres "inf.a,inf.b"
    Alors la charge de l'équipe compte 60 minutes planifiées et 0 réalisées
    Et la charge de "inf.a" compte 60 minutes planifiées et 0 réalisées
    Et la charge de "inf.b" compte 60 minutes planifiées et 0 réalisées

  Scénario: CE-03 — une occurrence annulée et jamais rendue ne compte pas
    Étant donné dans la charge de l'équipe une activité annulée de 60 minutes assignée à "inf.a"
    Quand la charge de travail de l'équipe est calculée pour ses membres "inf.a"
    Alors la charge de l'équipe compte 0 minutes planifiées et 0 réalisées
    Et la charge de "inf.a" compte 0 minutes planifiées et 0 réalisées

  Scénario: CE-04 — un membre sans activité a sa ligne
    Quand la charge de travail de l'équipe est calculée pour ses membres "inf.a,inf.c"
    Alors la charge de "inf.c" compte 0 minutes planifiées et 0 réalisées

  Scénario: CE-11 — les heures directes sont celles des modes directs avec l'usager
    Étant donné dans la charge de l'équipe une activité de 60 minutes assignée à "inf.a", rendue en 45 minutes
    Et dans la charge de l'équipe une coordination de 30 minutes assignée à "inf.a", rendue en 30 minutes
    Quand la charge de travail de l'équipe est calculée pour ses membres "inf.a", la visite seule étant directe
    Alors la charge de "inf.a" compte 90 minutes planifiées et 75 réalisées
    Et les heures directes de "inf.a" comptent 60 minutes planifiées et 45 réalisées
    Et les heures directes de l'équipe comptent 60 minutes planifiées et 45 réalisées

  Scénario: CE-05 — un rôle exclusif n'a qu'un titulaire à la fois
    Étant donné Louise attribuée à "inf.a" comme "pivot" depuis le "2027-03-01"
    Quand on attribue Louise à "inf.b" comme "pivot" le "2027-03-10"
    Alors l'attribution est refusée avec le message "un titulaire à la fois"

  Scénario: CE-06 — un rôle partagé se cumule
    Étant donné Louise attribuée à "inf.a" comme "professionnel" depuis le "2027-03-01"
    Quand on attribue Louise à "inf.b" comme "professionnel" le "2027-03-10"
    Alors l'attribution est acceptée

  Scénario: CE-07 — une attribution terminée ne compte plus à compter de sa fin
    Étant donné Louise attribuée à "inf.a" comme "pivot" depuis le "2027-03-01"
    Quand l'attribution de Louise prend fin le "2027-03-15"
    Alors l'attribution de Louise compte le "2027-03-14" mais plus le "2027-03-15"

  Scénario: CE-08 — on n'attribue pas à compter de demain
    Quand on attribue Louise à "inf.b" comme "pivot" le "2027-03-16"
    Alors l'attribution est refusée avec le message "au plus tard aujourd'hui"

  Plan du scénario: CE-09 et CE-10 — la charge de cas se compare à la cible fixée
    Quand un intervenant suit <usagers> usagers pour une cible de <cible>
    Alors son dépassement est de <depassement> et sa charge de <pourcentage> pour cent de la cible

    Exemples:
      | usagers | cible | depassement | pourcentage |
      | 32      | 25    | 7           | 128         |
      | 12      | 0     | 0           | -1          |
