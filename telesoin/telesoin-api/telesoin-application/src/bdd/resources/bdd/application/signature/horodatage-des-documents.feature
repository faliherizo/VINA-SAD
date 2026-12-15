# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-653-horodatage-des-documents.md
Fonctionnalité: Horodaté, ou simplement signé : une règle par document (US-653, ADR-0273)
  Signer dit qui s'engage; horodater prouve quand, par une autorité tierce. L'établissement règle l'un sans l'autre pour
  chaque document, et part de ce que recommande l'analyse.

  Scénario: CE-01 — la signature de l'usager, faite à la main sur place, n'est pas horodatée
    Étant donné une plateforme où l'autorité d'horodatage répond
    Quand on signe le document "confirmation-de-service"
    Alors le document est signé, sans horodatage

  Scénario: CE-02 — une version de plan est horodatée
    Étant donné une plateforme où l'autorité d'horodatage répond
    Quand on signe le document "version-de-plan"
    Alors le document est signé et horodaté par l'autorité

  Scénario: CE-03 — l'autorité ne répond pas : le plan se signe quand même, et le sceau ne prétend rien
    Étant donné une plateforme où l'autorité d'horodatage est en panne
    Quand on signe le document "version-de-plan"
    Alors le document est signé, sans horodatage

  Scénario: CE-04 — l'établissement exige l'horodatage d'une note
    Étant donné une plateforme où l'autorité d'horodatage répond
    Et l'établissement a fixé "requis" au paramètre "horodatageNoteDIntervention"
    Quand on signe le document "note-d-intervention"
    Alors le document est signé et horodaté par l'autorité

  Scénario: CE-05 — horodatage exigé et autorité en panne : rien n'est signé
    Étant donné une plateforme où l'autorité d'horodatage est en panne
    Et l'établissement a fixé "requis" au paramètre "horodatageNoteDIntervention"
    Quand on signe le document "note-d-intervention"
    Alors rien n'est signé : "ne répond pas"

  Scénario: CE-06 — horodatage exigé sans autorité configurée : le refus dit quoi corriger
    Étant donné une plateforme sans autorité d'horodatage
    Et l'établissement a fixé "requis" au paramètre "horodatageNoteDIntervention"
    Quand on signe le document "note-d-intervention"
    Alors rien n'est signé : "horodatageNoteDIntervention"

  Scénario: CE-07 — l'établissement renonce à l'horodatage du plan
    Étant donné une plateforme où l'autorité d'horodatage répond
    Et l'établissement a fixé "non-requis" au paramètre "horodatageVersionDePlan"
    Quand on signe le document "version-de-plan"
    Alors le document est signé, sans horodatage
