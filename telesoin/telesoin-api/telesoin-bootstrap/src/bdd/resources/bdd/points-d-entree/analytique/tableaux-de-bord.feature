# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-530-points-d-entree-des-tableaux-de-bord.md
@tableaux-de-bord
Fonctionnalité: Points d'entrée des tableaux de bord graphiques (critère 11.3, ADR-0139)
  Graphiques agrégés sur les vues analytiques et tableaux enregistrés, application démarrée sur PostgreSQL.

  Contexte:
    Étant donné un établissement aux tableaux de bord avec deux demandes reçues

  # POST /api/rapports/analytique/graphique
  Scénario: CE-01 — le pilote compte les demandes par état, en barres
    Étant donné ses tableaux de bord sont activés
    Quand le pilote demande des barres des demandes par "etat"
    Alors le serveur des tableaux répond 200
    Et le graphique a une barre "RECUE" de 2

  Scénario: CE-02 — un indicateur compte toutes les demandes
    Étant donné ses tableaux de bord sont activés
    Quand le pilote demande l'indicateur du nombre de demandes
    Alors le serveur des tableaux répond 200
    Et l'indicateur vaut 2

  Scénario: CE-03 — un graphique sans mesure est refusé à la frontière
    Étant donné ses tableaux de bord sont activés
    Quand le pilote demande un graphique sans mesure
    Alors le serveur des tableaux répond 400

  Scénario: CE-04 — un type de graphique inconnu est refusé, jamais ignoré
    Étant donné ses tableaux de bord sont activés
    Quand le pilote demande un graphique de type "CAMEMBERT"
    Alors le serveur des tableaux répond 422
    Et le refus des tableaux dit "Choix inconnu"

  Scénario: CE-05 — une intervenante ne compose pas de graphique
    Étant donné ses tableaux de bord sont activés
    Quand une intervenante demande des barres des demandes par "etat"
    Alors le serveur des tableaux répond 403

  Scénario: CE-06 — sans le constructeur activé, aucun graphique
    Quand le pilote demande des barres des demandes par "etat"
    Alors le serveur des tableaux répond 403

  # POST et GET /api/rapports/analytique/tableaux-de-bord
  Scénario: CE-07 — le pilote enregistre et retrouve un tableau
    Étant donné ses tableaux de bord sont activés
    Quand le pilote enregistre le tableau « Suivi »
    Alors le serveur des tableaux répond 201
    Et la liste des tableaux contient « Suivi » avec 2 tuiles

  # PUT /api/rapports/analytique/tableaux-de-bord/{identifiant}
  Scénario: CE-08 — le pilote renomme son tableau
    Étant donné ses tableaux de bord sont activés
    Et le pilote a enregistré le tableau « Suivi »
    Quand le pilote renomme ce tableau « Suivi mensuel »
    Alors le serveur des tableaux répond 200
    Et la liste des tableaux contient « Suivi mensuel » avec 2 tuiles

  # DELETE /api/rapports/analytique/tableaux-de-bord/{identifiant}
  Scénario: CE-09 — un autre établissement ne supprime pas le tableau
    Étant donné ses tableaux de bord sont activés
    Et le pilote a enregistré le tableau « Suivi »
    Quand le pilote d'un autre établissement supprime ce tableau
    Alors le serveur des tableaux répond 404

  Scénario: CE-10 — le pilote supprime son tableau
    Étant donné ses tableaux de bord sont activés
    Et le pilote a enregistré le tableau « Suivi »
    Quand le pilote supprime ce tableau
    Alors le serveur des tableaux répond 204
    Et la liste des tableaux est vide

  Scénario: CE-11 — composer un graphique est inscrit au journal de l'établissement
    Étant donné ses tableaux de bord sont activés
    Quand le pilote demande des barres des demandes par "etat"
    Alors le journal de l'établissement porte l'acte "COMPOSER_UN_GRAPHIQUE_ANALYTIQUE"
