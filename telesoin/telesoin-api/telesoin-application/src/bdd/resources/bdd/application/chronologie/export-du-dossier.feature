# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-419-export-du-dossier.md
Fonctionnalité: Export complet du dossier d'un usager selon les droits de chaque rubrique (Devis 3.8, US-419)
  L'export lit chaque rubrique par la source de la chronologie, sous ses propres droits, et nomme celles
  qu'il ne contient pas avec leur raison.

  Contexte:
    Étant donné le dossier à exporter de Rita Tremblay, usagère suivie

  Scénario: CE-01 — les rubriques lisibles, et les exclusions nommées
    Étant donné au dossier exporté une note, une version de plan et un problème de santé
    Quand le pilotage exporte le dossier
    Alors l'export inclut "NOTE_D_INTERVENTION, PLAN_D_INTERVENTION, PROBLEME_DE_SANTE"
    Et l'export exclut "FICHE_DE_FORMULAIRE" pour "DROIT_MANQUANT"
    Et l'export exclut "PIECES_JOINTES" pour "NON_TENUE"

  Scénario: CE-02 — un module inactif est exclu, et dit
    Étant donné au dossier exporté une demande de services
    Et le module "demandes" inactif pour l'établissement exportateur
    Quand le pilotage exporte le dossier
    Alors l'export exclut "DEMANDE_DE_SERVICES" pour "MODULE_INACTIF"

  Scénario: CE-03 — refus par défaut
    Quand une intervenante sans la permission d'exporter exporte le dossier
    Alors l'export est refusé
    Et aucune archive n'est produite

  Scénario: CE-04 — cloisonnement par établissement
    Quand le pilotage d'un autre établissement exporte le dossier
    Alors l'usagère est introuvable
    Et aucune archive n'est produite

  Scénario: CE-05 — portée d'équipe
    Quand une personne dont l'export est limité à ses équipes exporte le dossier
    Alors l'export est refusé

  Scénario: CE-06 — l'export est journalisé
    Alors l'export du dossier laisse la trace "EXPORTER_LE_DOSSIER_D_UN_USAGER", acte clinique
