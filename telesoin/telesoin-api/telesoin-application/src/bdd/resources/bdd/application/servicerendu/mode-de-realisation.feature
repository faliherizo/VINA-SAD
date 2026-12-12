# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-623-mode-de-realisation.md (CE-01 à CE-04)
Fonctionnalité: Mode de réalisation consigné au service rendu (Devis 2.6, 11.x; addenda 3, Q19; US-623)
  Chaque service rendu dit comment il a réellement eu lieu — en présence, par téléphone, en visioconférence —,
  selon le référentiel de l'établissement, pour que les statistiques reflètent la réalité.

  Contexte:
    Étant donné la visite d'hier, issue d'une demande, assignée à "inf.a"

  Scénario: CE-01 — le mode réel est consigné au service rendu
    Quand "inf.a" confirme la visite réalisée en mode "VISIOCONFERENCE"
    Alors le service rendu est en vigueur
    Et le service rendu dit le mode de réalisation "En visioconférence"

  Scénario: CE-02 — sans mode dit, il n'est pas précisé
    Quand "inf.a" confirme la visite "réalisée" par le mécanisme "PAR_L_INTERVENANT"
    Alors le service rendu est en vigueur
    Et le mode de réalisation du service rendu n'est pas précisé

  Scénario: CE-03 — un service qui n'a pas eu lieu n'a pas de mode
    Quand "inf.a" confirme la visite refusée par l'usager en mode "VISIOCONFERENCE"
    Alors la confirmation est refusée avec le message "n'a pas eu lieu"

  Scénario: CE-04 — le mode se corrige comme le reste
    Étant donné "inf.a" a confirmé la visite réalisée en mode "VISIOCONFERENCE"
    Et "inf.a" propose de corriger le mode en "TELEPHONE"
    Quand le pilotage approuve la correction
    Alors la correction est en vigueur, en mode "Par téléphone"
