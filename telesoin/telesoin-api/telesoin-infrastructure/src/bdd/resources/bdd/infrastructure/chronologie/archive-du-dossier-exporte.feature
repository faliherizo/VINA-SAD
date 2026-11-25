# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-419-archive-du-dossier-exporte.md
Fonctionnalité: Archive du dossier exporté, vérifiable et honnête sur son format (Devis 3.8, US-419)
  L'archive contient un document lisible, un JSON par rubrique incluse et un manifeste dont chaque
  empreinte se recalcule sur le fichier reçu.

  Contexte:
    Étant donné un dossier exporté avec une note incluse et les fiches de formulaire exclues pour "DROIT_MANQUANT"
    Quand l'archive du dossier est produite

  Scénario: CE-01 — document, contenu structuré et manifeste
    Alors l'archive contient "dossier.pdf, rubriques/note_d_intervention.json, manifeste.json"

  Scénario: CE-02 — chaque empreinte se recalcule
    Alors chaque empreinte du manifeste est celle du fichier reçu
    Et l'empreinte de l'archive est celle de ses octets

  Scénario: CE-03 — les exclusions sont dites
    Alors le manifeste exclut "FICHE_DE_FORMULAIRE" pour "DROIT_MANQUANT"
    Et le manifeste exclut "PIECES_JOINTES" pour "NON_TENUE"

  Scénario: CE-04 — aucun format prétendu au-delà de ce qui est vérifié
    Alors le manifeste dit le format d'archivage "Non confirmé"
    Et le manifeste décrit le document lisible comme "PDF/A-2b (ISO 19005-2:2011, niveau B)"
    Et le manifeste ne prétend pas à "FHIR R4"

  Scénario: CE-05 — un nom de fichier sans nom ni NAM
    Alors le nom de l'archive est l'identifiant au registre suivi du jour "2026-11-20"
