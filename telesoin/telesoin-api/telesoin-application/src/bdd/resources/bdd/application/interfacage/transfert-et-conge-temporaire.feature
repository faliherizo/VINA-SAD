# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-621-transfert-et-conge-temporaire.md
Fonctionnalité: Transfert et congé temporaire reçus par ADT (Devis 19.9 réécrit par l'addenda no 3, 5.4, US-621)
  Un système source autorisé envoie un transfert (A02), un départ en congé temporaire (A21) ou le retour de ce congé
  (A22), et leurs annulations (A12, A52, A53) : chaque situation qui touche les services SAD est une alerte à l'équipe,
  rien n'est suspendu ni repris d'office.

  Contexte:
    Étant donné le flux "adt-chu" qui autorise "DCI_CHU"
    Et Louise, qui porte l'identifiant source "R-77"

  Scénario: CE-01 — un transfert d'unité pendant un séjour déjà signalé ne double pas l'alerte
    Étant donné "DCI_CHU" a envoyé "A01" "M-1" du patient "R-77" pour le séjour "V-1"
    Quand "DCI_CHU" envoie "A02" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et le message "M-2" est traité et dit "Transfert sans nouvelle incidence"
    Et 1 changement de situation attend la décision de l'équipe

  Scénario: CE-02 — un transfert vers une unité d'hébergement se dit comme une admission en hébergement
    Étant donné "DCI_CHU" a envoyé "A01" "M-1" du patient "R-77" pour le séjour "V-1"
    Quand "DCI_CHU" envoie "A02" "M-2" du patient "R-77" vers une unité "CHSLD" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et un changement "Admission en hébergement" de Louise attend la décision de l'équipe
    Et 2 changement de situation attend la décision de l'équipe

  Scénario: CE-03 — un transfert dont l'admission n'a pas été reçue signale l'hospitalisation
    Quand "DCI_CHU" envoie "A02" "M-2" du patient "R-77" pour le séjour "V-2"
    Alors l'accusé est "AA"
    Et un changement "Hospitalisation" de Louise attend la décision de l'équipe

  Scénario: CE-04 — l'annulation du transfert (A12) annule l'alerte qu'il avait levée
    Étant donné "DCI_CHU" a envoyé "A02" "M-1" du patient "R-77" vers une unité "CHSLD" pour le séjour "V-1"
    Quand "DCI_CHU" envoie "A12" "M-2" du patient "R-77" vers une unité "CHSLD" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et le changement de Louise est annulé par "DCI_CHU" et reste à traiter

  Scénario: CE-05 — le départ en congé temporaire propose de suspendre les services
    Quand "DCI_CHU" envoie "A21" "M-1" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et un changement "Départ en congé temporaire" de Louise attend la décision de l'équipe
    Quand le pilote suspend les services du changement de Louise
    Alors le changement de Louise est décidé "SUSPENDU" et nomme la suspension

  Scénario: CE-06 — le retour de congé est une alerte qui ne propose pas de suspendre
    Étant donné "DCI_CHU" a envoyé "A21" "M-1" du patient "R-77" pour le séjour "V-1"
    Et le pilote suspend les services du changement de Louise
    Quand "DCI_CHU" envoie "A22" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et un changement "Retour de congé temporaire" de Louise attend la décision de l'équipe, sans suspension proposée

  Scénario: CE-07 — l'annulation du départ en congé (A52) reste à traiter
    Étant donné "DCI_CHU" a envoyé "A21" "M-1" du patient "R-77" pour le séjour "V-1"
    Quand "DCI_CHU" envoie "A52" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AA"
    Et le changement de Louise est annulé par "DCI_CHU" et reste à traiter

  Scénario: CE-08 — l'annulation d'un retour de congé jamais reçu (A53) attend d'être reprise
    Quand "DCI_CHU" envoie "A53" "M-2" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AE" avec l'erreur "204" au segment "PV1"
    Et le message "M-2" est "EN_ERREUR"

  Scénario: CE-09 — un événement que le critère ne nomme pas est refusé
    Quand "DCI_CHU" envoie "A05" "M-3" du patient "R-77" pour le séjour "V-1"
    Alors l'accusé est "AR" avec l'erreur "200" au segment "MSH"
    Et le message "M-3" est "REJETE"
