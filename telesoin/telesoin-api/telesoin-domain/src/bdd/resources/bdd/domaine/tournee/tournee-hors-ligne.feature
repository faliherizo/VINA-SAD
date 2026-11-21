# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-406-tournee-hors-ligne.md
Fonctionnalité: Tournée hors ligne et saisies de terrain (Devis 6.8, 6.9, 16.11, US-406, US-407)
  Une saisie faite sans réseau se rejoue sans jamais écraser ce qui a changé entre-temps; le lot qui la porte
  est borné et sans ambiguïté; le paquet emporté se conserve selon une règle de l'établissement.

  Scénario: CE-01 — une confirmation faite sur la version courante n'est pas en conflit
    Étant donné une saisie de terrain "CONFIRMATION_DE_SERVICE" faite sur la version 0
    Quand le serveur trouve la version 0 du service
    Alors la saisie de terrain n'est pas en conflit

  Scénario: CE-02 — une confirmation devancée est en conflit
    Étant donné une saisie de terrain "CONFIRMATION_DE_SERVICE" faite sur la version 0
    Quand le serveur trouve la version 1 du service
    Alors la saisie de terrain est en conflit

  Scénario: CE-03 — une note ne remplace rien et n'est jamais en conflit de version
    Étant donné une saisie de terrain "NOTE_D_INTERVENTION" faite sur la version 0
    Quand le serveur trouve la version 3 du service
    Alors la saisie de terrain n'est pas en conflit

  Scénario: CE-04 — une saisie datée dans l'avenir trahit une horloge déréglée
    Étant donné une saisie de terrain datée de 10 minutes dans l'avenir
    Quand son instant est vérifié
    Alors la saisie de terrain est refusée avec le message "heure de l'appareil"

  Scénario: CE-05 — un identifiant client ne figure qu'une fois par lot
    Quand un lot de synchronisation porte deux fois la même saisie
    Alors la saisie de terrain est refusée avec le message "une fois par lot"

  Scénario: CE-06 — un lot est borné à cent saisies
    Quand un lot de synchronisation porte 101 saisies
    Alors la saisie de terrain est refusée avec le message "découpez"

  Scénario: CE-07 — sans règle, le paquet emporte le jour seul et se conserve vingt-quatre heures
    Quand les règles de la tournée sont celles par défaut
    Alors le paquet emporte 0 jour suivant et se conserve 24 heures

  Scénario: CE-08 — la conservation sur l'appareil est bornée à soixante-douze heures
    Quand l'établissement règle la conservation du paquet à 96 heures
    Alors la saisie de terrain est refusée avec le message "72"

  Scénario: CE-09 — une saisie appliquée n'est pas recopiée au journal des opérations
    Quand une saisie de terrain est inscrite appliquée
    Alors l'inscription ne conserve aucun contenu

  Scénario: CE-10 — un conflit conserve toujours la saisie
    Quand une saisie de terrain est inscrite en conflit sans son contenu
    Alors la saisie de terrain est refusée avec le message "conserve"
