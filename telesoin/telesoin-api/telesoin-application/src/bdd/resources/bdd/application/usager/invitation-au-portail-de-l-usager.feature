# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-642-invitation-au-portail-de-l-usager.md
Fonctionnalité: Invitation au portail de l'usager et liaison des proches (US-642, ADR-0244)
  Le personnel invite l'usager à ouvrir son compte au portail, sous son accord à la finalité « portail »; il lie les
  comptes de proches existants ou invite de nouveaux proches. L'invitation ne garde que des empreintes, une seule est
  active à la fois, et son échéance suit le paramètre de l'établissement.

  Scénario: CE-01 — sans accord au portail, l'invitation est refusée
    Quand l'infirmière invite Rita au portail
    Alors l'invitation est refusée : "consignez son accord"

  Scénario: CE-02 — l'accord donné, l'invitation part et ne garde que des empreintes
    Étant donné Rita qui accorde la finalité « portail »
    Quand l'infirmière invite Rita au portail
    Alors l'invitation de Rita est "ACTIVE" et échoit dans 72 heures
    Et le code de remise compte 8 signes et n'est gardé qu'en empreinte

  Scénario: CE-03 — une seule invitation active à la fois
    Étant donné Rita qui accorde la finalité « portail »
    Et l'infirmière invite Rita au portail
    Quand l'infirmière invite Rita au portail
    Alors l'invitation est refusée : "révoquez-la"
    Quand l'infirmière révoque l'invitation de Rita
    Et l'infirmière invite Rita au portail
    Alors l'invitation de Rita est "ACTIVE" et échoit dans 72 heures

  Scénario: CE-04 — l'échéance suit la durée retenue par l'établissement
    Étant donné l'établissement qui retient une invitation de 24 heures
    Et Rita qui accorde la finalité « portail »
    Et l'infirmière invite Rita au portail
    Quand 25 heures passent sans activation
    Alors l'invitation de Rita est "ECHUE"
    Et une nouvelle invitation de Rita peut partir

  Scénario: CE-05 — refus par défaut et cloisonnement
    Étant donné Rita qui accorde la finalité « portail »
    Alors le pilotage ne peut pas inviter Rita
    Et l'usager ne peut pas inviter Rita
    Et l'infirmière d'un autre établissement ne trouve pas Rita

  Scénario: CE-06 — des proches liés par consentement, et déliés
    Quand l'infirmière lie le proche "marc.boucher" au dossier de Rita
    Et l'infirmière lie le proche "julie.boucher" au dossier de Rita
    Et l'infirmière délie le proche "marc.boucher"
    Alors les proches liés au dossier de Rita sont "Julie Boucher"

  Scénario: CE-07 — seul un compte de proche existant se lie
    Quand l'infirmière lie le proche "inconnu.642" au dossier de Rita
    Alors la liaison est refusée : "Aucun compte de proche aidant actif"

  Scénario: CE-08 — de nouveaux proches s'invitent, sans limite de nombre
    Quand l'infirmière invite le nouveau proche "Hélène Côté"
    Et l'infirmière invite le nouveau proche "Paul Côté"
    Alors 2 invitations de proches sont actives au dossier de Rita
