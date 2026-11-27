# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-530-tableaux-de-bord-graphiques.md
Fonctionnalité: Tableaux de bord graphiques sur les vues analytiques (critère 11.3, ADR-0139)
  L'établissement compose ses tableaux de bord : chaque tuile est un graphique — barres, lignes, anneau ou indicateur —
  sur une vue pseudonymisée du dictionnaire, sous les droits, l'activation et le journal du constructeur de rapports.

  Scénario: CE-01 — le pilote compose un anneau rangé de la plus grande part à la plus petite
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Et des groupes lus "RECUE=2,ANALYSEE=5,FERMEE=1"
    Quand le pilote compose un anneau des demandes par "etat"
    Alors le graphique montre "ANALYSEE=5,RECUE=2,FERMEE=1"
    Et l'agrégation vise l'établissement du pilote

  Scénario: CE-02 — au-delà de six parts, le reste est réuni en « autres »
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Et des groupes lus "a=8,b=7,c=6,d=5,e=4,f=3,g=2,h=1"
    Quand le pilote compose un anneau des demandes par "etat"
    Alors le graphique montre "a=8,b=7,c=6,d=5,e=4,autres=6"

  Scénario: CE-03 — une courbe exige un axe ordonné
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Quand le pilote compose des lignes des demandes par "etat"
    Alors le graphique est refusé en disant "axe ordonné"
    Et aucune agrégation n'a été lue

  Scénario: CE-04 — une colonne hors du dictionnaire est refusée avant toute lecture
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Quand le pilote compose un anneau des demandes par "usager_id"
    Alors le graphique est refusé en disant "pas de colonne « usager_id »"
    Et aucune agrégation n'a été lue

  Scénario: CE-05 — sans le constructeur activé, aucun graphique
    Quand le pilote compose un anneau des demandes par "etat"
    Alors le graphique est refusé en disant "constructeurDeRapports"

  Scénario: CE-06 — sans la permission de construire, aucun graphique
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Quand une intervenante compose un anneau des demandes par "etat"
    Alors le graphique est refusé en disant "rapports.analytique.construire"

  Scénario: CE-07 — un tableau partagé se lit et se rafraîchit sous les droits de qui l'ouvre
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Et des groupes lus "RECUE=2"
    Et Louise a partagé le tableau « Suivi » à l'établissement
    Quand Marc ouvre les tableaux de bord et rafraîchit « Suivi »
    Alors Marc voit « Suivi » et chacune de ses 2 tuiles est lue pour lui

  Scénario: CE-08 — seul l'auteur supprime son tableau
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Et Louise a partagé le tableau « Suivi » à l'établissement
    Quand Marc tente de supprimer « Suivi »
    Alors le graphique est refusé en disant "Seule la personne"
    Et « Suivi » est toujours enregistré

  Scénario: CE-09 — partager un tableau exige le droit de partage
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Quand une évaluatrice sans droit de partage enregistre le tableau « Suivi » pour l'établissement
    Alors le graphique est refusé en disant "rapports.vues.partager"

  Scénario: CE-10 — une tuile qui ne se lirait pas ne s'enregistre pas
    Étant donné un établissement dont les tableaux de bord sont ouverts
    Quand le pilote enregistre un tableau dont une tuile lit la vue "usagers"
    Alors le graphique est refusé en disant "Aucune vue analytique « usagers »"
    Et aucun tableau n'est enregistré
