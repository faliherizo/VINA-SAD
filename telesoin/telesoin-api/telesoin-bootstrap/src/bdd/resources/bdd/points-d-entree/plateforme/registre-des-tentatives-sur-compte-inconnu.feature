# language: fr
# US-508 — cas d'essai : telesoin-bootstrap/src/bdd/cas-d-essai/US-508-registre-des-tentatives-sur-compte-inconnu.md
Fonctionnalité: L'exploitation lit le registre des tentatives sur compte inconnu (Devis 18.13, 16.13; US-508)

  Scénario: CE-01 — l'exploitation lit les tentatives par leur empreinte, et sa lecture est journalisée
    Étant donné deux tentatives de connexion sur un même identifiant que personne ne porte
    Quand l'exploitation lit le registre des tentatives sur compte inconnu
    Alors la réponse du registre est 200
    Et le registre montre ces tentatives par leur empreinte seulement, répétées au moins 2 fois
    Et la lecture du registre est journalisée, réussie

  Scénario: CE-02 — refus par défaut à l'administration d'un établissement, dès la chaîne de sécurité
    Quand l'administration d'un établissement lit le registre des tentatives sur compte inconnu
    Alors la réponse du registre est 403
    Et rien du registre n'est rendu

  Scénario: CE-03 — une période inversée est refusée, comme règle métier
    Quand l'exploitation lit le registre du "2026-11-20" au "2026-11-01"
    Alors la réponse du registre est 422

  Scénario: CE-04 — une date malformée est refusée
    Quand l'exploitation lit le registre du "2026-13-01" au "2026-11-01"
    Alors la réponse du registre est 400
