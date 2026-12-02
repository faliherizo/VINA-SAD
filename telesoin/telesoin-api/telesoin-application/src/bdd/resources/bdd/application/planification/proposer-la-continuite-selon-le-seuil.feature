# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-584-proposer-la-continuite-selon-le-seuil.md
Fonctionnalité: Proposer la continuité selon le seuil du type d'absence (Devis 2.7, 5.5, 5.11, 5.12, US-584)
  Pour chaque absence d'une intervenante, la continuité propose la voie que fixe le seuil de son type — transfert
  temporaire de la charge au-delà, réaffectation à l'occurrence en deçà — sans rien faire; le pilotage confirme. Un
  transfert temporaire ne déplace que la période de l'absence, et se rend une fois à l'intervenante de retour.

  Contexte:
    Étant donné une visite chez Louise mardi à 9 h assignée à inf.a, dans l'équipe SAD

  Scénario: CE-01 — une courte absence se réaffecte à l'occurrence
    Étant donné inf.a absente mardi
    Quand le pilotage lit les propositions de continuité d'inf.a
    Alors la proposition est "REAFFECTATION_A_L_OCCURRENCE" avec un seuil de 5 jours
    Et la proposition réaffecte du "2026-11-24" au "2026-11-24"

  Scénario: CE-02 — le seuil se règle par type d'absence
    Étant donné le seuil des vacances réglé à 3 jours
    Et inf.a en vacances du "2026-11-24" au "2026-11-27"
    Quand le pilotage lit les propositions de continuité d'inf.a
    Alors la proposition est "TRANSFERT_TEMPORAIRE" avec un seuil de 3 jours
    Et la proposition transfère du "2026-11-24" au "2026-11-27"

  Scénario: CE-03 — la journée en cours reste à l'occurrence
    Étant donné inf.a en maladie du "2026-11-20" au "2026-12-04"
    Quand le pilotage lit les propositions de continuité d'inf.a
    Alors la proposition est "TRANSFERT_TEMPORAIRE" avec un seuil de 5 jours
    Et la proposition réaffecte du "2026-11-23" au "2026-11-23"
    Et la proposition transfère du "2026-11-24" au "2026-12-04"

  Scénario: CE-04 — une intervenante ne lit pas les propositions
    Étant donné inf.a absente mardi
    Quand une intervenante lit les propositions de continuité d'inf.a
    Alors le remplacement est refusé faute de droit

  Scénario: CE-05 — une proposition ne fait rien
    Étant donné inf.a absente mardi
    Quand le pilotage lit les propositions de continuité d'inf.a
    Alors la visite est portée par "inf.a"

  Scénario: CE-06 — le transfert temporaire ne déplace que la période de l'absence
    Étant donné une seconde visite chez Louise mercredi assignée à inf.a
    Et une tâche ouverte d'inf.a pour Louise
    Quand le pilotage transfère temporairement la charge d'inf.a à inf.b pour mardi seulement
    Alors la visite est portée par "inf.b"
    Et la visite de mercredi est portée par "inf.a"
    Et le rapport du transfert finit le "2026-11-24" et compte 2 éléments transférés

  Scénario: CE-07 — le transfert temporaire se rend à l'intervenante de retour
    Étant donné une tâche ouverte d'inf.a pour Louise
    Et la charge d'inf.a transférée temporairement à inf.b pour mardi seulement
    Quand le pilotage rend le transfert temporaire
    Alors la tâche est passée à "inf.b" puis revenue à "inf.a"
    Et la visite est portée par "inf.b"
    Et le retour nomme le transfert rendu, qui se lit rendu

  Scénario: CE-08 — un transfert temporaire se rend une fois
    Étant donné une tâche ouverte d'inf.a pour Louise
    Et la charge d'inf.a transférée temporairement à inf.b pour mardi seulement
    Et le transfert temporaire rendu
    Quand le pilotage rend le transfert temporaire
    Alors le geste est refusé avec "déjà rendu"

  Scénario: CE-09 — un transfert sans terme ne se rend pas
    Étant donné la charge d'inf.a transférée en bloc à inf.b dès mardi
    Quand le pilotage rend le transfert temporaire
    Alors le geste est refusé avec "temporaire"
