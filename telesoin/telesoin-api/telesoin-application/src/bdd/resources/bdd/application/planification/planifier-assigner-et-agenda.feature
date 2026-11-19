# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-405-planifier-assigner-et-consulter-l-agenda.md
Fonctionnalité: Planifier, assigner et consulter l'agenda selon ses droits (Devis 5.2, 5.3, 5.8, US-405)
  Le pilotage planifie et assigne sous contrôle des conflits; chacun lit son agenda, et l'agenda d'une
  équipe ne se lit que dans sa portée.

  Contexte:
    Étant donné l'équipe SAD où inf.a travaille en semaine de 8 h à 16 h et inf.b n'a aucun horaire

  Scénario: CE-01 — le pilotage planifie une visite à domicile
    Quand le pilotage planifie une visite à domicile mardi entre 09:00 et 11:00
    Alors une occurrence est prévue à 09:00

  Scénario: CE-02 — une intervenante ne planifie pas
    Quand une intervenante planifie une visite à domicile mardi entre 09:00 et 11:00
    Alors la planification est refusée faute de droit

  Scénario: CE-03 — une assignation sans conflit
    Étant donné une visite à domicile planifiée mardi entre 09:00 et 11:00
    Quand le pilotage assigne "inf.a" sans motif
    Alors l'occurrence compte les participants "inf.a"
    Et aucun avertissement n'a été accepté

  Scénario: CE-04 — une indisponibilité attend un motif
    Étant donné une visite à domicile planifiée mardi entre 09:00 et 11:00
    Quand le pilotage assigne "inf.b" sans motif
    Alors l'assignation attend un motif pour le conflit "INDISPONIBILITE"

  Scénario: CE-05 — l'avertissement accepté est consigné avec son motif
    Étant donné une visite à domicile planifiée mardi entre 09:00 et 11:00
    Quand le pilotage assigne "inf.b" avec le motif "Remplacement"
    Alors l'occurrence compte les participants "inf.b"
    Et le participant "inf.b" porte le motif "Remplacement" et 1 avertissement accepté

  Scénario: CE-06 — une compétence manquante bloque
    Étant donné une visite à domicile planifiée mardi entre 09:00 et 11:00 qui requiert le permis de conduire
    Quand le pilotage assigne "inf.a" avec le motif "Urgence"
    Alors l'assignation est bloquée par le conflit "COMPETENCE_MANQUANTE"

  Scénario: CE-07 — l'agenda montre l'intervention conjointe et ses participants
    Étant donné une visite à domicile planifiée mardi entre 09:00 et 11:00
    Et le pilotage a assigné "inf.a" et "inf.b" avec le motif "Visite à deux"
    Quand "inf.a" lit son agenda de la semaine
    Alors son agenda du mardi montre la visite avec les participants "inf.a, inf.b"

  Scénario: CE-08 — l'agenda d'une autre équipe est hors de portée
    Étant donné une visite à domicile planifiée mardi entre 09:00 et 11:00
    Quand un pilote limité à l'équipe Nuit lit l'agenda de l'équipe SAD
    Alors l'agenda est introuvable
