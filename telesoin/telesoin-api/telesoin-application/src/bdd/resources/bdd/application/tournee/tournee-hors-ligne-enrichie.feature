# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-476-tournee-hors-ligne-formulaires-plans-et-revocation.md
Fonctionnalité: Formulaires, preuve et plans emportés hors ligne (US-476, US-477, US-478; Devis 6.8, 7.6, 4.2)
  L'intervenante emporte les formulaires et les plans de la personne visitée, et les mécanismes de confirmation qui
  lui sont offerts. Ce qu'elle saisit sans réseau — formulaire, confirmation avec sa preuve — se rejoue une fois au
  retour du réseau, et un conflit se conserve sans garder de coordonnées.

  Contexte:
    Étant donné une visite chez Jeanne, qui a un formulaire simple, un formulaire à calculs et un plan en vigueur

  Scénario: CE-01 — le paquet emporte formulaires, plan et mécanismes
    Quand l'intervenante télécharge sa tournée enrichie
    Alors le paquet décrit le formulaire "CHUTES" avec 2 questions et "BRADEN" sans question
    Et le dossier de Jeanne porte le plan "Plan SAD" avec 1 élément échu le "2027-04-01"
    Et la visite offre les mécanismes "PAR_L_INTERVENANT, SIGNATURE_DE_L_USAGER"

  Scénario: CE-02 — un formulaire rempli hors ligne est versé à l'instant de sa saisie
    Quand l'intervenante synchronise le formulaire "CHUTES" version 2 rempli hors ligne
    Alors la saisie est "APPLIQUEE"
    Et le module des formulaires a reçu "CHUTES" version 2 daté de la saisie

  Scénario: CE-03 — un formulaire republié depuis entre en conflit, conservé
    Quand l'intervenante synchronise le formulaire "CHUTES" version 1 rempli hors ligne
    Alors la saisie est "EN_CONFLIT"
    Et une tâche de réconciliation est ouverte

  Scénario: CE-04 — une confirmation signée hors ligne se rejoue une fois, avec sa signature
    Quand l'intervenante synchronise deux fois la confirmation signée par "Jeanne Tremblay"
    Alors la confirmation a été rejouée 1 fois avec la signature de "Jeanne Tremblay"
    Et la seconde réception est dite déjà reçue

  Scénario: CE-05 — devancée, la confirmation géolocalisée est conservée sans coordonnées
    Étant donné la visite chez Jeanne confirmée par un collègue depuis le téléchargement
    Quand l'intervenante synchronise la confirmation géolocalisée à 48.45, -68.52
    Alors la saisie est "EN_CONFLIT"
    Et la saisie conservée dit "position relevée sur place" sans "48.45" ni "-68.52"
