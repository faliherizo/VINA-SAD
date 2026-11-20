# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-413-consulter-les-charges-et-attribuer-les-cas.md
Fonctionnalité: Consulter les charges et attribuer les cas selon ses droits (Devis 5.9, 5.10, US-413)
  Le pilotage lit la charge de travail de ses équipes et confie les usagers aux intervenants; la portée
  d'équipe et le refus par défaut s'appliquent à chaque geste.

  Contexte:
    Étant donné une équipe SAD où la visite de Louise, de 60 minutes, assignée à "inf.a", a été rendue en 45 minutes

  Scénario: CE-01 — planifié contre réalisé, par intervenant
    Quand le pilotage consulte la charge de travail de l'équipe SAD
    Alors la charge de travail de "inf.a" est de 60 minutes planifiées et 45 réalisées

  Scénario: CE-02 — filtrée par territoire de résidence
    Quand le pilotage consulte la charge de travail de l'équipe SAD pour le territoire "ROCHER"
    Alors la charge de travail de "inf.a" est de 0 minutes planifiées et 0 réalisées

  Scénario: CE-03 — une équipe hors de sa portée est introuvable
    Quand le pilotage de nuit consulte la charge de travail de l'équipe SAD
    Alors la charge consultée est introuvable

  Scénario: CE-04 — sans permission, pas de charge
    Quand l'intervenante consulte la charge de travail de l'équipe SAD
    Alors la charge est refusée faute de droit

  Scénario: CE-05 — attribuer Louise, puis lire sa charge contre la cible
    Quand le pilotage attribue Louise à "inf.a" comme "INTERVENANT_PIVOT"
    Alors l'historique de Louise montre "inf.a" actif
    Et la charge de cas de "inf.a" est de 1 usager pour une cible de 2

  Scénario: CE-06 — un pivot n'a qu'un titulaire
    Étant donné le pilotage a attribué Louise à "inf.a" comme "INTERVENANT_PIVOT"
    Quand le pilotage attribue Louise à "inf.b" comme "INTERVENANT_PIVOT"
    Alors le geste sur la charge est refusé avec le message "un titulaire"

  Scénario: CE-07 — terminer l'attribution la garde à l'historique
    Étant donné le pilotage a attribué Louise à "inf.a" comme "INTERVENANT_PIVOT"
    Quand le pilotage termine cette attribution pour « Réorientation »
    Alors l'historique de Louise montre "inf.a" terminé
    Et la charge de cas de "inf.a" est de 0 usager pour une cible de 2

  Scénario: CE-08 — on n'attribue pas hors de sa portée
    Quand le pilotage de nuit attribue Louise à "inf.a" comme "PROFESSIONNEL"
    Alors le geste sur la charge est refusé avec le message "membre d'une équipe"
