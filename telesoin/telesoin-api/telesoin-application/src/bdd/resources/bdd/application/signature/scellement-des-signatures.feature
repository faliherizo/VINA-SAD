# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-444-sceller-et-verifier-les-signatures.md
Fonctionnalité: Sceau électronique des actes de signature et vérification (Devis 4.8, ADR-0093)
  Chaque acte accordé est scellé par le fournisseur que l'établissement a configuré — la signature authentifiée
  interne par défaut, VinaSign quand il est retenu —; la vérification recalcule l'empreinte et fait attester chaque
  sceau par le fournisseur qui l'a apposé.

  Contexte:
    Étant donné un établissement où "inf.tremblay" a rempli une fiche d'évaluation de plaie

  Scénario: CE-01 — la signature authentifiée interne par défaut
    Quand "inf.tremblay" signe la fiche
    Et "inf.tremblay" vérifie la signature de la fiche
    Alors le contenu est dit intact
    Et la vérification compte 1 sceau "interne" valide
    Et aucun sceau n'est horodaté par un tiers

  Scénario: CE-02 — le fournisseur tiers configuré pour l'établissement
    Étant donné l'établissement scelle ses actes par le fournisseur tiers
    Quand "inf.tremblay" signe la fiche
    Et "inf.tremblay" vérifie la signature de la fiche
    Alors la vérification compte 1 sceau "tiers-essai" valide
    Et chaque sceau est horodaté, attesté par "CN=Cachet d'essai" au niveau "CAdES-B-T"

  Scénario: CE-03 — un contenu modifié n'est plus couvert
    Étant donné l'établissement scelle ses actes par le fournisseur tiers
    Et "inf.tremblay" a signé la fiche
    Quand le contenu de la fiche change
    Et "inf.tremblay" vérifie la signature de la fiche
    Alors le contenu est dit modifié
    Et la vérification compte 1 sceau "tiers-essai" invalide

  Scénario: CE-04 — aucun acte sans sceau
    Étant donné l'établissement scelle ses actes par le fournisseur tiers
    Et le fournisseur tiers ne répond plus
    Quand "inf.tremblay" signe la fiche
    Alors la signature électronique est indisponible
    Et la fiche reste "NON_SIGNE" sans aucun sceau

  Scénario: CE-05 — un refus n'est pas scellé
    Étant donné une règle de la fiche exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé la fiche
    Quand "sup.roy" refuse de cosigner la fiche au motif "Objectif imprécis"
    Et "inf.tremblay" vérifie la signature de la fiche
    Alors la vérification compte 1 sceau "interne" valide

  Scénario: CE-06 — vérifier exige la permission de consulter
    Étant donné "inf.tremblay" a signé la fiche
    Quand "ins.lavoie" vérifie la signature de la fiche
    Alors la vérification est refusée
