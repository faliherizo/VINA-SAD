# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-586-travaux-planifies-et-preavis.md
Fonctionnalité: Travaux planifiés, préavis et plafond mensuel (Devis 14.8 et 17.1, ADR-0187)
  L'exploitation annonce des travaux 20 jours ouvrables à l'avance en essai et formation, 30 en production; une fenêtre
  exclue du calcul de disponibilité s'annonce 7 jours civils à l'avance, et les fenêtres exclues ne dépassent pas
  4 heures par mois et par environnement.

  Contexte:
    Étant donné un avis donné le "2027-01-04T10:00", heure de Montréal

  Scénario: CE-01 — 20 jours ouvrables entiers séparent l'avis des travaux en essai et formation
    Quand l'exploitation annonce des travaux "ordinaires" en "ESSAI_ET_FORMATION" du "2027-02-02T06:00" au "2027-02-02T08:00"
    Alors l'annonce est admise

  Scénario: CE-02 — un avis trop tardif est refusé, avec le premier début admis
    Quand l'exploitation annonce des travaux "ordinaires" en "ESSAI_ET_FORMATION" du "2027-02-01T06:00" au "2027-02-01T08:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.preavis-insuffisant"
    Et le premier début admis est le "2027-02-02"

  Scénario: CE-03 — la production exige 30 jours ouvrables
    Quand l'exploitation annonce des travaux "ordinaires" en "PRODUCTION" du "2027-02-15T06:00" au "2027-02-15T08:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.preavis-insuffisant"
    Et le premier début admis est le "2027-02-16"
    Quand l'exploitation annonce des travaux "ordinaires" en "PRODUCTION" du "2027-02-16T06:00" au "2027-02-16T08:00"
    Alors l'annonce est admise

  Scénario: CE-04 — un jour férié ne compte pas
    Étant donné le jour férié "2027-01-18"
    Quand l'exploitation annonce des travaux "ordinaires" en "ESSAI_ET_FORMATION" du "2027-02-02T06:00" au "2027-02-02T08:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.preavis-insuffisant"
    Et le premier début admis est le "2027-02-03"

  Scénario: CE-05 — une fenêtre exclue du calcul s'annonce 7 jours civils à l'avance
    Quand l'exploitation annonce des travaux "urgents exclus du calcul" en "PRODUCTION" du "2027-01-07T06:00" au "2027-01-07T07:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.preavis-d-exclusion-insuffisant"
    Et le premier début admis est le "2027-01-11"

  Scénario: CE-06 — des travaux urgents non exclus se passent du préavis
    Quand l'exploitation annonce des travaux "urgents" en "PRODUCTION" du "2027-01-05T06:00" au "2027-01-05T07:00"
    Alors l'annonce est admise

  Scénario: CE-07 — les fenêtres exclues ne dépassent pas 4 heures par mois
    Étant donné des travaux exclus du calcul en "PRODUCTION" du "2027-03-07T01:00" au "2027-03-07T04:00"
    Quand l'exploitation annonce des travaux "exclus du calcul" en "PRODUCTION" du "2027-03-14T01:00" au "2027-03-14T02:30"
    Alors l'annonce est refusée : "refus.domaine.travaux.plafond-mensuel-depasse"
    Quand l'exploitation annonce des travaux "exclus du calcul" en "PRODUCTION" du "2027-03-14T01:00" au "2027-03-14T02:00"
    Alors l'annonce est admise
    Et les minutes exclues en "PRODUCTION" pour "2027-03" sont 240

  Scénario: CE-08 — ni une fenêtre annulée ni un autre environnement ne comptent
    Étant donné des travaux exclus du calcul en "PRODUCTION" du "2027-03-07T01:00" au "2027-03-07T04:00", annulés
    Et des travaux exclus du calcul en "ESSAI_ET_FORMATION" du "2027-03-07T01:00" au "2027-03-07T04:00"
    Quand l'exploitation annonce des travaux "exclus du calcul" en "PRODUCTION" du "2027-03-14T01:00" au "2027-03-14T05:00"
    Alors l'annonce est admise

  Scénario: CE-09 — une fenêtre à cheval sur deux mois compte dans chacun pour sa part
    Étant donné des travaux exclus du calcul en "PRODUCTION" du "2027-03-31T23:00" au "2027-04-01T03:00"
    Alors les minutes exclues en "PRODUCTION" pour "2027-03" sont 60
    Et les minutes exclues en "PRODUCTION" pour "2027-04" sont 180

  Scénario: CE-10 — une fenêtre s'annule une fois
    Étant donné des travaux exclus du calcul en "PRODUCTION" du "2027-02-02T06:00" au "2027-02-02T08:00"
    Quand l'exploitation annule la fenêtre le "2027-02-01T12:00"
    Alors la fenêtre est annulée
    Quand l'exploitation annule la fenêtre le "2027-02-01T13:00"
    Alors l'annulation est refusée : "refus.domaine.travaux.deja-annulee"

  Scénario: CE-11 — des travaux commencés ne s'annulent plus
    Étant donné des travaux exclus du calcul en "PRODUCTION" du "2027-02-02T06:00" au "2027-02-02T08:00"
    Quand l'exploitation annule la fenêtre le "2027-02-02T06:30"
    Alors l'annulation est refusée : "refus.domaine.travaux.deja-commencee"

  Scénario: CE-12 — une annonce bien formée
    Quand l'exploitation annonce des travaux "urgents" en "PRODUCTION" du "2027-01-04T09:00" au "2027-01-04T11:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.debut-passe"
    Quand l'exploitation annonce des travaux "urgents" en "PRODUCTION" du "2027-01-05T06:00" au "2027-01-05T19:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.duree-maximale"
    Quand l'exploitation annonce des travaux "urgents" sans établissement en "PRODUCTION" du "2027-01-05T06:00" au "2027-01-05T07:00"
    Alors l'annonce est refusée : "refus.domaine.travaux.portee-vide"
