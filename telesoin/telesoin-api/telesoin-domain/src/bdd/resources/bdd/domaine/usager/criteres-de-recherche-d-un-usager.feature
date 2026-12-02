# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-402-criteres-de-recherche-d-un-usager.md
Fonctionnalité: Critères de recherche d'un usager (Devis 3.3, ADR-0026)
  Nom, prénom, date de naissance, NAM, numéro de dossier, adresse et identifiant source sont des critères
  distincts qui se cumulent. Nom, prénom et adresse se cherchent sans égard à la casse; le NAM, le numéro
  de dossier et l'identifiant source, recopiés d'un document, se cherchent exactement.

  Scénario: CE-01 — une recherche sans critère est refusée
    Quand une recherche est formée sans aucun critère
    Alors la recherche est refusée : "Précisez au moins un critère de recherche."

  Scénario: CE-02 — un critère fait d'espaces n'est pas un critère
    Quand une recherche est formée avec :
      | nom     | "   " |
      | adresse | "  "  |
    Alors la recherche est refusée : "Précisez au moins un critère de recherche."

  Scénario: CE-03 — le NAM se recopie sans espaces ni tirets, en majuscules
    Quand une recherche est formée avec :
      | nam | bous 7306-2012 |
    Alors le critère "nam" cherché est "BOUS73062012"

  Scénario: CE-04 — le numéro de dossier se cherche en majuscules
    Quand une recherche est formée avec :
      | numeroDeDossier | d-2026-0173 |
    Alors le critère "numeroDeDossier" cherché est "D-2026-0173"

  Scénario: CE-05 — nom, prénom et adresse se cherchent sans égard à la casse
    Quand une recherche est formée avec :
      | nom     | Boucher           |
      | prenom  | SOPHIE            |
      | adresse | 12, Rue de la Mer |
    Alors le critère "nom" cherché est "boucher"
    Et le critère "prenom" cherché est "sophie"
    Et le critère "adresse" cherché est "12, rue de la mer"

  Scénario: CE-06 — l'identifiant source se cherche tel quel
    Quand une recherche est formée avec :
      | identifiantSource | ICLSC-0173 |
    Alors le critère "identifiantSource" cherché est "ICLSC-0173"

  Scénario: CE-07 — la date de naissance suffit seule
    Quand une recherche est formée avec :
      | dateDeNaissance | 1973-06-20 |
    Alors le critère "dateDeNaissance" cherché est "1973-06-20"
    Et aucun autre critère n'est cherché que "dateDeNaissance"

  Scénario: CE-08 — un NAM trop long est refusé
    Quand une recherche est formée avec :
      | nam | ABCD12345678901234567 |
    Alors la recherche est refusée : "Le NAM cherché tient en 20 caractères."
