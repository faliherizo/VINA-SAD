# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI9-calendrier-gel-et-echeances.md
Fonctionnalité: Calendrier de conservation, gel et repérage de l'échu (Devis 16.19, 16.14, ADR-0036)
  L'établissement applique son calendrier approuvé : rien n'est détruit sans durée fixée, un gel
  retient ce qu'il vise, et l'épuration ne s'exécute que sur l'approbation d'une autre personne.

  Contexte:
    Étant donné un calendrier où nous sommes le "2026-11-19"

  Scénario: CE-01 — sans durée fixée, rien n'est échu
    Étant donné un usager inscrit le "2000-01-01"
    Quand on repère l'échu
    Alors aucun dossier n'est échu
    Et une raison contient "À fixer par l'établissement"

  Scénario: CE-02 — le dossier est échu après l'échéance
    Étant donné la règle du dossier fixée à 24 mois après "INSCRIPTION"
    Et un usager inscrit le "2023-11-19"
    Quand on repère l'échu
    Alors son dossier est échu depuis le "2025-11-19"

  Scénario: CE-03 — rien n'est échu avant l'échéance
    Étant donné la règle du dossier fixée à 24 mois après "INSCRIPTION"
    Et un usager inscrit le "2025-01-01"
    Quand on repère l'échu
    Alors aucun dossier n'est échu

  Scénario: CE-04 — le gel d'un usager retient son dossier
    Étant donné la règle du dossier fixée à 24 mois après "INSCRIPTION"
    Et un usager inscrit le "2020-01-01"
    Et un gel posé sur cet usager
    Quand on repère l'échu
    Alors aucun dossier n'est échu
    Et une raison contient "retenu(s) par un gel"

  Scénario: CE-05 — un gel levé ne retient plus rien
    Étant donné la règle du dossier fixée à 24 mois après "INSCRIPTION"
    Et un usager inscrit le "2020-01-01"
    Et un gel posé sur cet usager
    Et le gel est levé
    Quand on repère l'échu
    Alors son dossier est échu depuis le "2022-01-01"

  Scénario: CE-06 — le gel d'une catégorie retient tous ses dossiers
    Étant donné la règle du dossier fixée à 24 mois après "INSCRIPTION"
    Et un usager inscrit le "2020-01-01"
    Et un gel posé sur la catégorie du dossier
    Quand on repère l'échu
    Alors aucun dossier n'est échu
    Et une raison contient "est gelée"

  Scénario: CE-07 — un épisode encore ouvert ne fait rien courir
    Étant donné la règle du dossier fixée à 12 mois après "FIN_DU_DERNIER_EPISODE"
    Et un usager inscrit le "2020-01-01"
    Quand on repère l'échu
    Alors aucun dossier n'est échu

  Scénario: CE-08 — le journal se conserve au moins 12 mois
    Quand on fixe la règle du journal à 6 mois
    Alors le geste est refusé avec le message "au moins 12 mois"

  Scénario: CE-09 — le journal s'épure sous le seuil
    Étant donné la règle du journal fixée à 12 mois
    Quand on repère l'échu
    Alors le seuil du journal est le "2025-11-19"

  Scénario: CE-10 — le gel d'un usager arrête l'épuration du journal à la première entrée qui le désigne
    Étant donné la règle du journal fixée à 12 mois
    Et un usager inscrit le "2020-01-01"
    Et un gel posé sur cet usager
    Quand on repère l'échu
    Alors le seuil du journal est le "2025-11-19"
    Et une raison contient "jusqu'à la première entrée"

  Scénario: CE-11 — une version ne prend pas effet avant la précédente
    Étant donné la règle du dossier fixée à 24 mois après "INSCRIPTION" en vigueur le "2026-06-01"
    Quand on fixe la règle du dossier à 12 mois en vigueur le "2026-01-01"
    Alors le geste est refusé avec le message "version 1"

  Scénario: CE-12 — celle qui propose n'approuve pas
    Étant donné une proposition d'épuration faite par "admin.a"
    Quand "admin.a" l'approuve
    Alors le geste est refusé avec le message "autre personne"

  Scénario: CE-13 — une autre personne approuve
    Étant donné une proposition d'épuration faite par "admin.a"
    Quand "admin.b" l'approuve
    Alors la proposition est "APPROUVEE"
    Et l'approbation vise l'usager proposé et lui seul

  Scénario: CE-14 — une proposition ne se décide qu'une fois
    Étant donné une proposition d'épuration faite par "admin.a"
    Et "admin.b" l'a approuvée
    Quand "admin.c" la refuse pour le motif "Revoir le calendrier"
    Alors le geste est refusé avec le message "déjà décidée"

  Scénario: CE-15 — un refus se motive
    Étant donné une proposition d'épuration faite par "admin.a"
    Quand "admin.b" la refuse sans motif
    Alors le geste est refusé avec le message "se motive"
