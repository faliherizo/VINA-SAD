# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-482-services-declares-dans-la-facturation.md
Fonctionnalité: Un service déclaré hors plan et reconnu entre dans la facturation, si l'établissement le règle (US-482, critère 8.5)

  Contexte:
    Étant donné un service d'aide au bain déclaré par le prestataire et reconnu par l'équipe

  Scénario: CE-01 — éteint par défaut, le service déclaré ne compte pas
    Quand la facture du prestataire se rapproche
    Alors 1 service rendu est retenu

  Scénario: CE-02 — allumé, il compte comme service rendu
    Étant donné l'établissement facture les services déclarés reconnus
    Quand la facture du prestataire se rapproche
    Alors 2 services rendus sont retenus
