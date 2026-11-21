# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-402-intervention-a-deux-a-l-assignation.md
Fonctionnalité: La consigne qui exige deux intervenants, à l'assignation (Devis 3.5, US-402, ADR-0055)
  Une consigne de sécurité en vigueur dont la catégorie exige deux intervenants refuse, ou fait avertir selon
  la règle de l'établissement, l'assignation qui laisserait un intervenant seul chez l'usager.

  Contexte:
    Étant donné l'équipe SAD où inf.a travaille en semaine de 8 h à 16 h et inf.b n'a aucun horaire
    Et Louise, dont une consigne « Intervention à deux » en vigueur dit "Chien agressif"

  Scénario: CE-01 — seule, l'assignation est bloquée et la consigne dite
    Étant donné une visite à domicile chez Louise planifiée mardi entre 09:00 et 11:00
    Quand le pilotage assigne "inf.a" avec le motif "Urgence"
    Alors l'assignation est bloquée par le conflit "DEUX_INTERVENANTS_REQUIS"
    Et le conflit dit "Intervention à deux : Chien agressif"

  Scénario: CE-02 — à deux, l'assignation passe
    Étant donné une visite à domicile chez Louise planifiée mardi entre 09:00 et 11:00
    Quand le pilotage a assigné "inf.a" et "inf.b" avec le motif "Visite à deux"
    Alors l'occurrence compte les participants "inf.a, inf.b"

  Scénario: CE-03 — la consigne retirée ne contrôle plus rien
    Étant donné une visite à domicile chez Louise planifiée mardi entre 09:00 et 11:00
    Mais la consigne a été retirée
    Quand le pilotage assigne "inf.a" sans motif
    Alors l'occurrence compte les participants "inf.a"
    Et aucun avertissement n'a été accepté

  Scénario: CE-04 — l'établissement n'en fait qu'un avertissement
    Étant donné l'établissement n'en fait qu'un avertissement
    Et une visite à domicile chez Louise planifiée mardi entre 09:00 et 11:00
    Quand le pilotage assigne "inf.a" sans motif
    Alors l'assignation attend un motif pour le conflit "DEUX_INTERVENANTS_REQUIS"
