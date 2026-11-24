# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-437-empreinte-d-environnement.md
Fonctionnalité: L'empreinte d'environnement de la base (Devis 16.12, US-437)
  Chaque base porte l'empreinte de son environnement. Au démarrage, l'instance confronte la nature qu'elle déclare à
  cette empreinte : une sauvegarde de production restaurée en test ou en formation y reste inutilisable tant que la
  procédure ne l'a pas anonymisée et ré-estampillée.

  Scénario: CE-01 — une base de production restaurée en test
    Étant donné une base estampillée "production"
    Quand une instance déclarée "recette" démarre sur cette base
    Alors le démarrage est refusé parce que "empreinte d'une base de production"
    Et le refus cite la procédure "19_environnements_de_test_et_de_formation.md"

  Scénario: CE-02 — une base de production restaurée en formation
    Étant donné une base estampillée "production"
    Quand une instance déclarée "formation" démarre sur cette base
    Alors le démarrage est refusé parce que "empreinte d'une base de production"

  Scénario: CE-03 — une instance de production sur une base de test
    Étant donné une base estampillée "test"
    Quand une instance déclarée "production" démarre sur cette base
    Alors le démarrage est refusé parce que "empreinte d'une base de test"

  Scénario: CE-04 — la production sur sa base
    Étant donné une base estampillée "production"
    Quand une instance déclarée "production" démarre sur cette base
    Alors l'instance démarre sur une base "production"

  Scénario: CE-05 — un test sur une base de formation
    Étant donné une base estampillée "formation"
    Quand une instance déclarée "test" démarre sur cette base
    Alors l'instance démarre sur une base "formation"

  Scénario: CE-06 — une copie anonymisée et ré-estampillée par la procédure
    Étant donné une base estampillée "test" par la procédure d'anonymisation
    Quand une instance déclarée "test" démarre sur cette base
    Alors l'instance démarre sur une base "test"

  Scénario: CE-09 — une nature mal écrite
    Étant donné une base estampillée "production"
    Quand une instance déclarée "prod" démarre sur cette base
    Alors le démarrage est refusé parce que "production, recette (ou test), formation, developpement"
