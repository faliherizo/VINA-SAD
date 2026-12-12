# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-534-regles-par-type-de-prestataire.md
Fonctionnalité: Règles et accès propres à chaque type de prestataire (Devis 8.3, US-534)
  L'administration règle, par type de prestataire, ce que ses partenaires ouvrent au portail, ce qu'ils voient du
  dossier et à quelles conditions; un type non réglé n'ouvre rien.

  Scénario: CE-01 — un type jamais réglé n'admet aucun compte
    Étant donné un partenaire au répertoire d'un type que l'établissement n'a pas réglé
    Quand l'administration rattache un compte à ce partenaire
    Alors côté règles, le geste est refusé par "nombre maximal de comptes de son type (0)"

  Scénario: CE-02 — une fonction que le type n'ouvre pas est refusée
    Étant donné Julie au portail de l'EÉSAD, avec un mandat sur la demande de Louise
    Et des règles de l'EÉSAD qui n'ouvrent que les orientations
    Quand Julie écrit à l'établissement sur ce mandat
    Alors côté règles, l'accès est refusé en nommant "MESSAGES"

  Scénario: CE-03 — le portail ne montre que les renseignements que le type ouvre
    Étant donné Julie au portail de l'EÉSAD, et une demande de Louise qui lui est orientée
    Et des règles de l'EÉSAD qui ne montrent aucun renseignement du dossier
    Quand Julie consulte son portail réglé
    Alors l'orientation y paraît sans le nom, l'objet ni le motif, avec son service

  Scénario: CE-04 — sans second facteur actif, le portail est fermé, quel que soit le type (US-624)
    Étant donné Julie au portail de l'EÉSAD
    Et des règles de l'EÉSAD qui ouvrent toutes les fonctions
    Et Julie n'a pas de second facteur actif
    Quand Julie consulte son portail réglé
    Alors côté règles, l'accès est refusé en nommant "exige un second facteur"

  Scénario: CE-05 — hors des plages d'accès du type, le portail est fermé
    Étant donné Julie au portail de l'EÉSAD
    Et des règles de l'EÉSAD qui n'ouvrent le portail que le week-end
    Quand Julie consulte son portail réglé
    Alors côté règles, l'accès est refusé en nommant "à cette heure"

  Scénario: CE-06 — au-delà de la durée maximale du type, le mandat se ferme
    Étant donné Julie au portail de l'EÉSAD, avec un mandat sur la demande de Louise
    Et des règles de l'EÉSAD qui limitent un mandat à 5 jours
    Et 6 jours passés depuis l'acceptation
    Quand Julie écrit à l'établissement sur ce mandat
    Alors côté règles, le geste est refusé par "durée maximale"

  Scénario: CE-07 — le nombre maximal de comptes du type refuse le compte de trop
    Étant donné Julie au portail de l'EÉSAD
    Et des règles de l'EÉSAD qui n'admettent qu'un compte
    Quand l'administration rattache un second compte à l'EÉSAD
    Alors côté règles, le geste est refusé par "nombre maximal de comptes de son type (1)"

  Scénario: CE-08 — publier les règles d'un type crée une version signée et motivée
    Quand l'administration publie les règles du type non réglé, motif "Entente RI 2027"
    Alors ce type a la version 1 de ses règles, signée par l'administration, motif "Entente RI 2027"
    Et republier les mêmes règles est refusé par "aucune version n'est publiée"

  Scénario: CE-09 — seule l'administration administre les règles par type
    Quand le pilotage consulte les règles par type
    Alors côté règles, l'accès est refusé
