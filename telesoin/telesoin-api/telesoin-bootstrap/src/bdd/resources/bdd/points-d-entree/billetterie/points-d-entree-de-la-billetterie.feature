# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-457-points-d-entree-de-la-billetterie.md
Fonctionnalité: Points d'entrée de la billetterie du soutien (Devis 14.1, 14.2, 13.8; US-457)
  L'établissement ouvre et suit ses demandes de soutien; le soutien de la plateforme les traite; Alertmanager en ouvre
  pour les alertes P1 et P2; le rapport du mois en mesure les délais — dans l'application démarrée, sur PostgreSQL.

  Contexte:
    Étant donné un établissement neuf pour la billetterie

  Scénario: CE-01 — une intervenante ouvre une demande et la retrouve dans sa liste
    Quand l'intervenante "louise.bdd" ouvre une demande "Agenda vide"
    Alors la billetterie répond 201
    Et la demande porte un numéro de référence, à l'état "OUVERT", avec son échéance de prise en charge
    Et l'intervenante "louise.bdd" retrouve la demande dans sa liste

  Scénario: CE-02 — une saisie incomplète est refusée
    Quand l'intervenante "louise.bdd" ouvre une demande ""
    Alors la billetterie répond 400

  Scénario: CE-03 — un usager n'ouvre pas de demande
    Quand un usager ouvre une demande
    Alors la billetterie répond 403

  Scénario: CE-04 — la demande d'un autre établissement est introuvable
    Étant donné l'intervenante "louise.bdd" a ouvert une demande
    Quand une intervenante d'un autre établissement cherche la demande de soutien
    Alors la billetterie répond 404

  Scénario: CE-05 — le soutien traite, la demandeuse suit jusqu'à la fermeture
    Étant donné l'intervenante "louise.bdd" a ouvert une demande
    Quand le soutien trouve la demande dans sa file
    Et le soutien fait "qualification" avec {"priorite": "P3"}
    Et le soutien fait "prise-en-charge" avec {}
    Et le soutien fait "commentaires" avec {"texte": "Piste interne.", "interne": true}
    Et le soutien fait "resolution" avec {"texte": "Index reconstruit."}
    Et l'intervenante "louise.bdd" fait "commentaires" avec {"texte": "Toujours vide."}
    Et l'intervenante "louise.bdd" fait "reouverture" avec {"texte": "Le problème revient."}
    Et le soutien fait "resolution" avec {"texte": "Droit d'affichage rétabli."}
    Et l'intervenante "louise.bdd" fait "fermeture" avec {}
    Alors la billetterie répond 200
    Et la demande est à l'état "FERME", sans la note interne pour la demandeuse
    Et la base compte 9 faits pour la demande

  Scénario: CE-06 — une demande non résolue ne se ferme pas
    Étant donné l'intervenante "louise.bdd" a ouvert une demande
    Quand le soutien fait "fermeture" avec {}
    Alors la billetterie répond 422

  Scénario: CE-07 — la file du soutien est réservée à l'exploitation
    Quand l'administration de l'établissement lit la file du soutien
    Alors la billetterie répond 403

  Scénario: CE-08 — une alerte P1 d'Alertmanager ouvre une demande; sa résolution y est notée
    Quand Alertmanager notifie une alerte "P1" propre au scénario
    Et Alertmanager notifie la résolution de l'alerte
    Alors la file du soutien contient une demande de la supervision pour l'alerte, priorité "P1", rétablissement noté

  Scénario: CE-09 — le rapport du mois donne les cibles en clair; un mois malformé est refusé
    Quand le soutien lit le rapport de "2026-11"
    Alors la billetterie répond 200
    Et le rapport donne la cible de résolution "P1" "3 h d'horloge"
    Quand le soutien lit le rapport de "2026-13"
    Alors la billetterie répond 400
