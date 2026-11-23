# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-409-recevoir-les-changements-de-situation.md (CE-08, CE-09)
Fonctionnalité: Transmission à I-CLSC (Devis 2.6, 19.3, 19.5, US-409)
  Les ouvertures, statuts, assignations, fermetures et interventions d'un usager qui porte un identifiant I-CLSC
  partent en lots déposés par transfert sécurisé de fichiers, une fois chacun; un dépôt impossible se reprend.

  Contexte:
    Étant donné Louise, qui porte l'identifiant I-CLSC "ICLSC-77"
    Et l'ouverture d'une demande et une intervention réalisée de Louise

  Scénario: CE-08 — les faits nouveaux partent une fois, en un lot déposé
    Quand la transmission à I-CLSC passe
    Alors un lot TSI1 déposé porte 2 faits sous "ICLSC-77"
    Et le lot est "TRAITE" au journal d'interface
    Et un second passage ne dépose rien

  Scénario: CE-09 — un dépôt impossible se reprend au passage suivant
    Étant donné le serveur de dépôt injoignable
    Quand la transmission à I-CLSC passe
    Alors le lot est "EN_ERREUR" au journal d'interface
    Quand le serveur de dépôt revient et la transmission à I-CLSC passe
    Alors le lot est "TRAITE" au journal d'interface
