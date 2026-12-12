# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-636-signature-au-choix.md
Fonctionnalité: Signature au choix : interne ou fournisseur tiers, par paramètre de l'établissement (US-636, ADR-0242)
  L'établissement retient sa voie de signature dans ses paramètres, sans code : « plateforme » s'en remet à la
  configuration, « interne » à la signature de Télésoin, un fournisseur tiers — VinaSign — s'il est configuré. Rien ne
  se scelle en silence par une autre voie que celle retenue.

  Scénario: CE-01 — rien de fixé : la configuration de la plateforme décide
    Étant donné une plateforme où le fournisseur tiers est configuré
    Quand l'établissement exporte un dossier
    Alors le manifeste est scellé par "interne"

  Scénario: CE-02 — l'administration retient le fournisseur tiers
    Étant donné une plateforme où le fournisseur tiers est configuré
    Quand l'administration fixe la voie "tiers-essai" au paramètre "signatureFournisseur"
    Et l'établissement exporte un dossier
    Alors le manifeste est scellé par "tiers-essai"

  Scénario: CE-03 — l'administration revient à la signature interne
    Étant donné une plateforme où le fournisseur tiers est configuré
    Et l'administration a fixé la voie "tiers-essai" au paramètre "signatureFournisseur"
    Quand l'administration fixe la voie "interne" au paramètre "signatureFournisseur"
    Et l'établissement exporte un dossier
    Alors le manifeste est scellé par "interne"

  Scénario: CE-04 — seules les voies offertes sont proposées
    Étant donné une plateforme où aucun fournisseur tiers n'est configuré
    Quand l'administration consulte ses paramètres
    Alors les voies proposées au paramètre "signatureFournisseur" sont "plateforme, interne"

  Scénario: CE-05 — une voie non offerte est refusée à la saisie
    Étant donné une plateforme où aucun fournisseur tiers n'est configuré
    Quand l'administration fixe la voie "tiers-essai" au paramètre "signatureFournisseur"
    Alors la voie est refusée : "n'est pas offert sur cette plateforme"
    Et rien n'est inscrit à l'historique des paramètres

  Scénario: CE-06 — la voie retenue, retirée de la configuration, est refusée sans autre voie
    Étant donné une plateforme où le fournisseur tiers est configuré
    Et l'administration a fixé la voie "tiers-essai" au paramètre "signatureFournisseur"
    Et le fournisseur tiers est retiré de la configuration
    Quand l'établissement exporte un dossier
    Alors la voie est refusée : "n'est pas configurée sur cette plateforme"
    Et aucun manifeste n'est scellé
