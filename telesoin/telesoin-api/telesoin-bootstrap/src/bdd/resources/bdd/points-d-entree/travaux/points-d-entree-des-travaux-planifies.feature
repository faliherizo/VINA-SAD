# language: fr
# US-586 — cas d'essai : telesoin-bootstrap/src/bdd/cas-d-essai/US-586-points-d-entree-des-travaux-planifies.md
Fonctionnalité: Points d'entrée des travaux planifiés et du bandeau (Devis 14.8, 17.1, 13.8; US-586)

  Scénario: CE-01 — l'exploitation inscrit une fenêtre; l'établissement sans contact est signalé
    Étant donné un établissement sans contact
    Quand l'exploitation annonce 60 minutes de travaux exclus du calcul en production, dans le mois du scénario
    Alors la réponse des travaux est 201
    Et la fenêtre est planifiée et l'établissement figure parmi ceux sans contact
    Et l'acte "PLANIFIER_DES_TRAVAUX" est journalisé

  Scénario: CE-02 — sans motif, la frontière refuse
    Étant donné un établissement sans contact
    Quand l'exploitation annonce des travaux sans motif
    Alors la réponse des travaux est 400

  Scénario: CE-03 — refus par défaut à l'administration d'un établissement
    Étant donné un établissement sans contact
    Quand l'administration d'un établissement annonce des travaux
    Alors la réponse des travaux est 403

  Scénario: CE-04 — un avis trop tardif est refusé
    Étant donné un établissement sans contact
    Quand l'exploitation annonce des travaux en production qui commencent dans 3 jours
    Alors la réponse des travaux est 422

  Scénario: CE-05 — au-delà de 4 heures exclues dans le mois, la fenêtre est refusée
    Étant donné un établissement sans contact
    Et l'exploitation a annoncé 180 minutes de travaux exclus du calcul en production, dans le mois du scénario
    Quand l'exploitation annonce 90 minutes de travaux exclus du calcul en production, dans le mois du scénario
    Alors la réponse des travaux est 422

  Scénario: CE-06 — une fenêtre s'annule une fois
    Étant donné un établissement sans contact
    Et l'exploitation a annoncé 60 minutes de travaux exclus du calcul en production, dans le mois du scénario
    Quand l'exploitation annule la fenêtre
    Alors la réponse des travaux est 200
    Et la fenêtre est annulée
    Quand l'exploitation annule la fenêtre
    Alors la réponse des travaux est 422

  Scénario: CE-07 — une fenêtre inconnue est introuvable
    Quand l'exploitation annule une fenêtre inconnue
    Alors la réponse des travaux est 404

  Scénario: CE-08 — le bandeau montre les travaux à l'intervenante de l'établissement touché
    Étant donné un établissement sans contact
    Et l'exploitation a annoncé des travaux urgents en essai et formation, demain
    Quand une intervenante de l'établissement lit les travaux annoncés
    Alors la réponse des travaux est 200
    Et la fenêtre figure parmi les travaux annoncés

  Scénario: CE-09 — les exclusions du mois rendent les minutes retirées du calcul
    Étant donné un établissement sans contact
    Et l'exploitation a annoncé 180 minutes de travaux exclus du calcul en production, dans le mois du scénario
    Quand l'exploitation lit les exclusions du mois du scénario en production
    Alors la réponse des travaux est 200
    Et 180 minutes sont exclues

  Scénario: CE-10 — un mois illisible est refusé à la frontière
    Quand l'exploitation lit les exclusions du mois "mars" en production
    Alors la réponse des travaux est 400
