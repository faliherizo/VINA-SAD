# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-507-pieces-jointes-dans-l-export.md
Fonctionnalité: Pièces jointes dans l'archive et le Bundle FHIR R4 du dossier exporté (Devis 3.8, 22.2; US-507)
  Chaque pièce versée au dossier est livrée à l'identique, son empreinte au manifeste; une pièce retirée est décrite
  sans être livrée.

  Contexte:
    Étant donné un dossier exporté avec une photo versée et un résumé retiré pour "Mauvais usager"

  Scénario: CE-01 — la pièce versée est dans l'archive, à l'identique, son empreinte au manifeste
    Quand l'archive du dossier avec ses pièces est produite
    Alors l'archive livre la photo à l'identique sous "pieces-jointes/"
    Et le manifeste donne l'empreinte de la photo
    Et la description des pièces en compte 2

  Scénario: CE-02 — la pièce retirée est décrite, jamais livrée
    Quand l'archive du dossier avec ses pièces est produite
    Alors aucun fichier de l'archive ne porte la pièce retirée
    Et la description de la pièce retirée dit "Mauvais usager"
    Et seul le contenu de la photo a été lu

  Scénario: CE-03 — en FHIR R4, la photo porte son contenu, le résumé retiré n'en porte pas
    Quand le Bundle FHIR R4 du dossier avec ses pièces est produit
    Alors la photo est un DocumentReference "current" qui porte son contenu, sa taille et son SHA-1
    Et le résumé est un DocumentReference "entered-in-error" sans données
    Et le Bundle avec ses pièces tient les règles minimales de FHIR R4

  Scénario: CE-04 — chiffrée sur disque, effacée une fois libérée
    Quand l'archive du dossier avec ses pièces est produite
    Alors le fichier temporaire de l'archive n'est pas lisible en clair
    Et il est effacé une fois l'archive libérée
