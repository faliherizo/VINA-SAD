# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-507-export-complet-du-dossier.md
Fonctionnalité: Export complet du dossier, sans plafond et avec ses pièces jointes (Devis 3.8 et 22.2, US-507)
  L'export lit chaque source entière, page après page, et emporte les pièces jointes versées au dossier selon le
  droit de les consulter; une pièce retirée est décrite sans être livrée.

  Contexte:
    Étant donné le dossier complet à exporter de Rita Tremblay

  Scénario: CE-01 — les volets de santé entiers, au-delà des plafonds de l'écran
    Étant donné au dossier de santé 250 mesures, 45 alertes, 45 consultations et 15 synthèses
    Quand le pilotage exporte le dossier complet
    Alors le dossier exporté compte 250 éléments "MESURE"
    Et le dossier exporté compte 45 éléments "ALERTE"
    Et le dossier exporté compte 45 éléments "CONSULTATION"
    Et le dossier exporté compte 15 éléments "AIDE_A_L_INTERPRETATION"

  Scénario: CE-02 — les pièces versées sont livrées, la retirée seulement décrite
    Étant donné une photo "plaie.jpg" et un résumé "resume.pdf" joints au dossier
    Et le résumé retiré du dossier pour "Mauvais usager"
    Quand le pilotage exporte le dossier complet
    Alors le dossier exporté décrit 2 pièces jointes
    Et seule "plaie.jpg" est livrée, identique à son dépôt
    Et le contenu de "resume.pdf" n'est jamais lu

  Scénario: CE-03 — sans le droit de consulter les pièces, elles sont exclues, et dites
    Étant donné une photo "plaie.jpg" et un résumé "resume.pdf" joints au dossier
    Quand une personne qui exporte sans consulter les pièces jointes exporte le dossier complet
    Alors les pièces jointes sont exclues pour "DROIT_MANQUANT"

  Scénario: CE-04 — au paquet de l'établissement, les pièces sont désignées sans être relues
    Étant donné une photo "plaie.jpg" et un résumé "resume.pdf" joints au dossier
    Quand le paquet de l'établissement emporte le dossier
    Alors le dossier exporté décrit 2 pièces jointes
    Et aucun contenu de pièce n'est lu

  Scénario: CE-05 — la trace au journal compte les pièces livrées, sans les nommer
    Étant donné une photo "plaie.jpg" et un résumé "resume.pdf" joints au dossier
    Et le résumé retiré du dossier pour "Mauvais usager"
    Quand le pilotage exporte le dossier complet
    Alors la trace au journal se termine par "pièces jointes livrées : 1" et ne nomme aucun fichier
