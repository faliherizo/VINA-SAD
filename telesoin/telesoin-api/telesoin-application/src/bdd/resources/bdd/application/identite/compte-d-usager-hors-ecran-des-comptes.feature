# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-641-compte-d-usager-hors-ecran-des-comptes.md
Fonctionnalité: Le compte d'un usager ne s'ouvre pas à l'écran des comptes (Devis 18.6, 18.11; ADR-0244; US-641)
  L'usager est reconnu titulaire de son dossier par l'UUID de sa fiche, que l'écran des comptes ne connaît pas :
  son compte s'ouvre par l'activation d'une invitation à usage unique, jamais par l'administration.

  Contexte:
    Étant donné l'administration des comptes de la Capitale-Nationale

  Scénario: CE-01 — le rôle d'usager est refusé à l'écran des comptes
    Quand l'administration ouvre le compte "louise.ecran" aux rôles "ROLE_TS_USAGER"
    Alors l'ouverture du compte est refusée en nommant "invitation à usage unique"
    Et aucun compte "louise.ecran" n'existe

  Scénario: CE-02 — glissé parmi d'autres rôles, le rôle d'usager reste refusé
    Quand l'administration ouvre le compte "louise.melee" aux rôles "ROLE_TS_PROCHE, ROLE_TS_USAGER"
    Alors l'ouverture du compte est refusée en nommant "invitation à usage unique"
    Et aucun compte "louise.melee" n'existe

  Scénario: CE-03 — le compte d'un proche aidant s'ouvre, son identifiant pour identité
    Quand l'administration ouvre le compte "proche.gagnon" aux rôles "ROLE_TS_PROCHE"
    Alors le compte "proche.gagnon" est ouvert, son identité métier égale à son identifiant

  Scénario: CE-04 — les rôles professionnels restent accordables
    Quand l'administration ouvre le compte "inf.nouvelle" aux rôles "ROLE_TS_INTERVENANT"
    Alors le compte "inf.nouvelle" est ouvert, son identité métier égale à son identifiant
