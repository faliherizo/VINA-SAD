# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-453-formulaires-enrichis-dans-les-modeles.md
Fonctionnalité: La définition enrichie d'un formulaire voyage dans les modèles de paramétrage (Devis 1.2, DYN-06, US-453)
  Sections, calculs, conditions, validations croisées, préremplissage et applicabilité se capturent avec le
  formulaire, se vérifient dans la cible comme à la conception, et se réimportent à l'identique.

  Contexte:
    Étant donné une évaluation enrichie publiée par l'établissement pilote

  Scénario: CM-01 — la capture emporte la définition enrichie
    Quand l'exploitation capture le formulaire du pilote
    Alors le modèle porte 1 section, 3 champs enrichis, 1 validation et l'applicabilité "INFIRMIERE"

  Scénario: CM-02 — le formulaire se réimporte à l'identique
    Quand l'exploitation capture le formulaire du pilote
    Et l'exploitation l'applique à l'établissement cible
    Alors l'application rapporte "AJOUTE"
    Et publié dans la cible, il se recapture égal au modèle

  Scénario: CM-03 — une seconde application ne change rien
    Quand l'exploitation capture le formulaire du pilote
    Et l'exploitation l'applique à l'établissement cible
    Et l'exploitation l'applique de nouveau à l'établissement cible
    Alors l'application rapporte "DEJA_PRESENT"

  Scénario: CM-04 — une expression hors du langage borné est refusée
    Quand l'exploitation capture le formulaire du pilote
    Et une validation du modèle porte l'expression "System.exit(0)"
    Et l'exploitation l'applique à l'établissement cible
    Alors l'application rapporte "REFUSE"
    Et la cible n'a aucun brouillon de ce formulaire

  Scénario: CM-05 — un code d'applicabilité inconnu de la cible est refusé
    Quand l'exploitation capture le formulaire du pilote
    Et l'applicabilité du modèle nomme le territoire "T-INCONNU"
    Et l'exploitation l'applique à l'établissement cible
    Alors l'application rapporte "REFUSE" pour le motif "T-INCONNU"
