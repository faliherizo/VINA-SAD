# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-438-libelles-de-l-interface.md
Fonctionnalité: Les libellés de l'interface surchargés par l'établissement (Devis 1.2, US-438)
  L'administration de l'établissement renomme un écran ou un menu, par clé de traduction et par langue, puis
  peut revenir au libellé livré. Le fichier livré reste la référence; tout geste reste à l'historique.

  Scénario: CE-01 — surcharger un menu en français seulement
    Étant donné les libellés livrés de l'interface
    Quand l'administration surcharge "navigation.administration.libelle" en "fr" par "Gestion"
    Alors le libellé "navigation.administration.libelle" s'affiche "Gestion" en "fr"
    Et le libellé "navigation.administration.libelle" s'affiche "Administration" en "en"

  Scénario: CE-02 — revenir au libellé livré
    Étant donné les libellés livrés de l'interface
    Quand l'administration surcharge "navigation.administration.libelle" en "fr" par "Gestion"
    Et l'administration revient au libellé livré de "navigation.administration.libelle" en "fr"
    Alors le libellé "navigation.administration.libelle" s'affiche "Administration" en "fr"
    Et l'historique de "navigation.administration.libelle" compte 2 gestes

  Scénario: CE-03 — rien à rétablir
    Étant donné les libellés livrés de l'interface
    Quand l'administration revient au libellé livré de "navigation.administration.libelle" en "fr"
    Alors la surcharge est refusée parce que "affiche déjà le libellé livré"

  Scénario: CE-04 — les paramètres d'interpolation sont conservés
    Étant donné les libellés livrés de l'interface
    Quand l'administration surcharge "coquille.environnement.bandeau" en "fr" par "Données fictives"
    Alors la surcharge est refusée parce que "exactement les paramètres du libellé livré"

  Scénario: CE-05 — aucun HTML
    Étant donné les libellés livrés de l'interface
    Quand l'administration surcharge "navigation.administration.libelle" en "fr" par "<b>Gestion</b>"
    Alors la surcharge est refusée parce que "texte seul"

  Scénario: CE-06 — une clé existante seulement
    Étant donné les libellés livrés de l'interface
    Quand l'administration surcharge "navigation.inconnue" en "fr" par "Gestion"
    Alors la surcharge est refusée parce que "Aucun libellé de l'interface ne porte la clé"

  Scénario: CE-07 — une longueur bornée
    Étant donné les libellés livrés de l'interface
    Quand l'administration surcharge "navigation.administration.libelle" en "fr" par un texte de 1001 caractères
    Alors la surcharge est refusée parce que "1000 au plus"
