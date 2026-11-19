# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI9-points-d-entree-de-la-conservation.md
Fonctionnalité: Points d'entrée de la conservation, du gel et de l'épuration (Devis 16.19, 16.14, ADR-0036)
  L'API tient le calendrier, les gels et les épurations dans la vraie base, sous les règles de
  l'écran : refus par défaut, cloisonnement, approbation par une autre personne que celle qui propose.

  Contexte:
    Étant donné un établissement neuf pour la conservation

  Scénario: CE-01 — le calendrier semé, sans durée
    Quand "admin.a" lit le calendrier de conservation
    Alors le point d'entrée répond 200
    Et le calendrier compte la catégorie "Dossier de l'usager" à fixer
    Et le calendrier compte la catégorie "Journal d'utilisation" à fixer

  Scénario: CE-02 — une intervenante ne lit pas le calendrier
    Quand une intervenante lit le calendrier de conservation
    Alors le point d'entrée répond 403

  Scénario: CE-03 — une version de règle se consigne
    Quand "admin.a" fixe la règle "Dossier de l'usager" à 24 mois après "INSCRIPTION" avec la référence "Règle 100-12"
    Alors le point d'entrée répond 201
    Et la règle en vigueur de "Dossier de l'usager" est la version 1

  Scénario: CE-04 — une version sans référence d'approbation est invalide
    Quand "admin.a" fixe la règle "Dossier de l'usager" à 24 mois après "INSCRIPTION" avec la référence ""
    Alors le point d'entrée répond 400

  Scénario: CE-05 — le journal ne se conserve pas moins de 12 mois
    Quand "admin.a" fixe la règle "Journal d'utilisation" à 6 mois après "DATE_DE_L_ENTREE" avec la référence "Règle 100-13"
    Alors le point d'entrée répond 422

  Scénario: CE-06 — une intervenante ne fixe pas de règle
    Quand une intervenante fixe la règle "Dossier de l'usager" à 24 mois
    Alors le point d'entrée répond 403

  Scénario: CE-07 — un gel se pose sur un usager
    Étant donné un usager de l'établissement inscrit le "2020-01-01"
    Quand "admin.a" gèle l'usager pour le motif "Recours" sur l'autorité "Contentieux 2026-44"
    Alors le point d'entrée répond 201
    Et la liste des gels montre un gel actif

  Scénario: CE-08 — un usager inconnu ne se gèle pas
    Quand "admin.a" gèle un usager inconnu
    Alors le point d'entrée répond 404

  Scénario: CE-09 — un gel sans motif est invalide
    Étant donné un usager de l'établissement inscrit le "2020-01-01"
    Quand "admin.a" gèle l'usager pour le motif "" sur l'autorité "Contentieux"
    Alors le point d'entrée répond 400

  Scénario: CE-10 — un gel se lève
    Étant donné un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a gelé cet usager
    Quand "admin.b" lève le gel
    Alors le point d'entrée répond 200
    Et la liste des gels ne montre aucun gel actif

  Scénario: CE-11 — le gel d'un autre établissement est introuvable
    Étant donné un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a gelé cet usager
    Quand une administratrice d'un autre établissement lève le gel
    Alors le point d'entrée répond 404

  Scénario: CE-12 — rien d'échu, rien à proposer
    Quand "admin.a" propose une épuration
    Alors le point d'entrée répond 422

  Scénario: CE-13 — l'échu est proposé
    Étant donné la règle "Dossier de l'usager" fixée à 24 mois après l'inscription
    Et un usager de l'établissement inscrit le "2020-01-01"
    Quand "admin.a" propose une épuration
    Alors le point d'entrée répond 201
    Et la proposition compte 1 élément

  Scénario: CE-14 — celle qui propose n'approuve pas
    Étant donné la règle "Dossier de l'usager" fixée à 24 mois après l'inscription
    Et un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a proposé une épuration
    Quand "admin.a" approuve l'épuration
    Alors le point d'entrée répond 403
    Et l'usager est toujours en base

  Scénario: CE-15 — une autre personne approuve : destruction, instruction et rapport
    Étant donné la règle "Dossier de l'usager" fixée à 24 mois après l'inscription
    Et un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a proposé une épuration
    Quand "admin.b" approuve l'épuration
    Alors le point d'entrée répond 200
    Et le rapport d'exécution compte 1 détruit
    Et l'usager n'est plus en base
    Et son instruction de destruction a un journal d'effacement

  Scénario: CE-16 — un refus sans motif est invalide
    Étant donné la règle "Dossier de l'usager" fixée à 24 mois après l'inscription
    Et un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a proposé une épuration
    Quand "admin.b" refuse l'épuration pour le motif ""
    Alors le point d'entrée répond 400

  Scénario: CE-17 — un refus motivé ne détruit rien
    Étant donné la règle "Dossier de l'usager" fixée à 24 mois après l'inscription
    Et un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a proposé une épuration
    Quand "admin.b" refuse l'épuration pour le motif "Vérifier le calendrier"
    Alors le point d'entrée répond 200
    Et l'épuration est « Refusée »
    Et l'usager est toujours en base

  Scénario: CE-18 — l'épuration d'un autre établissement est introuvable
    Étant donné la règle "Dossier de l'usager" fixée à 24 mois après l'inscription
    Et un usager de l'établissement inscrit le "2020-01-01"
    Et "admin.a" a proposé une épuration
    Quand une administratrice d'un autre établissement lit l'épuration
    Alors le point d'entrée répond 404

  Scénario: CE-19 — une intervenante ne lit pas les épurations
    Quand une intervenante lit les épurations
    Alors le point d'entrée répond 403
