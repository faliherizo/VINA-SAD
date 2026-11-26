# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-466-interroger-l-index-patient.md
Fonctionnalité: Interrogation de l'index patient à l'inscription (Devis 19.9, US-466)
  La personne qui inscrit interroge l'index patient maître (QBP^Q22), puis choisit parmi ses réponses (RSP^K22).

  Contexte:
    Étant donné l'index patient simulé, qui connaît "Louise" et "Lucie" Tremblay

  Scénario: CE-01 — les réponses sont proposées, rien n'est inscrit
    Quand l'agent cherche "Tremblay" "L" à l'index
    Alors 2 réponses lui sont proposées, la première "NOUVEAU"
    Et le registre compte 0 fiche
    Et l'interrogation est consignée "TRAITE"

  Scénario: CE-02 — retenir une personne nouvelle crée sa fiche
    Quand l'agent retient la réponse "IPM-1"
    Alors le registre compte 1 fiche
    Et la fiche de Louise porte l'identifiant "IPM-1" de l'index

  Scénario: CE-03 — une fiche qui diffère n'est pas écrasée
    Étant donné Louise est au registre avec un autre téléphone
    Quand l'agent retient la réponse "IPM-1"
    Alors côté index, le geste est refusé et dit "diffère"
    Et le registre compte 1 fiche

  Scénario: CE-04 — une fiche identique reçoit l'identifiant de l'index
    Étant donné Louise est au registre à l'identique
    Quand l'agent retient la réponse "IPM-1"
    Alors le registre compte 1 fiche
    Et la fiche de Louise porte l'identifiant "IPM-1" de l'index

  Scénario: CE-05 — l'index ne connaît personne
    Étant donné l'index ne trouve personne
    Quand l'agent cherche "Tremblay" "L" à l'index
    Alors 0 réponse lui est proposée

  Scénario: CE-06 — l'index refuse l'interrogation
    Étant donné l'index refuse avec "Critères insuffisants"
    Quand l'agent cherche "Tremblay" "L" à l'index
    Alors côté index, le geste est refusé et dit "Critères insuffisants"
    Et l'interrogation est consignée "EN_ERREUR"

  Scénario: CE-07 — l'index ne répond pas
    Étant donné l'index ne répond pas
    Quand l'agent cherche "Tremblay" "L" à l'index
    Alors côté index, le geste est refusé et dit "ne répond pas"
    Et l'interrogation est consignée "EN_ERREUR"

  Scénario: CE-08 — sans droit d'inscrire, rien n'est émis
    Quand un intervenant cherche "Tremblay" "L" à l'index
    Alors côté index, le geste est refusé et dit "ermission"
    Et aucune interrogation n'est consignée
