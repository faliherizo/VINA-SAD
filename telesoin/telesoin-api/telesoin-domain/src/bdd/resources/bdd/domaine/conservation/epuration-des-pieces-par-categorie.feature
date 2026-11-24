# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-442-epuration-des-pieces-par-categorie.md
Fonctionnalité: L'épuration des pièces jointes d'une catégorie documentaire (Devis 16.19, US-442, ADR-0091)
  Une catégorie de conservation peut viser les pièces jointes d'une catégorie documentaire, à l'intérieur du
  dossier : seules ces pièces échoient et s'effacent, les gels les retiennent, et le rapport nomme chacune.

  Contexte:
    Étant donné une conservation des pièces où nous sommes le "2026-11-19"
    Et une catégorie de conservation des pièces qui vise la catégorie documentaire "PHOTO_CLINIQUE"

  Scénario: CE-01 — à fixer, aucune pièce n'est proposée
    Étant donné une pièce "PHOTO_CLINIQUE" déposée le "2000-01-01"
    Quand on repère les pièces échues
    Alors aucune pièce n'est proposée
    Et une raison des pièces dit "À fixer par l'établissement"

  Scénario: CE-02 — seule la pièce déposée avant le seuil est échue
    Étant donné la règle des pièces fixée à 24 mois après le dépôt
    Et une pièce "PHOTO_CLINIQUE" déposée le "2024-11-18"
    Et une pièce "PHOTO_CLINIQUE" déposée le "2024-11-19"
    Quand on repère les pièces échues
    Alors 1 pièce est proposée pour l'usager, sous le seuil du "2024-11-19"

  Scénario: CE-03 — une autre catégorie documentaire n'est pas touchée
    Étant donné la règle des pièces fixée à 24 mois après le dépôt
    Et une pièce "LETTRE" déposée le "2000-01-01"
    Quand on repère les pièces échues
    Alors aucune pièce n'est proposée

  Scénario: CE-04 — le gel de l'usager retient ses pièces
    Étant donné la règle des pièces fixée à 24 mois après le dépôt
    Et une pièce "PHOTO_CLINIQUE" déposée le "2020-01-01"
    Et un gel posé sur l'usager des pièces
    Quand on repère les pièces échues
    Alors aucune pièce n'est proposée
    Et une raison des pièces dit "retenue(s) par un gel"

  Scénario: CE-05 — le gel de la catégorie retient toutes ses pièces
    Étant donné la règle des pièces fixée à 24 mois après le dépôt
    Et une pièce "PHOTO_CLINIQUE" déposée le "2020-01-01"
    Et un gel posé sur la catégorie des pièces
    Quand on repère les pièces échues
    Alors aucune pièce n'est proposée
    Et une raison des pièces dit "est gelée"

  Scénario: CE-06 — une catégorie qui ne désigne rien n'épure rien
    Étant donné une catégorie de conservation des pièces qui ne désigne aucune catégorie documentaire
    Quand on repère les pièces échues
    Alors une raison des pièces dit "ne désigne aucune catégorie de pièce jointe"

  Scénario: CE-07 — l'approbation des pièces n'ouvre pas le dossier
    Étant donné une proposition d'effacer les pièces de l'usager, faite par "ordonnanceur"
    Quand "admin.b" approuve l'effacement des pièces
    Alors l'approbation ouvre l'effacement des pièces de l'usager, mais pas la destruction de son dossier

  Scénario: CE-08 — une destruction de pièces nomme ses pièces
    Quand on cible une destruction de pièces jointes qui n'en nomme aucune
    Alors la destruction de pièces est refusée parce que "nomme chacune de ses pièces"

  Scénario: CE-09 — le rapport nomme chaque pièce effacée
    Quand le rapport consigne l'effacement de 2 pièces
    Alors le résultat est "Détruit" et nomme 2 pièces
