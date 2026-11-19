# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI16-export-json-lignes-et-reimport.md
Fonctionnalité: Export JSON Lines et essai de réimport (Devis 22.2, ADR-0038)
  L'export complet donne chaque table en CSV et en JSON Lines, décrits par le dictionnaire et
  vérifiables par le manifeste; relu et rechargé, le JSON Lines redonne exactement la base.

  Contexte:
    Étant donné un établissement neuf avec un usager inscrit, pour l'export

  Scénario: CE-01 — chaque table a son fichier JSON Lines, au manifeste et au dictionnaire
    Quand l'administration exporte toutes les données
    Alors l'export répond 200
    Et chaque table du paquet a son fichier JSON Lines, d'empreinte conforme au manifeste
    Et le dictionnaire nomme le fichier JSON Lines de chaque table

  Scénario: CE-02 — le paquet se réimporte à l'identique
    Quand l'administration exporte toutes les données
    Et les fichiers JSON Lines sont rechargés dans un schéma vierge
    Alors chaque table rechargée concorde avec la base, en lignes et en empreinte du contenu

  Scénario: CE-03 — une intervenante n'exporte pas les données
    Quand une intervenante exporte toutes les données
    Alors l'export répond 403
