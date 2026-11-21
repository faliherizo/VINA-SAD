# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-419-export-du-dossier.md
Fonctionnalité: Dossier exporté, rubriques incluses et exclues avec leur raison (Devis 3.8, US-419)
  L'export réunit chaque rubrique lisible, du plus ancien au plus récent, et dit chacune de celles
  qu'il ne contient pas, avec sa raison.

  Scénario: CE-01 — l'ordre d'archive
    Étant donné une note du "2026-11-05" et une note du "2026-11-03"
    Et un problème de santé du "2026-11-04"
    Quand le dossier est assemblé
    Alors il inclut dans l'ordre "NOTE_D_INTERVENTION, PROBLEME_DE_SANTE"
    Et la rubrique "NOTE_D_INTERVENTION" rend ses éléments du "2026-11-03, 2026-11-05"

  Scénario: CE-02 — une rubrique lue sans élément est incluse, vide
    Étant donné la rubrique "ALLERGIE" lue sans élément
    Quand le dossier est assemblé
    Alors il inclut dans l'ordre "ALLERGIE"

  Scénario: CE-03 — tout ou rien par rubrique
    Étant donné une note du "2026-11-05" et une note du "2026-11-03"
    Et l'historique de la rubrique "NOTE_D_INTERVENTION" exclu pour "DROIT_MANQUANT"
    Quand le dossier est assemblé
    Alors il n'inclut aucune rubrique
    Et la rubrique "NOTE_D_INTERVENTION" est exclue pour "DROIT_MANQUANT"

  Scénario: CE-04 — la première raison l'emporte
    Étant donné la rubrique "DEMANDE_DE_SERVICES" exclue pour "MODULE_INACTIF"
    Et l'historique de la rubrique "DEMANDE_DE_SERVICES" exclu pour "DROIT_MANQUANT"
    Quand le dossier est assemblé
    Alors la rubrique "DEMANDE_DE_SERVICES" est exclue pour "MODULE_INACTIF"

  Scénario: CE-05 — les pièces jointes sont toujours dites absentes
    Quand le dossier est assemblé
    Alors la rubrique "PIECES_JOINTES" est exclue pour "NON_TENUE"
