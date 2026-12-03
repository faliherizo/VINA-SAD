# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-582-competences-echues-aux-routes.md
Fonctionnalité: Une compétence échue ne qualifie plus pour les routes (US-582, ADR-0185, critères 5.3 et 6.1)
  La composition des routes juge les compétences comme l'assignation : la date de validité est incluse, et se lit au
  jour des occurrences routées. Échue, la compétence ne propose plus l'intervenant.

  Contexte:
    Étant donné une visite du mardi 2026-11-24 qui exige le permis de conduire, et inf.a seule en quart ce jour-là

  Scénario: CE-582-R1 — valide jusqu'au jour même, elle qualifie
    Étant donné que le permis de inf.a est valide jusqu'au "2026-11-24"
    Quand le pilotage compose les routes du mardi
    Alors la visite est dans la route de inf.a

  Scénario: CE-582-R2 — échue la veille, elle ne qualifie plus
    Étant donné que le permis de inf.a est valide jusqu'au "2026-11-23"
    Quand le pilotage compose les routes du mardi
    Alors la visite reste hors des routes, faute d'intervenant compétent

  Scénario: CE-582-R3 — sans échéance, elle qualifie
    Étant donné que le permis de inf.a n'a pas de date de validité
    Quand le pilotage compose les routes du mardi
    Alors la visite est dans la route de inf.a
