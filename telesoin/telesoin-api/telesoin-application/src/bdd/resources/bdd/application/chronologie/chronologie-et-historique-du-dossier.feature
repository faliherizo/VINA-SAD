# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-417-chronologie-et-historique-du-dossier.md
Fonctionnalité: Chronologie unifiée et historique du dossier selon les droits de chaque rubrique (Devis 3.4, 3.6, US-417)
  La chronologie et l'historique assemblent ce que chaque module tient, sous ses propres droits; une
  rubrique illisible se tait sans refuser le reste.

  Contexte:
    Étant donné le dossier de Rita Tremblay, usagère suivie

  Scénario: CE-01 — l'assemblage des rubriques, par date d'effet
    Étant donné au dossier une note d'intervention réalisée il y a 3 heures
    Et au dossier une version de plan en vigueur depuis le "2026-11-01"
    Et au dossier un problème de santé constaté il y a 15 jours
    Quand l'intervenante lit la chronologie du dossier
    Alors la chronologie montre dans l'ordre "NOTE_D_INTERVENTION, PROBLEME_DE_SANTE, PLAN_D_INTERVENTION"
    Et la rubrique "FICHE_DE_FORMULAIRE" est offerte en filtre

  Scénario: CE-02 — une note tardive, rectifiée et complétée
    Étant donné au dossier une note d'intervention réalisée il y a 2 jours, rectifiée pour "Erreur de transcription" et complétée d'un addenda
    Quand l'intervenante lit la chronologie du dossier
    Alors la note d'origine est signalée "Note tardive, Rectifiée depuis" et porte 1 addenda
    Et la rectification renvoie à la note d'origine avec le motif "Erreur de transcription"

  Scénario: CE-03 — sans la permission des formulaires, aucune fiche, sans refus
    Étant donné au dossier une note d'intervention réalisée il y a 3 heures
    Et au dossier une fiche de formulaire remplie
    Quand une personne qui lit le dossier de santé sans remplir de formulaires lit la chronologie du dossier
    Alors la chronologie montre dans l'ordre "NOTE_D_INTERVENTION"

  Scénario: CE-04 — un module inactif n'est pas lu
    Étant donné au dossier une demande de services de l'équipe "Nord"
    Et le module "demandes" inactif pour l'établissement
    Quand le pilotage lit la chronologie du dossier
    Alors la chronologie ne montre aucune "DEMANDE_DE_SERVICES"
    Et la rubrique "DEMANDE_DE_SERVICES" n'est pas offerte en filtre

  Scénario: CE-05 — à portée d'équipe, seules les demandes de ses équipes
    Étant donné au dossier une demande de services de l'équipe "Nord"
    Et au dossier une demande de services de l'équipe "Sud"
    Quand une intervenante de l'équipe Nord, limitée à ses équipes, lit la chronologie du dossier
    Alors la chronologie compte 1 élément

  Scénario: CE-06 — une intervention annulée reste visible
    Étant donné au dossier une visite planifiée le "2026-11-16" annulée pour "Usagère hospitalisée"
    Quand le pilotage lit la chronologie du dossier
    Alors la chronologie montre l'élément "Soins infirmiers — Annulée" signalé "Annulée"

  Scénario: CE-07 — sans la permission de la chronologie
    Quand une personne sans la permission de la chronologie la lit
    Alors la lecture du dossier est refusée faute de droit

  Scénario: CE-08 — un usager d'un autre établissement
    Quand le pilotage d'un autre établissement lit la chronologie du dossier
    Alors le dossier est introuvable

  Scénario: CE-09 — la période au calendrier de l'établissement
    Étant donné au dossier des notes réalisées les "2026-11-02, 2026-11-03, 2026-11-05, 2026-11-06" à minuit
    Quand le pilotage lit la chronologie du dossier du "2026-11-03" au "2026-11-05"
    Alors la chronologie compte 2 éléments

  Scénario: CE-10 — un code de rubrique inconnu
    Quand le pilotage filtre la chronologie du dossier sur la rubrique "INCONNUE"
    Alors le filtre du dossier est refusé

  Scénario: CE-11 — l'historique des modifications
    Étant donné la fiche de l'usagère modifiée il y a 9 jours par l'inscription
    Et au dossier une note d'intervention réalisée il y a 2 jours, rectifiée pour "Erreur de saisie" et complétée d'un addenda
    Et au dossier une version de plan révisée pour "Chute récente"
    Quand l'intervenante lit l'historique du dossier
    Alors l'historique montre les rubriques "FICHE_USAGER, NOTE_D_INTERVENTION, PLAN_D_INTERVENTION", la plus récente d'abord
    Et la fiche y figure avec le changement "Téléphone : 418 555-0101 → 418 555-0199" par "agent.inscription"

  Scénario: CE-12 — l'historique filtré par rubrique
    Étant donné la fiche de l'usagère modifiée il y a 9 jours par l'inscription
    Et au dossier une version de plan révisée pour "Chute récente"
    Quand l'intervenante lit l'historique du dossier filtré sur "FICHE_USAGER"
    Alors l'historique montre les rubriques "FICHE_USAGER", la plus récente d'abord

  Scénario: CE-13 — chaque lecture laisse sa trace
    Alors la chronologie et l'historique du dossier sont journalisés par des actes dédiés

  Scénario: CE-14 — une note au titre d'un service, retenue par le filtre « service »
    Étant donné au dossier une note d'intervention réalisée il y a 2 heures au titre du service "SOINS_INFIRMIERS"
    Et au dossier une note d'intervention réalisée il y a 1 heures
    Quand l'intervenante filtre la chronologie du dossier sur le service "Soins infirmiers"
    Alors la chronologie ne retient que la note du service "Soins infirmiers"
