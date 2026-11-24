# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-436-reconciliation-des-saisies-de-terrain.md
Fonctionnalité: La réconciliation des saisies de terrain en conflit (Devis 6.9, US-436)
  Une saisie faite hors ligne qui n'a pas pu s'appliquer au retour du réseau reste au serveur; l'équipe de la
  visite l'applique sous la version du service qu'elle a lue, ou l'écarte avec un motif, une seule fois.

  Scénario: CE-01 — appliquer sous la version lue
    Étant donné une confirmation hors ligne en conflit, le service étant à la version 1
    Quand l'équipe applique la saisie en conflit lue à la version 1
    Alors la saisie en conflit est appliquée sous la version 1

  Scénario: CE-02 — le service a encore changé depuis la lecture
    Étant donné une confirmation hors ligne en conflit, le service étant à la version 2
    Quand l'équipe applique la saisie en conflit lue à la version 1
    Alors la réconciliation est refusée parce que "a changé depuis votre lecture"

  Scénario: CE-03 — une note ne remplace rien
    Étant donné une note hors ligne en conflit, le service étant à la version 2
    Quand l'équipe applique la saisie en conflit lue à la version 0
    Alors la saisie en conflit est appliquée sous la version 2

  Scénario: CE-04 — écarter est motivé
    Étant donné une confirmation hors ligne en conflit, le service étant à la version 1
    Quand l'équipe écarte la saisie en conflit sans motif
    Alors la réconciliation est refusée parce que "exige un motif"

  Scénario: CE-05 — écarter garde le motif
    Étant donné une confirmation hors ligne en conflit, le service étant à la version 1
    Quand l'équipe écarte la saisie en conflit pour le motif "Visite annulée"
    Alors la saisie en conflit est écartée pour le motif "Visite annulée"

  Scénario: CE-06 — une seule décision
    Étant donné une confirmation hors ligne en conflit, le service étant à la version 1
    Quand l'équipe écarte la saisie en conflit pour le motif "Visite annulée"
    Et l'équipe applique la saisie en conflit lue à la version 1
    Alors la réconciliation est refusée parce que "déjà été appliquée ou écartée"
