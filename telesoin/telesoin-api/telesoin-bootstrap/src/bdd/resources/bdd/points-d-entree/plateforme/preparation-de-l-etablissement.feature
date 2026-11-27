# language: fr
# US-550 — cas d'essai : telesoin-bootstrap/src/bdd/cas-d-essai/US-550-preparation-de-l-etablissement.md
Fonctionnalité: L'exploitation voit ce qui manque avant d'ouvrir un établissement (DYN-SA-01 à DYN-SA-05; US-550)

  Scénario: CE-01 — inscrit en préparation, rien d'autre : trois points requis manquent
    Étant donné un établissement inscrit en préparation par l'exploitation
    Quand l'exploitation lit la préparation de l'établissement
    Alors la réponse de l'exploitation est 200
    Et la préparation n'est pas prête, il manque "contrat,administrateur,contacts"
    Et l'établissement attend sa mise en service

  Scénario: CE-02 — contrat, premier administrateur et contact : la préparation est prête
    Étant donné un établissement inscrit en préparation par l'exploitation
    Et l'exploitation y saisit le contrat, ouvre le premier administrateur et déclare un contact
    Quand l'exploitation lit la préparation de l'établissement
    Alors la réponse de l'exploitation est 200
    Et la préparation est prête

  Scénario: CE-03 — un code inconnu est introuvable
    Quand l'exploitation lit la préparation de l'établissement "INCONNU-550"
    Alors la réponse de l'exploitation est 404

  Scénario: CE-04 — refus par défaut à l'administration d'un établissement
    Étant donné un établissement inscrit en préparation par l'exploitation
    Quand l'administration d'un établissement lit la préparation
    Alors la réponse de l'exploitation est 403
