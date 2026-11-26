# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-484-connexion-traduite.md
Fonctionnalité: L'écran de connexion dans la langue choisie, sans session (Devis 1.2, US-484)
  Avant la connexion, l'établissement n'est pas connu : seuls les libellés livrés de l'écran de connexion se
  lisent, dans la langue demandée, le français à défaut (ADR-0120).

  Contexte:
    Étant donné les libellés livrés "ecran.connexion.mot-de-passe" = "Mot de passe" / "Password"
    Et les libellés livrés "ecran.connexion.ou" = "ou" en français seulement
    Et les libellés livrés "navigation.administration.libelle" = "Administration" / "Administration"

  Scénario: CE-01 — la connexion servie en anglais
    Alors avant la connexion, "ecran.connexion.mot-de-passe" se lit "Password" en "en"

  Scénario: CE-02 — une clé non traduite se lit en français
    Alors avant la connexion, "ecran.connexion.ou" se lit "ou" en "en"

  Scénario: CE-03 — aucune surcharge d'établissement sans session
    Quand l'établissement renomme "ecran.connexion.mot-de-passe" en "en" par "Secret code"
    Alors avant la connexion, "ecran.connexion.mot-de-passe" se lit "Password" en "en"

  Scénario: CE-04 — rien au-delà de l'écran de connexion
    Alors avant la connexion, aucun libellé hors de "ecran.connexion." n'est rendu
