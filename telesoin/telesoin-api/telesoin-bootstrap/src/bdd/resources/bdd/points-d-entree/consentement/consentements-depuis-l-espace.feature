# language: fr
# US-472 — cas d'essai : src/bdd/cas-d-essai/US-472-consentements-depuis-l-espace-de-l-usager.md
Fonctionnalité: L'usager consigne et révoque lui-même ses consentements (Devis 16.18; US-472)

  Contexte:
    Étant donné un usager inscrit dans un établissement neuf

  Scénario: CE-01 à CE-04 — accord puis révocation par l'usager, tracés
    Quand l'usager lit ses consentements
    Alors l'espace répond 200
    Et la finalité "RECHERCHE" est "NON_DECLARE"
    Quand l'usager déclare "ACCORD" pour la finalité "RECHERCHE"
    Alors l'espace répond 201
    Quand l'usager lit ses consentements
    Alors la finalité "RECHERCHE" est "ACCORDE"
    Et la dernière déclaration est de l'usager, par le moyen "Par l'usager, depuis son espace"
    Quand l'usager déclare "REVOCATION" pour la finalité "RECHERCHE"
    Alors l'espace répond 201
    Quand l'usager lit ses consentements
    Alors la finalité "RECHERCHE" est "REVOQUE"
    Et le journal compte 2 déclarations de l'usager sur lui-même

  Scénario: CE-05 — un autre usager ne déclare pas à sa place
    Quand un autre usager déclare "ACCORD" pour la finalité "RECHERCHE"
    Alors l'espace répond 403

  Scénario: CE-06 — l'équipe ne passe pas par cette voie
    Quand une intervenante lit les consentements de l'usager par sa voie
    Alors l'espace répond 403

  Scénario: CE-07 — une déclaration sans finalité est refusée
    Quand l'usager déclare "ACCORD" sans finalité
    Alors l'espace répond 400
