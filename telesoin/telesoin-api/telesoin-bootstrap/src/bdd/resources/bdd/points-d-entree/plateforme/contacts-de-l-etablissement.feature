# language: fr
# US-548 — cas d'essai : telesoin-bootstrap/src/bdd/cas-d-essai/US-548-contacts-et-nom-de-l-etablissement.md
Fonctionnalité: L'exploitation tient les contacts de l'organisme et le nom de chaque établissement (DYN-SA-01; US-548)

  Scénario: CE-01 — deux contacts déclarés se relisent dans l'ordre, et la mise à jour est versée au journal de l'établissement
    Étant donné un établissement inscrit par l'exploitation
    Quand l'exploitation déclare les contacts "Responsable du contrat" et "Sécurité de l'information"
    Alors la réponse de l'exploitation est 200
    Et les contacts relus sont "Responsable du contrat" puis "Sécurité de l'information"
    Et la mise à jour est versée au journal de l'établissement, avec sa provenance

  Scénario: CE-02 — un courriel invalide refuse la liste, la précédente demeure
    Étant donné un établissement inscrit par l'exploitation
    Et l'exploitation déclare les contacts "Responsable du contrat" et "Sécurité de l'information"
    Quand l'exploitation déclare un contact au courriel "pas-un-courriel"
    Alors la réponse de l'exploitation est 422
    Et les contacts relus sont "Responsable du contrat" puis "Sécurité de l'information"

  Scénario: CE-03 — au-delà de dix contacts, la frontière refuse
    Étant donné un établissement inscrit par l'exploitation
    Quand l'exploitation déclare 11 contacts
    Alors la réponse de l'exploitation est 400
    Et aucun contact n'est relu

  Scénario: CE-04 — refus par défaut à l'administration d'un établissement
    Étant donné un établissement inscrit par l'exploitation
    Quand l'administration d'un établissement lit les contacts
    Alors la réponse de l'exploitation est 403

  Scénario: CE-05 — le nom change, le code demeure
    Étant donné un établissement inscrit par l'exploitation
    Quand l'exploitation renomme l'établissement "Santé Québec — Gaspésie"
    Alors la réponse de l'exploitation est 204
    Et le registre montre l'établissement sous le nom "Santé Québec — Gaspésie", sous le même code
