# language: fr
# US-474 — cas d'essai : telesoin-application/src/bdd/cas-d-essai/US-474-transmissions-et-comptes-inconnus-au-journal.md (CE-03)
Fonctionnalité: Une tentative sur un compte inconnu va au registre d'exploitation (Devis 18.13; US-474)

  Scénario: CE-03 — un identifiant inconnu va au registre d'exploitation, sans établissement
    Quand quelqu'un tente de se connecter comme un identifiant que personne ne porte
    Alors la connexion par mot de passe est refusée
    Et le registre d'exploitation reçoit la tentative par son empreinte seulement
    Et aucun journal d'établissement ne la reçoit
