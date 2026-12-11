# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-617-avis-au-partenaire-des-modifications.md
Fonctionnalité: Avis au partenaire des modifications (Devis 8.6, US-617)
  Le portail avise le partenaire des gestes de l'établissement sur ce qui lui est confié, et de rien qui concerne un
  autre partenaire.

  Contexte:
    Étant donné l'EÉSAD de la Côte, à qui la demande de Louise est confiée

  Scénario: CE-01 — priorité, pièce et contestation s'avisent sur le mandat, l'action requise d'abord
    Quand l'équipe Nord rend la demande urgente, partage une pièce et conteste un service déclaré par l'EÉSAD
    Alors le portail de Julie avise, dans l'ordre, "SERVICE_DECLARE_CONTESTE", "PIECE_PARTAGEE" et "PRIORITE_DE_LA_DEMANDE_MODIFIEE"
    Et chacun de ces avis désigne le mandat de l'EÉSAD

  Scénario: CE-02 — rien de ce qui touche le mandat d'un autre partenaire ne s'avise
    Étant donné la Résidence du Phare, à qui une autre demande de Louise est confiée
    Quand l'équipe Nord partage une pièce et refuse un dépôt sur le mandat de la Résidence du Phare
    Alors le portail de Julie n'avise aucune modification

  Scénario: CE-03 — une nouvelle version d'un plan partagé s'avise sur l'accès au plan
    Étant donné un accès en vigueur de l'EÉSAD au PSI de Louise
    Quand une nouvelle version du PSI entre en vigueur deux jours plus tard
    Alors le portail de Julie avise "PLAN_PARTAGE_MODIFIE" sur l'accès au plan
