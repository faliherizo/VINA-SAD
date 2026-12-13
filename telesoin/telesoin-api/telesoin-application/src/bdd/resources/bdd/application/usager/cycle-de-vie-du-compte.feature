# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-645-cycle-de-vie-du-compte.md
Fonctionnalité: Cycle de vie du compte de l'usager (US-645, ADR-0244)
  Le compte de l'usager se réémet et se reprend, son second facteur se réinitialise après vérification d'identité;
  il est suspendu à la fin du suivi et au décès, et réactivé à la réinscription.

  Scénario: CE-01 — la réémission révoque l'invitation précédente
    Étant donné Rita, qui a consenti au portail
    Et une invitation active de Rita
    Quand l'infirmière réémet l'invitation de Rita
    Alors l'invitation précédente est révoquée par l'infirmière
    Et la nouvelle invitation est active

  Scénario: CE-02 — l'activation de l'invitation réémise reprend le compte existant
    Étant donné Rita, qui a consenti au portail
    Et le compte de Rita
    Quand l'infirmière réémet l'invitation de Rita
    Et Rita active la nouvelle invitation avec le mot de passe "un nouveau mot de passe assez long"
    Alors le compte repris est "u7kq-3mpx-9w", avec le nouveau mot de passe

  Scénario: CE-03 — mot de passe oublié, libre-service désactivé : la demande attend l'infirmière
    Étant donné une fiche avec compte qui porte le courriel "rita@exemple.invalid"
    Quand l'usager demande l'accès avec ce courriel
    Et la file des demandes d'accès est examinée
    Alors aucun lien ne part et la demande attend
    Quand l'infirmière accepte la demande
    Alors un lien part au courriel de la fiche

  Scénario: CE-04 — second facteur réinitialisé après vérification en personne
    Étant donné Rita, qui a consenti au portail
    Et le compte de Rita, avec son second facteur
    Quand l'infirmière réinitialise le second facteur, pièce d'identité vérifiée en personne
    Alors le compte n'a plus de second facteur

  Scénario: CE-05 — une réponse fausse aux questions : refus, le second facteur reste
    Étant donné Rita, qui a consenti au portail
    Et le compte de Rita, avec son second facteur et ses questions de récupération
    Quand l'infirmière réinitialise le second facteur avec les réponses "Saint-Roch", "Caramel", "Des Érables"
    Alors le refus est "IdentiteNonVerifiee"
    Et le compte a toujours son second facteur

  Scénario: CE-06 — suspendu 30 jours après la clôture du dernier épisode, réactivé à la réinscription
    Étant donné Rita, qui a consenti au portail
    Et le compte de Rita
    Et le dernier épisode de Rita clos depuis 30 jours
    Quand le traitement de la fin des suivis passe
    Alors le compte de Rita est suspendu pour "FIN_DU_SUIVI"
    Quand Rita est réinscrite au suivi
    Et le traitement de la fin des suivis passe
    Alors le compte de Rita est actif

  Scénario: CE-07 — le décès suspend sur-le-champ et révoque l'invitation active
    Étant donné Rita, qui a consenti au portail
    Et le compte de Rita
    Et une invitation active de Rita
    Quand le décès de Rita est signalé
    Alors le compte de Rita est suspendu pour "DECES"
    Et l'invitation précédente est révoquée
    Et l'infirmière ne peut plus réémettre : "CompteDUsagerSuspendu"
