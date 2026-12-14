# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-649-identite-numerique-citoyenne.md
Fonctionnalité: Identité numérique gouvernementale en option pour les usagers et les proches (Devis 18.1, 18.2, 18.4, 18.12; ADR-0264; US-649)
  L'établissement qui l'offre permet à l'usager ou au proche invité d'activer son compte avec son identité numérique.
  La liaison de l'émetteur et du sujet se fait à l'activation, jamais à la connexion; le niveau de garantie attesté
  tient lieu de second facteur s'il atteint le minimum de l'établissement.

  Contexte:
    Étant donné la Capitale-Nationale qui offre l'identité numérique avec le minimum "loa2"
    Et Rita invitée au portail

  Scénario: CE-01 — l'activation lie l'identité au compte
    Quand Rita active son compte avec l'identité "sub-rita" attestée "loa3"
    Alors le compte de Rita est lié à l'identité "sub-rita"
    Et l'invitation de Rita est consommée

  Scénario: CE-02 — la garantie tient lieu de second facteur
    Étant donné Rita qui a activé son compte avec l'identité "sub-rita" attestée "loa3"
    Quand l'identité "sub-rita" attestée "loa2" se connecte
    Alors une session d'usager est ouverte sans second facteur

  Scénario: CE-03 — jamais de compte à la volée
    Quand l'identité "sub-inconnu" attestée "loa3" se connecte
    Alors la connexion est refusée : identité non liée
    Et aucun compte n'est ouvert

  Scénario: CE-04 — garantie insuffisante pour lier
    Quand Rita active son compte avec l'identité "sub-rita" attestée "loa1"
    Alors l'activation est refusée : garantie insuffisante
    Et aucune identité n'est liée
    Et l'invitation de Rita reste active

  Scénario: CE-05 — sans garantie ni second facteur, la connexion par l'identité est refusée
    Étant donné Rita qui a activé son compte avec l'identité "sub-rita" attestée "loa3"
    Quand l'identité "sub-rita" attestée "loa1" se connecte
    Alors la connexion est refusée : garantie insuffisante

  Scénario: CE-06 — une identité, un compte par établissement
    Étant donné l'identité "sub-rita" déjà liée à un autre compte de l'établissement
    Quand Rita active son compte avec l'identité "sub-rita" attestée "loa3"
    Alors l'activation est refusée : identité déjà liée
    Et l'invitation de Rita reste active

  Scénario: CE-07 — non offerte, rien ne part
    Étant donné la Capitale-Nationale qui n'offre plus l'identité numérique
    Quand Rita choisit d'activer son compte avec l'identité numérique
    Alors l'activation est refusée : identité numérique non offerte
    Et l'invitation de Rita reste active
