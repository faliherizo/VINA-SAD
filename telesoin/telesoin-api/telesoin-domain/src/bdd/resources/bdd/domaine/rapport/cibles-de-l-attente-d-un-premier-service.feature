# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-560-cibles-de-l-attente-d-un-premier-service.md
Fonctionnalité: Cibles de Santé Québec — usagers en attente d'un premier service et durée de l'attente (US-560, addenda 1 Q33)
  L'attente commence à la réception de la demande et prend fin à sa première intervention, ou à sa clôture sans
  service. Les indicateurs se comparent aux cibles que l'établissement a fixées; aucune cible n'est inventée.

  Scénario: CE-01 — un usager compte une fois, quel que soit le nombre de ses demandes
    Étant donné une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01"
    Et une demande de "Marie" au service "Aide à domicile" reçue le "2026-11-02"
    Et une demande de "Paul" au service "Soins infirmiers" reçue le "2026-11-03"
    Quand on compte les usagers en attente le "2026-11-30"
    Alors l'établissement compte 2 usagers et 3 demandes en attente

  Scénario: CE-02 — le premier service met fin à l'attente
    Étant donné une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01" et servie le "2026-11-20"
    Quand on compte les usagers en attente le "2026-11-15"
    Alors l'établissement compte 1 usagers et 1 demandes en attente
    Quand on compte les usagers en attente le "2026-11-30"
    Alors l'établissement compte 0 usagers et 0 demandes en attente

  Scénario: CE-03 — une demande close sans service sort de l'attente à sa clôture
    Étant donné une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01" et close le "2026-11-10"
    Quand on compte les usagers en attente le "2026-11-15"
    Alors l'établissement compte 0 usagers et 0 demandes en attente

  Scénario: CE-04 — durée écoulée jusqu'au premier service
    Étant donné une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01" et servie le "2026-11-11"
    Et une demande de "Paul" au service "Soins infirmiers" reçue le "2026-11-01" et servie le "2026-11-21"
    Et une demande de "Rose" au service "Aide à domicile" reçue le "2026-09-30" et servie le "2026-11-29"
    Quand on lit la durée de l'attente du "2026-10-31" au "2026-11-30"
    Alors l'attente écoulée de l'établissement compte 3 demandes, moyenne "30.0", médiane "20.0"
    Et sa répartition par tranche est "2, 1, 0, 0, 0"

  Scénario: CE-05 — sans cible déclarée, la cible est à fixer
    Étant donné une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01"
    Quand on compte les usagers en attente le "2026-11-30"
    Alors la ligne de l'établissement se compare à la cible ainsi : statut "A_FIXER", cible "", écart ""

  Scénario: CE-06 — au-dessus de la cible, l'écart se lit en texte, signé
    Étant donné une cible de "1" usagers en attente pour l'établissement, valide du "2026-01-01"
    Et une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01"
    Et une demande de "Paul" au service "Soins infirmiers" reçue le "2026-11-01"
    Quand on compte les usagers en attente le "2026-11-30"
    Alors la ligne de l'établissement se compare à la cible ainsi : statut "NON_ATTEINTE", cible "1", écart "+1"

  Scénario: CE-07 — une cible de durée porte sa statistique
    Étant donné une cible de "30" jours sur la statistique "MEDIANE" de la durée pour l'établissement, valide du "2026-01-01"
    Et une demande de "Marie" au service "Soins infirmiers" reçue le "2026-11-01" et servie le "2026-11-11"
    Et une demande de "Paul" au service "Soins infirmiers" reçue le "2026-11-01" et servie le "2026-11-21"
    Et une demande de "Rose" au service "Aide à domicile" reçue le "2026-09-30" et servie le "2026-11-29"
    Quand on lit la durée de l'attente du "2026-10-31" au "2026-11-30"
    Alors l'attente écoulée de l'établissement se compare à la cible ainsi : statut "ATTEINTE", cible "30.0", écart "-10.0"

  Scénario: CE-08 — une nouvelle version remplace la précédente sans l'effacer
    Étant donné une cible de "5" usagers en attente pour l'établissement, valide du "2026-01-01"
    Et une cible de "3" usagers en attente pour l'établissement, valide du "2026-06-01"
    Alors la cible en vigueur le "2026-05-31" est de "5"
    Et la cible en vigueur le "2026-06-01" est de "3"
    Et l'historique compte 2 versions, dont "5" remplacée le "2026-06-01"

  Scénario: CE-09 — une cible négative est refusée
    Quand on déclare une cible de "-1" usagers en attente pour l'établissement
    Alors la cible est refusée : "Une cible est un nombre positif ou nul, à une décimale au plus."

  Scénario: CE-10 — une cible de durée sur la statistique NOMBRE est refusée
    Quand on déclare une cible de "10" jours sur la statistique "NOMBRE" de la durée
    Alors la cible est refusée : "Cette statistique ne s'applique pas à cet indicateur."

  Scénario: CE-11 — une validité qui finit avant de commencer est refusée
    Quand on déclare une cible valide du "2026-06-01" au "2026-05-01"
    Alors la cible est refusée : "La fin de validité d'une cible ne précède pas son début."
