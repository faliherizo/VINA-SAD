# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-430-appels-relies-aux-occurrences.md
Fonctionnalité: Relier un appel à l'occurrence planifiée qu'il réalise (Devis 5.8, US-430)
  Un appel réalise une occurrence s'il a été tenu avec son usager, le jour même; sa conversation donne les heures du
  réalisé.

  Contexte:
    Étant donné une occurrence d'appel planifiée avec Louise le "2027-03-01"

  Scénario: CE-01 — l'appel du jour avec Louise se relie, et sa conversation se mesure
    Étant donné un appel avec "Louise" le "2027-03-01", conversation de "09:03" à "09:28"
    Quand on relie l'appel à l'occurrence
    Alors l'appel est relié
    Et la conversation dure 25 minutes

  Scénario: CE-02 — l'appel de la veille ne se relie pas
    Étant donné un appel avec "Louise" le "2027-02-28", conversation de "09:03" à "09:28"
    Quand on relie l'appel à l'occurrence
    Alors la liaison est refusée : "le jour de l'occurrence"

  Scénario: CE-03 — l'appel d'un autre usager ne se relie pas
    Étant donné un appel avec "Marcel" le "2027-03-01", conversation de "09:03" à "09:28"
    Quand on relie l'appel à l'occurrence
    Alors la liaison est refusée : "l'usager de l'occurrence"

  Scénario: CE-04 — un appel sans réponse n'a pas de conversation
    Étant donné un appel sans réponse avec "Louise" le "2027-03-01"
    Alors l'appel n'a aucune conversation

  Scénario: CE-05 — la consultation du jour avec Louise se relie
    Étant donné une consultation avec "Louise" le "2027-03-01" à "09:10"
    Quand on relie la consultation à l'occurrence
    Alors l'appel est relié

  Scénario: CE-06 — la consultation de la veille ne se relie pas
    Étant donné une consultation avec "Louise" le "2027-02-28" à "09:10"
    Quand on relie la consultation à l'occurrence
    Alors la liaison est refusée : "le jour de l'occurrence"
