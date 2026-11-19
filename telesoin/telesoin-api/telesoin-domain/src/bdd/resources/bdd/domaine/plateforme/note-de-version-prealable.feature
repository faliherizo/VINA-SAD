# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI16-note-de-version-prealable.md
Fonctionnalité: Note de version publiée avant la mise à jour (Devis 15.3, ADR-0038)
  La documentation d'une mise à jour présente nouveautés, modifications, impacts connus et actions
  attendues, par public; elle paraît avant la date d'effet en production, puis ne change plus.

  Contexte:
    Étant donné une note pour la version "2.4.0" qui paraît le "2026-12-01" et prend effet le "2026-12-08"

  Scénario: CE-01 — un brouillon garde ses rubriques et ses publics, et ne paraît pas
    Quand l'exploitation la rédige avec ces éléments :
      | rubrique        | public          | texte                             |
      | NOUVEAUTE       | UTILISATEURS    | Export des données en JSON Lines  |
      | ACTION_ATTENDUE | ADMINISTRATEURS | Relire le dictionnaire de données |
    Alors la note est un brouillon de 2 éléments
    Et l'élément 2 est une action attendue des administrateurs
    Et la note ne paraît pas le "2026-12-05"

  Scénario: CE-02 — la note paraît avant la date d'effet, jamais le jour même
    Quand l'exploitation rédige une note qui paraît le "2026-12-08" et prend effet le "2026-12-08"
    Alors la rédaction est refusée

  Scénario: CE-03 — publiée, la note paraît à sa date, avant la date d'effet
    Étant donné la note rédigée avec une nouveauté
    Quand l'exploitation la publie le "2026-11-25"
    Alors la note est publiée
    Et la note ne paraît pas le "2026-11-30"
    Et la note paraît le "2026-12-01"
    Et la mise à jour n'est pas en vigueur le "2026-12-07"
    Et la mise à jour est en vigueur le "2026-12-08"

  Scénario: CE-04 — publiée le jour de la date d'effet, elle ne serait plus préalable
    Étant donné la note rédigée avec une nouveauté
    Quand l'exploitation la publie le "2026-12-08"
    Alors la publication est refusée

  Scénario: CE-05 — une note sans nouveauté ni modification ne se publie pas
    Étant donné la note rédigée avec une seule action attendue
    Quand l'exploitation la publie le "2026-11-25"
    Alors la publication est refusée

  Scénario: CE-06 — une note publiée est figée
    Étant donné la note rédigée avec une nouveauté
    Et la note publiée le "2026-11-25"
    Quand l'exploitation tente de la modifier puis de la republier
    Alors les deux gestes sont refusés
