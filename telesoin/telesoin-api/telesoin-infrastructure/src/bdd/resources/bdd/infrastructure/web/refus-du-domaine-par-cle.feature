# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-490-refus-du-domaine-par-cle.md
Fonctionnalité: Refus du domaine dans la langue choisie, par clé (Devis 1.2, US-490)
  Un refus du domaine passé aux clés porte sa clé, son gabarit français et ses données; la frontière web le
  traduit dans la langue de la requête. Un refus encore sans clé reste en français, et le dit (ADR-0123).

  Scénario: CE-01 — un refus du domaine par clé, en anglais
    Étant donné une requête en "en-CA"
    Quand le domaine refuse par la clé "refus.domaine.partage.identifiant-usager-obligatoire" et le texte "L'identifiant d'usager est obligatoire."
    Alors le refus a pour détail "The patient identifier is required."
    Et le refus se déclare en "en"

  Scénario: CE-02 — le même refus, en français, inchangé
    Étant donné une requête en "fr-CA"
    Quand le domaine refuse par la clé "refus.domaine.partage.identifiant-usager-obligatoire" et le texte "L'identifiant d'usager est obligatoire."
    Alors le refus a pour détail "L'identifiant d'usager est obligatoire."
    Et le refus se déclare en "fr"

  Scénario: CE-03 — un refus sans clé reste en français
    Étant donné une requête en "en"
    Quand le domaine refuse par "La date est passée."
    Alors le refus a pour détail "La date est passée."
    Et le refus se déclare en "fr"
