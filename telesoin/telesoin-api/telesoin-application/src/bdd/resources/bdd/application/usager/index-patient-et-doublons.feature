# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-402-index-patient-et-doublons.md
Fonctionnalité: Index patient maître et doublons d'usagers (Devis 3.1, 19.7, 19.9, US-402)
  L'index patient maître crée, rapproche et met à jour les dossiers; une fusion qu'il annonce devient un doublon que
  l'équipe fusionne, écarte ou défusionne, toujours avec un motif.

  Scénario: CE-01 — l'index crée le dossier d'une personne inconnue
    Quand l'index envoie "A28" pour "P-1", NAM "TREL48531216", nom "Tremblay"
    Alors un dossier « Tremblay, Louise » venu de l'index porte "P-1"

  Scénario: CE-02 — un dossier inscrit à la main est rapproché par le NAM
    Étant donné le dossier de Louise inscrit à la main, NAM "TREL48531216"
    Quand l'index envoie "A04" pour "P-7", NAM "TREL48531216", nom "Tremblay"
    Alors le dossier de Louise porte "P-7"
    Et l'établissement compte 1 dossier

  Scénario: CE-03 — une mise à jour de l'index change le nom, à l'historique
    Étant donné l'index a envoyé "A28" pour "P-1", NAM "TREL48531216", nom "Tremblay"
    Quand l'index envoie "A31" pour "P-1", NAM "TREL48531216", nom "Tremblay-Côté"
    Alors le dossier porté par "P-1" se nomme « Tremblay-Côté, Louise »
    Et l'historique de la fiche garde le changement de nom

  Scénario: CE-04 — une fusion annoncée devient un doublon proposé
    Étant donné deux dossiers de l'index, "P-1" et "P-2"
    Quand l'index annonce la fusion de "P-2" dans "P-1"
    Alors un doublon « Fusion reçue de l'index patient (A40) » attend une décision

  Scénario: CE-05 — une fusion décidée s'annule, chaque geste motivé
    Étant donné deux dossiers de l'index, "P-1" et "P-2"
    Et l'index a annoncé la fusion de "P-2" dans "P-1"
    Quand la personne à l'inscription fusionne le doublon pour "Même personne"
    Et la personne à l'inscription annule la fusion pour "Jumelles"
    Alors le doublon est « Fusion annulée » avec 2 décisions motivées

  Scénario: CE-06 — un doublon ne s'écarte pas sans motif
    Étant donné deux dossiers de l'index, "P-1" et "P-2"
    Et l'index a annoncé la fusion de "P-2" dans "P-1"
    Quand la personne à l'inscription écarte le doublon sans motif
    Alors côté doublons, le geste est refusé par la règle "motivée"
