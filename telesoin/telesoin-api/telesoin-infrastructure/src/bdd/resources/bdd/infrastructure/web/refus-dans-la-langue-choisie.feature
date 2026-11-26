# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-485-refus-du-serveur-dans-la-langue-choisie.md
Fonctionnalité: Refus du serveur dans la langue choisie (Devis 1.2, US-485)
  Les titres et les refus que le serveur rédige lui-même suivent la langue de la requête; ceux du domaine
  restent en français et le disent, pour que l'interface les annonce (ADR-0121).

  Scénario: CE-01 — un refus du cadre, en anglais
    Étant donné une requête en "en-CA,en;q=0.9"
    Quand le cadre de sécurité refuse
    Alors le refus a pour titre "Access denied" et pour détail "Your authorizations do not allow this operation."
    Et le refus se déclare en "en"

  Scénario: CE-02 — un refus du domaine reste en français, sous un titre traduit
    Étant donné une requête en "en"
    Quand le domaine refuse par "La date est passée."
    Alors le refus a pour titre "Business rule not met" et pour détail "La date est passée."
    Et le refus se déclare en "fr"

  Scénario: CE-03 — sans langue livrée, le français
    Étant donné une requête en "es-MX"
    Quand le cadre de sécurité refuse
    Alors le refus a pour titre "Accès refusé" et pour détail "Vos habilitations ne permettent pas cette opération."
    Et le refus se déclare en "fr"
