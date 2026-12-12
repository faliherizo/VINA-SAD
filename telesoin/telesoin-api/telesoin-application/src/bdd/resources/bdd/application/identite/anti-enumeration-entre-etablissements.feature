# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-648-anti-enumeration-entre-etablissements.md
Fonctionnalité: Anti-énumération entre établissements à la création d'un compte (Devis 18.14, 16.2; ADR-0244; US-648)
  L'identifiant de connexion est unique sur toute la plateforme. L'administration qui en demande un déjà pris reçoit
  un refus neutre, le même que le doublon soit dans son établissement ou dans un autre, sans écho de la valeur.

  Contexte:
    Étant donné un compte "inf.abitibi" en Abitibi-Témiscamingue et un compte "inf.tremblay" à la Capitale-Nationale

  Scénario: CE-01 — pris dans un autre établissement : refus neutre, sans écho
    Quand l'administration de la Capitale-Nationale demande l'identifiant "inf.abitibi"
    Alors la demande est refusée par "Identifiant indisponible", sans citer "inf.abitibi"
    Et le compte "inf.abitibi" demeure en Abitibi-Témiscamingue

  Scénario: CE-02 — pris ici ou ailleurs : exactement le même refus
    Quand l'administration de la Capitale-Nationale demande l'identifiant "inf.abitibi"
    Et l'administration de la Capitale-Nationale demande l'identifiant "inf.tremblay"
    Alors les deux refus sont identiques

  Scénario: CE-03 — la casse ne contourne rien
    Quand l'administration de la Capitale-Nationale demande l'identifiant "INF.ABITIBI"
    Alors la demande est refusée par "Identifiant indisponible", sans citer "abitibi"

  Scénario: CE-04 — un identifiant libre s'ouvre
    Quand l'administration de la Capitale-Nationale demande l'identifiant "inf.libre"
    Alors le compte "inf.libre" est ouvert à la Capitale-Nationale

  Scénario: CE-05 — le même refus chez l'exploitant
    Quand l'exploitation ouvre un administrateur "inf.abitibi" pour le Bas-Saint-Laurent
    Alors la demande est refusée par "Identifiant indisponible", sans citer "inf.abitibi"
