# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-465-annulation-d-un-changement-de-situation.md
Fonctionnalité: Annulation d'un changement de situation par la source (Devis 5.4, US-465)
  Un système source annule une admission (A11) ou une sortie (A13) : l'alerte est dite annulée, rien n'est rétabli
  d'office, et l'équipe en prend acte avec un motif.

  Contexte:
    Étant donné le flux "adt-chu" qui autorise "DCI_CHU"
    Et Louise, qui porte l'identifiant source "R-77"

  Scénario: CE-01 — une admission annulée avant décision reste à traiter, et ne se suspend plus
    Étant donné "DCI_CHU" a envoyé "A01" "M-1" du patient "R-77" pour le séjour "V-1"
    Quand "DCI_CHU" envoie "A11" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et le changement de Louise est annulé par "DCI_CHU" et reste à traiter
    Et suspendre le changement de Louise est refusé par la règle "annulé par la source"

  Scénario: CE-02 — une admission annulée après la suspension ne reprend aucun service
    Étant donné "DCI_CHU" a envoyé "A01" "M-1" du patient "R-77" pour le séjour "V-1"
    Et le pilote suspend les services du changement de Louise
    Quand "DCI_CHU" envoie "A11" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors le changement de Louise est décidé "SUSPENDU" et nomme la suspension
    Et le changement de Louise est annulé par "DCI_CHU" et reste à traiter

  Scénario: CE-03 — la prise en acte exige un motif
    Étant donné "DCI_CHU" a envoyé "A01" "M-1" du patient "R-77" pour le séjour "V-1"
    Et "DCI_CHU" a envoyé "A11" "M-2" du patient "R-77" pour le séjour "V-1"
    Quand le pilote prend acte de l'annulation sans motif
    Alors côté situations, le geste est refusé par la règle "exige un motif"
    Quand le pilote prend acte de l'annulation avec le motif "Services maintenus, usager joint"
    Alors aucun changement de situation n'attend de décision

  Scénario: CE-04 — une sortie annulée revient à traiter
    Étant donné "DCI_CHU" a envoyé "A03" "M-1" du patient "R-77" pour le séjour "V-1"
    Et le pilote écarte le changement de Louise avec le motif "Services repris"
    Quand "DCI_CHU" envoie "A13" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et le changement de Louise est annulé par "DCI_CHU" et reste à traiter

  Scénario: CE-05 — sans admission signalée, l'annulation attend d'être reprise
    Quand "DCI_CHU" envoie "A11" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AE" avec l'erreur "204" au segment "PV1"
    Et le message "M-2" est "EN_ERREUR"
    Quand "DCI_CHU" envoie l'annulation "M-3" d'une visite externe du patient "R-77"
    Alors l'accusé est "AA"

  Scénario: CE-06 — l'annulation d'un autre séjour n'annule pas celui-ci
    Étant donné "DCI_CHU" a envoyé "A01" "M-1" du patient "R-77" pour le séjour "V-1"
    Quand "DCI_CHU" envoie "A11" "M-2" du patient "R-77" pour le séjour "V-2"
    Alors l'accusé est "AE" avec l'erreur "204" au segment "PV1"
    Et le changement de Louise n'est pas annulé
