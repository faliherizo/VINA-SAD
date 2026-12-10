# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-605-trace-de-la-route-executee.md
Fonctionnalité: Le tracé de la route exécutée, derrière un réglage éteint par défaut (US-605, critère 6.6)
  Recueillir la position d'une intervenante pendant sa tournée est un choix de vie privée de l'organisme : le recueil
  est un réglage du module « terrain », éteint par défaut. Allumé, les positions se gardent minimisées — grille de
  cinquante mètres au moins, incertitude de 250 m au plus —, le temps de la conservation réglée, et la route exécutée
  les montre bornées à la tournée, à côté du tracé planifié.

  Scénario: CE-01 — éteint par défaut, rien n'est relevé ni gardé
    Étant donné que l'établissement n'a pas réglé le tracé de la route exécutée
    Quand inf.a envoie une position relevée mardi à 9 h 45
    Alors l'envoi est refusé : "ne recueille pas le tracé"
    Et aucune position de inf.a n'est gardée mardi
    Et le paquet de tournée annonce le recueil éteint

  Scénario: CE-02 — allumé, les positions se gardent sur la grille, et un renvoi ne double rien
    Étant donné que l'établissement recueille le tracé de la route exécutée, gardé 30 jours
    Quand inf.a envoie des positions relevées mardi à 9 h 45, 9 h 46 à quelques mètres, et 10 h 10
    Alors 2 positions de inf.a sont gardées mardi, ramenées sur la grille de 50 m
    Et le paquet de tournée annonce le recueil allumé
    Quand inf.a envoie de nouveau les mêmes positions
    Alors 2 positions de inf.a sont gardées mardi, ramenées sur la grille de 50 m

  Scénario: CE-03 — une position trop incertaine n'est pas gardée
    Étant donné que l'établissement recueille le tracé de la route exécutée, gardé 30 jours
    Quand inf.a envoie une position relevée mardi à 9 h 45, incertaine de 900 m
    Alors aucune position de inf.a n'est gardée mardi

  Scénario: CE-04 — au-delà de la conservation, la trace s'oublie
    Étant donné que l'établissement recueille le tracé de la route exécutée, gardé 3 jours
    Et que le tracé de inf.b a été gardé il y a 5 jours
    Quand inf.a envoie une position d'il y a 4 jours et une de mardi à 9 h 45
    Alors 1 position de inf.a est gardée mardi
    Et aucune position de inf.a n'est gardée il y a 4 jours
    Et le tracé de inf.b d'il y a 5 jours est oublié

  Scénario: CE-05 — le tracé exécuté se borne à la tournée, à côté du tracé planifié
    Étant donné que l'établissement recueille le tracé de la route exécutée, gardé 30 jours
    Et que la route de mardi de inf.a passe au 12, rue des Érables
    Et que inf.a a fait cette visite de 9 h 40 à 10 h 20
    Et que inf.a a envoyé des positions relevées mardi à 9 h 30, 9 h 45, 10 h 10 et 10 h 30
    Quand le pilotage compare la route de mardi au réalisé
    Alors la route de inf.a porte son tracé planifié
    Et son tracé exécuté compte 2 positions, de "09:45" à "10:10"

  Scénario: CE-06 — éteint après coup, le tracé exécuté n'est plus lu
    Étant donné que l'établissement recueille le tracé de la route exécutée, gardé 30 jours
    Et que la route de mardi de inf.a passe au 12, rue des Érables
    Et que inf.a a fait cette visite de 9 h 40 à 10 h 20
    Et que inf.a a envoyé des positions relevées mardi à 9 h 30, 9 h 45, 10 h 10 et 10 h 30
    Et que l'établissement éteint ensuite le recueil
    Quand le pilotage compare la route de mardi au réalisé
    Alors la vue dit que le recueil est éteint
    Et la route de inf.a ne porte aucun tracé exécuté

  Scénario: CE-07 — seule l'intervenante qui synchronise envoie ses positions
    Étant donné que l'établissement recueille le tracé de la route exécutée, gardé 30 jours
    Quand une personne sans la permission de synchroniser envoie une position relevée mardi à 9 h 45
    Alors l'envoi est refusé faute de permission
