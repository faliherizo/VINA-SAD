# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-618-detail-des-indicateurs.md
Fonctionnalité: Détail des indicateurs des rapports et des tuiles (critère 11.2, US-618, ADR-0220)
  Chaque indicateur d'un rapport ou d'une tuile de tableau de bord s'ouvre sur les éléments qui le composent,
  sous le droit et la portée d'équipe des données qu'il montre; le détail d'une tuile reste pseudonymisé.

  Scénario: CE-01 — le détail des alertes suit la portée d'équipe de la pilote
    Étant donné une alerte urgente de Louise dans l'équipe Est et une de Paul dans l'équipe Sud
    Quand une pilote limitée à l'équipe Est ouvre le détail des alertes "URGENTE"
    Alors le détail montre seulement "Tremblay, Louise" avec le lien vers son dossier

  Scénario: CE-02 — sans le droit des alertes, aucun détail des alertes
    Étant donné une alerte urgente de Louise dans l'équipe Est et une de Paul dans l'équipe Sud
    Quand une pilote sans le droit des alertes ouvre le détail des alertes "URGENTE"
    Alors le détail est refusé en disant "telesurveillance.alertes.consulter"
    Et aucune source de détail n'a été lue

  Scénario: CE-03 — un appareil du parc ne nomme personne
    Étant donné un oxymètre "SN-1" attribué au parc
    Quand la pilote ouvre le détail du parc "OXYMETRE" "ATTRIBUE"
    Alors le détail montre l'appareil "SN-1" sans colonne usager ni lien

  Scénario: CE-04 — un rapport sans source inscrite n'offre pas de détail
    Quand la pilote ouvre le détail du rapport d'utilisation
    Alors le détail est refusé en disant "n'offre pas de détail"

  Scénario: CE-05 — le détail d'un groupe de tuile lit la vue pseudonymisée, filtrée sur ce groupe
    Étant donné une tuile des demandes par "etat" sur un établissement dont les tableaux de bord sont ouverts
    Quand le pilote ouvre le détail du groupe "RECUE"
    Alors la vue "demandes" est lue dans l'établissement du pilote, filtrée sur "etat" égal à "RECUE"

  Scénario: CE-06 — la part « autres » ne se détaille pas
    Étant donné une tuile des demandes par "etat" sur un établissement dont les tableaux de bord sont ouverts
    Quand le pilote ouvre le détail de la part « autres »
    Alors le détail est refusé en disant "réunit plusieurs groupes"
    Et aucune ligne de la vue n'a été lue

  Scénario: CE-07 — sans le droit de construire, le détail d'une tuile est refusé
    Étant donné une tuile des demandes par "etat" sur un établissement dont les tableaux de bord sont ouverts
    Quand une intervenante ouvre le détail du groupe "RECUE"
    Alors le détail est refusé en disant "rapports.analytique.construire"
    Et aucune ligne de la vue n'a été lue
