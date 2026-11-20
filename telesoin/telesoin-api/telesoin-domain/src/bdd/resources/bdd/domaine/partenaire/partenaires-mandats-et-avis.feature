# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-424-partenaires-mandats-et-avis.md
Fonctionnalité: Répertoire des partenaires, mandat et avis du portail (Devis 8.1 à 8.6, US-424)
  Le répertoire tient la fiche d'un partenaire en versions; une entente borne ce qu'on peut lui confier; le
  mandat est son titre d'accès; le portail l'avise de ce qui l'attend.

  Scénario: CE-01 — une fiche complète est acceptée
    Quand le partenaire "EÉSAD de la Côte" est décrit avec un téléphone, le territoire "GASPE", un service et un responsable
    Alors la fiche du partenaire est acceptée et active

  Scénario: CE-02 — une suspension sans motif est refusée
    Quand le partenaire "EÉSAD de la Côte" est décrit suspendu sans motif
    Alors la règle du partenaire refuse avec le message "dit pourquoi"

  Scénario: CE-03 — une fiche identique n'est pas une version
    Étant donné le partenaire "EÉSAD de la Côte" inscrit au répertoire
    Quand sa fiche est modifiée sans rien changer
    Alors la règle du partenaire refuse avec le message "Rien n'a changé"

  Scénario: CE-04 — suspendre, c'est une version de plus
    Étant donné le partenaire "EÉSAD de la Côte" inscrit au répertoire
    Quand il est suspendu pour le motif "Entente échue"
    Alors le partenaire a 2 versions et n'est plus actif

  Plan du scénario: CE-05 — une entente couvre son service du premier au dernier jour
    Étant donné une entente du "2027-01-01" au "2027-12-31" sur l'aide à domicile
    Quand on demande si elle couvre l'aide à domicile le "<jour>"
    Alors la réponse de l'entente est "<couvre>"

    Exemples:
      | jour       | couvre |
      | 2027-12-31 | oui    |
      | 2028-01-01 | non    |

  Scénario: CE-06 — on n'écrit plus sur un mandat terminé
    Étant donné un mandat terminé
    Quand on exige qu'il soit en cours
    Alors la règle du partenaire refuse avec le message "a pris fin"

  Scénario: CE-07 — un signalement se prend en charge une fois
    Étant donné un signalement déjà pris en charge
    Quand il est pris en charge de nouveau
    Alors la règle du partenaire refuse avec le message "déjà pris en charge"

  Scénario: CE-08 — les actions requises passent avant les simples avis
    Étant donné un mandat terminé par l'établissement il y a une heure
    Et une demande en attente de réponse depuis 90 jours
    Quand les avis du portail sont composés
    Alors les avis sont, dans l'ordre, "NOUVELLE_DEMANDE" puis "MANDAT_TERMINE"

  Plan du scénario: CE-09 — un mandat couvre les occurrences de sa demande à partir de son début
    Étant donné un mandat confié le "2027-02-01" sur une demande
    Quand on demande s'il couvre une occurrence de "<demande>" le "<jour>"
    Alors la réponse du mandat est "<couvre>"

    Exemples:
      | demande           | jour       | couvre |
      | cette demande     | 2027-02-02 | oui    |
      | cette demande     | 2027-01-31 | non    |
      | une autre demande | 2027-02-02 | non    |
