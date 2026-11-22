# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-418-pieces-jointes-au-dossier.md
Fonctionnalité: Pièces jointes au dossier (Devis 3.7, 16.8, US-418)
  L'intervenante joint au dossier des documents, photos et médias autorisés par la catégorie; le contenu est chiffré
  par la clé de l'établissement; une pièce se retire avec un motif et reste conservée avec le dossier.

  Contexte:
    Étant donné le dossier de Louise

  Scénario: CE-01 — un PDF joint, chiffré au repos, se télécharge à l'identique
    Quand l'intervenante joint "resume.pdf", un PDF, en "DOCUMENT_CLINIQUE"
    Alors la pièce est listée au dossier
    Et son contenu à l'entrepôt ne laisse rien lire du PDF
    Et elle se télécharge à l'identique

  Scénario: CE-02 — une photo dans une catégorie de documents est refusée
    Quand l'intervenante joint "plaie.jpg", une photo, en "DOCUMENT_CLINIQUE"
    Alors côté pièces jointes, le geste est refusé par la règle "n'accepte pas ce format"

  Scénario: CE-03 — un exécutable renommé en PDF est refusé
    Quand l'intervenante joint "resume.pdf", un exécutable, en "DOCUMENT_CLINIQUE"
    Alors côté pièces jointes, le geste est refusé par la règle "non reconnu"

  Scénario: CE-04 — une pièce retirée reste listée et ne se télécharge plus
    Étant donné "resume.pdf" joint au dossier en "DOCUMENT_CLINIQUE"
    Quand l'intervenante retire la pièce pour "Mauvais usager"
    Alors la pièce est listée, retirée pour "Mauvais usager"
    Et son téléchargement est refusé par la règle "retirée"

  Scénario: CE-05 — le pilotage clinique ne joint pas de pièce
    Quand le pilotage joint "resume.pdf", un PDF, en "DOCUMENT_CLINIQUE"
    Alors côté pièces jointes, le geste est refusé faute de droit
