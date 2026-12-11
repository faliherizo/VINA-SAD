# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-614-preremplissage-enrichi-des-formulaires.md
Fonctionnalité: Préremplissage enrichi des formulaires (US-614, critère 4.4)
  Ce que le dossier sait déjà ne se ressaisit plus : identité, fiche SAD, milieu de vie, plan en vigueur et dernière
  note préremplissent le formulaire, chaque valeur avec sa provenance — et seulement pour qui peut les lire.

  Contexte:
    Étant donné l'usagère Rita Tremblay inscrite à l'établissement
    Et le formulaire "EVAL-SAD" dont chaque champ nomme une source du dossier

  Scénario: CE-01 — l'identité et la fiche SAD préremplissent le formulaire, avec leur provenance
    Étant donné la fiche SAD de Rita révisée le "2026-12-01" en français, avec son domicile lieu de prestation et Paul Tremblay pour personne-ressource
    Quand inf.roy ouvre le formulaire "EVAL-SAD" pour Rita
    Alors le champ "PRENOM" vaut "Rita"
    Et le champ "NAM" vaut "TREL-4853-1216"
    Et le champ "LANGUE" vaut "Français"
    Et le champ "LIEU" vaut "12, rue des Érables, Gaspé (QC), G4X 1A1"
    Et le champ "PERSONNES" vaut "Paul Tremblay (Enfant, Proche aidant) : 418-555-0199"
    Et la provenance du champ "LANGUE" est "USAGER.LANGUE" datée du "2026-12-01"

  Scénario: CE-02 — le milieu de vie en vigueur le jour de la saisie
    Étant donné Rita vit en "RPA" à la "Résidence des Pins" depuis le "2026-11-01"
    Et Rita déménage en "CHSLD" le "2026-12-12"
    Quand inf.roy ouvre le formulaire "EVAL-SAD" pour Rita
    Alors le champ "MILIEU" vaut "Résidence privée pour aînés (RPA) — Résidence des Pins"
    Et le champ "ADRESSE-MILIEU" vaut "300, boulevard de Gaspé, Gaspé"
    Et la provenance du champ "MILIEU" est "USAGER.MILIEU_DE_VIE" datée du "2026-11-01"

  Scénario: CE-03 — le plan en vigueur, ses seuls éléments actifs
    Étant donné le PII de Rita en vigueur depuis le "2026-12-01" avec "Risque de chute" actif et "Plaie au talon" atteinte
    Et une révision du PII à venir le "2026-12-20"
    Quand inf.roy ouvre le formulaire "EVAL-SAD" pour Rita
    Alors le champ "PROBLEMATIQUES" vaut "Risque de chute"
    Et le champ "OBJECTIFS" vaut "Se déplacer sans chute"

  Scénario: CE-04 — la dernière note, dans sa version rectifiée
    Étant donné une note d'intervention du "2026-12-08" : "Visite de suivi"
    Et une note d'intervention du "2026-12-10" : "Pansemnt refait" rectifiée en "Pansement refait"
    Quand inf.roy ouvre le formulaire "EVAL-SAD" pour Rita
    Alors le champ "NOTE" vaut "Pansement refait"
    Et le champ "JOUR-NOTE" vaut "2026-12-10"

  Scénario: CE-05 — sans le droit de lire les plans ni le dossier, ces champs restent vides
    Étant donné le PII de Rita en vigueur depuis le "2026-12-01" avec "Risque de chute" actif et "Plaie au talon" atteinte
    Et une note d'intervention du "2026-12-10" : "Pansement refait"
    Quand une intervenante sans accès aux plans ni au dossier ouvre le formulaire "EVAL-SAD" pour Rita
    Alors le champ "PRENOM" vaut "Rita"
    Et les champs "PROBLEMATIQUES", "OBJECTIFS" et "NOTE" restent vides

  Scénario: CE-06 — hors de la portée de son équipe, le plan et la note restent vides
    Étant donné le PII de Rita en vigueur depuis le "2026-12-01" avec "Risque de chute" actif et "Plaie au talon" atteinte
    Et une note d'intervention du "2026-12-10" : "Pansement refait"
    Et Rita est suivie par une équipe dont inf.roy n'est pas membre
    Quand inf.roy ouvre le formulaire "EVAL-SAD" pour Rita
    Alors le champ "PRENOM" vaut "Rita"
    Et les champs "PROBLEMATIQUES", "OBJECTIFS" et "NOTE" restent vides

  Scénario: CE-07 — une note longue se reprend coupée, et sa provenance tient à l'enregistrement
    Étant donné une note d'intervention du "2026-12-10" de 3900 caractères
    Quand inf.roy ouvre le formulaire "EVAL-SAD" pour Rita
    Et inf.roy enregistre la saisie sans y toucher
    Alors le champ "NOTE" tient en 1024 caractères et se termine par "…"
    Et la provenance du champ "NOTE" tient toujours

  Scénario: CE-08 — le concepteur découvre les nouvelles sources
    Quand le pilotage consulte les sources offertes au concepteur
    Alors le catalogue offre les sources :
      | USAGER.PRENOM                   | TEXTE |
      | USAGER.NAM                      | TEXTE |
      | USAGER.LANGUE                   | TEXTE |
      | USAGER.LIEU_DE_PRESTATION       | TEXTE |
      | USAGER.ADRESSES                 | TEXTE |
      | USAGER.PERSONNES_RESSOURCES     | TEXTE |
      | USAGER.MILIEU_DE_VIE            | TEXTE |
      | USAGER.ADRESSE_DU_MILIEU_DE_VIE | TEXTE |
      | PLAN.PROBLEMATIQUES             | TEXTE |
      | PLAN.OBJECTIFS                  | TEXTE |
      | NOTE.DERNIERE                   | TEXTE |
      | NOTE.JOUR_DE_LA_DERNIERE        | DATE  |
