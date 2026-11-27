# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-536-gabarits-de-plan.md
Fonctionnalité: Gabarits de plan administrables par type (Devis 4.2, point ambigu 4.2; ADR-0142)
  L'établissement adopte un plan normé sans développement : le gabarit nomme les rubriques, leurs champs et leurs
  obligations; le plan s'y conforme à chaque version, et ses inscriptions en registre se closent sans s'effacer.

  Contexte:
    Étant donné le gabarit "pti" : constats d'évaluation obligatoires et directives infirmières, sans éléments
    Et le gabarit "pii" : une section d'éléments qui exige les responsables et l'échéance

  Scénario: CE-01 — les rubriques du gabarit portent le plan
    Quand un plan "pti" s'ouvre avec le constat "Plaie au talon" et la directive "Pansement aux deux jours"
    Alors le plan est ouvert selon "pti" version 1
    Et le constat 1 et la directive 1 y sont inscrits

  Scénario: CE-02 — une rubrique obligatoire reçoit au moins une inscription
    Quand un plan "pti" s'ouvre avec la seule directive "Pesée quotidienne"
    Alors le plan est refusé : "« Constats d'évaluation » est obligatoire"

  Scénario: CE-03 — un champ obligatoire de la rubrique est rempli
    Quand un plan "pti" s'ouvre avec un constat sans problème ni besoin
    Alors le plan est refusé : "« Problème ou besoin prioritaire » est obligatoire dans la rubrique « Constats d'évaluation »"

  Scénario: CE-04 — la structure du gabarit est fermée
    Quand un plan "pti" s'ouvre avec une inscription dans la rubrique "notes"
    Alors le plan est refusé : "La rubrique « notes » n'existe pas dans ce gabarit."

  Scénario: CE-05 — un gabarit sans éléments n'en admet pas
    Quand un plan "pti" s'ouvre avec un constat et un objectif
    Alors le plan est refusé : "ne prévoit pas d'objectifs"

  Scénario: CE-06 — un constat se résout, daté et paraphé, et l'historique le dit
    Étant donné un plan "pti" ouvert avec le constat "Plaie au talon"
    Quand le constat 1 est résolu le 2027-03-15 par "JT" et le constat "Risque de chute" s'ajoute
    Alors la version 2 est enregistrée
    Et la comparaison des versions 1 et 2 dit "Close" pour le constat 1 et "Inscrite" pour le constat 2

  Scénario: CE-07 — une inscription ne se retire pas
    Étant donné un plan "pti" ouvert avec le constat "Plaie au talon"
    Quand une révision omet le constat 1
    Alors la révision est refusée : "ne se retire ni ne se réécrit"

  Scénario: CE-08 — une inscription ne se réécrit pas
    Étant donné un plan "pti" ouvert avec le constat "Plaie au talon"
    Quand une révision change le texte du constat 1 en "Plaie guérie"
    Alors la révision est refusée : "ne se retire ni ne se réécrit"

  Scénario: CE-09 — une clôture est définitive
    Étant donné un plan "pti" ouvert avec le constat "Plaie au talon"
    Et le constat 1 est résolu le 2027-03-15 par "JT" et le constat "Risque de chute" s'ajoute
    Quand une révision rouvre le constat 1
    Alors la révision est refusée : "une clôture est définitive"

  Scénario: CE-10 — la section des éléments exige ce que le gabarit rend obligatoire
    Quand un plan "pii" s'ouvre avec un objectif sans responsable
    Alors le plan est refusé : "Ce plan exige « Responsables » pour chaque élément"

  Scénario: CE-11 — un nouvel import ajoute une version du gabarit
    Quand l'établissement importe de nouveau le gabarit "pti"
    Alors le gabarit "pti" est en version 2
    Et la version 1 reste lisible avec ses 2 sections

  Scénario: CE-12 — un gabarit est vérifié avant d'exister
    Quand l'établissement importe un gabarit à deux sections d'éléments
    Alors l'import est refusé : "au plus une section d'éléments"
    Quand l'établissement importe un gabarit dont la section d'éléments nomme le champ "humeur"
    Alors l'import est refusé : "« humeur » n'est pas un champ d'élément"

  Scénario: CE-13 — un plan sans gabarit se révise comme avant
    Étant donné un plan libre ouvert avec l'objectif "Cicatrisation"
    Quand ce plan est révisé avec un second objectif
    Alors la version 2 est enregistrée sans aucune inscription
