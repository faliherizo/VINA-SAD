# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-585-derogation-aux-conflits-d-assignation.md
Fonctionnalité: Dérogation tracée à un conflit d'assignation (Devis 5.3, 5.5, US-585)
  Un conflit bloquant ne se lève que par une dérogation demandée en toutes lettres, par une personne qui en a la
  permission, avec un motif; le conflit levé garde sa gravité, pour que la trace dise qu'on a dérogé à la règle.

  Scénario: CE-585-01 — sans la permission de déroger, le blocage tient
    Étant donné un blocage pour compétence manquante
    Et une personne qui n'a pas la permission de déroger
    Quand elle demande la dérogation avec le motif "Urgence"
    Alors l'assignation est bloquée, sans dérogation possible

  Scénario: CE-585-02 — une dérogation n'est jamais implicite
    Étant donné un blocage pour compétence manquante
    Et une personne qui a la permission de déroger
    Quand elle tranche avec le motif "Urgence" sans demander la dérogation
    Alors l'assignation est bloquée, et la dérogation lui est offerte

  Scénario: CE-585-03 — une dérogation sans motif est refusée
    Étant donné un blocage pour compétence manquante
    Et une personne qui a la permission de déroger
    Quand elle demande la dérogation sans motif
    Alors l'assignation est bloquée, et la dérogation lui est offerte

  Scénario: CE-585-04 et CE-585-05 — la dérogation lève le blocage et se consigne
    Étant donné un blocage pour compétence manquante
    Et une personne qui a la permission de déroger
    Quand elle demande la dérogation avec le motif "Seule infirmière de garde"
    Alors le conflit est rendu pour être consigné avec sa gravité BLOCAGE
    Et le participant consigné avec ce motif est une dérogation

  Scénario: CE-585-06 — la dérogation ne dispense pas du motif des avertissements
    Étant donné un avertissement de chevauchement
    Et une personne qui a la permission de déroger
    Quand elle demande la dérogation sans motif
    Alors l'assignation attend un motif, sans être bloquée

  Scénario: CE-585-07 — un déplacement levé par dérogation garde son motif et la gravité du conflit
    Étant donné un blocage d'indisponibilité au déplacement
    Et une personne qui a la permission de déroger
    Quand elle demande la dérogation avec le motif "Seule infirmière de garde"
    Alors le déplacement consigné garde le motif "Seule infirmière de garde" et le conflit en gravité BLOCAGE
    Et ce déplacement est une dérogation

  Scénario: CE-585-08 — un conflit accepté au déplacement exige un motif
    Étant donné un avertissement de chevauchement
    Quand le déplacement est consigné sans motif avec ce conflit accepté
    Alors le déplacement est refusé : le motif est obligatoire

  Scénario: CE-585-09 — un déplacement sans conflit ne garde aucun motif
    Quand un déplacement sans conflit est consigné avec le motif "Inutile"
    Alors le déplacement est consigné sans motif, et ce n'est pas une dérogation
