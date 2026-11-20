# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-417-points-d-entree-de-la-chronologie.md
Fonctionnalité: Points d'entrée de la chronologie et de l'historique du dossier (Devis 3.4, 3.6, US-417)
  Deux lectures du dossier d'un usager, chacune un cas d'utilisation journalisé : la chronologie unifiée,
  filtrable et paginée, et l'historique des modifications.

  Contexte:
    Étant donné un établissement neuf où Jean Lavoie est suivi, avec une note d'intervention consignée

  Scénario: CE-01 — la chronologie rend la note, lue dans sa source
    Quand l'intervenante lit la chronologie de l'usager
    Alors la lecture du dossier répond 200
    Et la chronologie rendue contient une "NOTE_D_INTERVENTION" et offre la rubrique "Note d'intervention"

  Scénario: CE-02 — une période inversée est refusée
    Quand l'intervenante lit la chronologie de l'usager avec "?du=2026-11-20&au=2026-11-01"
    Alors la lecture du dossier répond 422

  Scénario: CE-03 — une rubrique inconnue est refusée
    Quand l'intervenante lit la chronologie de l'usager avec "?rubriques=INCONNUE"
    Alors la lecture du dossier répond 422

  Scénario: CE-04 — sans la permission de la chronologie
    Quand le parc d'appareils lit la chronologie de l'usager
    Alors la lecture du dossier répond 403

  Scénario: CE-05 — un usager inconnu de l'établissement
    Quand l'intervenante lit la chronologie d'un usager inconnu
    Alors la lecture du dossier répond 404

  Scénario: CE-06 — l'historique rend la version de la fiche
    Étant donné la fiche de l'usager modifiée par l'inscription
    Quand l'intervenante lit l'historique de l'usager
    Alors la lecture du dossier répond 200
    Et l'historique rendu contient le changement "Téléphone : 418 555-0101 → 418 555-0199" par l'inscription

  Scénario: CE-07 — l'historique refuse une période inversée
    Quand l'intervenante lit l'historique de l'usager avec "?du=2026-11-20&au=2026-11-01"
    Alors la lecture du dossier répond 422

  Scénario: CE-08 — l'historique exige la permission
    Quand le parc d'appareils lit l'historique de l'usager
    Alors la lecture du dossier répond 403

  Scénario: CE-09 — l'historique d'un usager inconnu
    Quand l'intervenante lit l'historique d'un usager inconnu
    Alors la lecture du dossier répond 404

  Scénario: CE-10 — la lecture est journalisée, l'usager nommé
    Quand l'intervenante lit la chronologie de l'usager
    Alors le journal de l'établissement porte l'acte "CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER" pour l'usager
