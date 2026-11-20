# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-422-confirmer-et-corriger-un-service-rendu.md
Fonctionnalité: Confirmer et corriger un service rendu selon ses droits (Devis 7.5, 7.6, 2.3, US-422)
  Le mécanisme de confirmation dépend de ce que l'établissement offre et du profil de la personne; une
  correction attend l'approbation d'une autre personne.

  Contexte:
    Étant donné la visite d'hier, issue d'une demande, assignée à "inf.a"

  Scénario: CE-01 — l'intervenante assignée confirme ce qu'elle a rendu
    Quand "inf.a" confirme la visite "réalisée" par le mécanisme "PAR_L_INTERVENANT"
    Alors le service rendu est en vigueur
    Et la première intervention est signalée à la demande

  Scénario: CE-02 — on ne confirme pas la visite d'un autre
    Quand "inf.b" confirme la visite "réalisée" par le mécanisme "PAR_L_INTERVENANT"
    Alors la confirmation lui est refusée

  Scénario: CE-03 — le mécanisme dépend du profil
    Quand "inf.a" confirme la visite "réalisée" par le mécanisme "SAISIE_ADMINISTRATIVE"
    Alors la confirmation lui est refusée

  Scénario: CE-04 — l'établissement choisit ses mécanismes
    Étant donné un établissement qui n'offre que la saisie administrative
    Quand "inf.a" confirme la visite "réalisée" par le mécanisme "PAR_L_INTERVENANT"
    Alors la confirmation est refusée avec le message "n'est pas offert"

  Scénario: CE-05 — une correction approuvée par le pilotage fait foi
    Étant donné "inf.a" a confirmé la visite "réalisée"
    Et "inf.a" propose de la corriger en "non réalisée", l'usager étant absent
    Quand le pilotage approuve la correction
    Alors la correction est en vigueur
