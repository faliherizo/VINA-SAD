# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-457-billetterie-du-soutien.md
Fonctionnalité: Billetterie du soutien (Devis 14.1, 14.2, 13.8; Contrat 10.19; US-457)
  Une personne de l'établissement consigne une demande de soutien, obtient un numéro de référence et en suit l'état
  jusqu'à sa fermeture; le soutien de la plateforme la qualifie, la prend en charge et la résout dans les délais du
  Contrat, comptés en heures ouvrables du Québec; les alertes P1 et P2 de la supervision en ouvrent d'elles-mêmes.

  Contexte:
    Étant donné la billetterie vide, aux cibles du Contrat

  Scénario: CE-01 — une demande reçoit son numéro et son échéance de prise en charge
    Quand "louise" ouvre une demande le "2026-11-24T16:30"
    Alors la demande porte le numéro "SOU-2026-000001", à l'état "OUVERT"
    Et sa prise en charge est attendue le "2026-11-25T09:30"

  Scénario: CE-02 — les numéros de l'année se suivent
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et "louise" ouvre une demande le "2026-11-24T09:10"
    Alors la demande porte le numéro "SOU-2026-000002", à l'état "OUVERT"

  Scénario: CE-03 — une prise en charge P1 dans les 30 minutes
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et le soutien la qualifie "P1" le "2026-11-24T09:05"
    Et le soutien la prend en charge le "2026-11-24T09:20"
    Alors la prise en charge est "RESPECTEE", en 20 minutes
    Et sa résolution est attendue le "2026-11-24T12:20"

  Scénario: CE-04 — une résolution P1 au-delà de 3 h dépasse la cible
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et le soutien la qualifie "P1" le "2026-11-24T09:05"
    Et le soutien la prend en charge le "2026-11-24T09:20"
    Et le soutien la résout le "2026-11-24T13:00"
    Alors la résolution est "DEPASSEE"

  Scénario: CE-05 — le demandeur ne lit pas les notes internes
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et le soutien la prend en charge le "2026-11-24T09:20"
    Et le soutien écrit la note interne "Piste : index de l'agenda." le "2026-11-24T09:25"
    Et le soutien écrit le commentaire "Nous regardons." le "2026-11-24T09:30"
    Alors "louise" lit "Nous regardons." mais pas "Piste : index de l'agenda."

  Scénario: CE-06 — une demande résolue se rouvre
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et le soutien la prend en charge le "2026-11-24T09:20"
    Et le soutien la résout le "2026-11-24T10:00"
    Et "louise" la rouvre le "2026-11-24T11:00" parce que "Le problème revient."
    Alors la demande est à l'état "PRIS_EN_CHARGE"

  Scénario: CE-07 — le demandeur ferme une demande résolue
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et le soutien la prend en charge le "2026-11-24T09:20"
    Et le soutien la résout le "2026-11-24T10:00"
    Et "louise" la ferme le "2026-11-24T11:00"
    Alors la demande est à l'état "FERME"
    Et "louise" ne peut plus la commenter

  Scénario: CE-08 — une alerte P1 ouvre une demande, une seule
    Quand la supervision annonce une alerte "P1" déclenchée le "2026-11-24T03:00", reçue le "2026-11-24T03:01"
    Et la supervision annonce une alerte "P1" déclenchée le "2026-11-24T03:00", reçue le "2026-11-24T03:06"
    Alors la file du soutien compte 1 demande de la supervision, priorité "P1", catégorie "INCIDENT"

  Scénario: CE-09 — le rétablissement de l'alerte se note sur la demande
    Quand la supervision annonce une alerte "P2" déclenchée le "2026-11-24T03:00", reçue le "2026-11-24T03:01"
    Et la supervision annonce sa résolution le "2026-11-24T04:30"
    Alors la demande de la supervision note le rétablissement du "2026-11-24T04:30" et reste à l'état "OUVERT"

  Scénario: CE-10 — une alerte P3 n'ouvre pas de demande
    Quand la supervision annonce une alerte "P3" déclenchée le "2026-11-24T03:00", reçue le "2026-11-24T03:01"
    Alors la file du soutien est vide

  Scénario: CE-11 — le rapport du mois mesure les délais
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Et le soutien la qualifie "P1" le "2026-11-24T09:05"
    Et le soutien la prend en charge le "2026-11-24T09:20"
    Et "louise" ouvre une demande le "2026-11-24T10:00"
    Alors le rapport de novembre lu le "2026-11-24T10:30" compte 2 demandes, prises en charge : 1 respectée et 1 en cours
    Et le rapport donne la cible de réponse "P1" « 30 min pendant les heures de soutien, 3 h en dehors »

  Scénario: CE-12 — une demande d'autrui est introuvable; la file est réservée au soutien
    Quand "louise" ouvre une demande le "2026-11-24T09:00"
    Alors un pilote clinique ne trouve pas la demande de "louise"
    Et un compte d'administration d'établissement est refusé à la file du soutien
