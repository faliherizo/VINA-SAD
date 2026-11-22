# Cas d'essai — US-418 : pièces jointes au dossier (application)

- **Exigences** : Devis 3.7 — « joindre au dossier des documents, photos et autres médias autorisés, selon les droits
  et règles de conservation établies par l'établissement »; 16.8 — chiffrement au repos.
- **Objets essayés** : `JoindreAuDossier` (ADR-0061), `ChiffrerAuRepos` (ADR-0060), sur doubles en mémoire (entrepôt
  de documents, service de clés).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/piecejointe/pieces-jointes.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le dossier de Louise | L'intervenante joint un PDF « Résumé de sortie » en « Document clinique » | La pièce est listée; son contenu à l'entrepôt ne contient pas le texte du PDF; il se télécharge à l'identique | 3.7 : joindre; 16.8 : chiffré au repos |
| CE-02 | Le dossier de Louise | L'intervenante joint une photo JPEG en « Document clinique » | Refus « n'accepte pas ce format » | Règle de la catégorie, format reconnu au contenu |
| CE-03 | Le dossier de Louise | L'intervenante joint un exécutable renommé « resume.pdf » | Refus « non reconnu » | Format vérifié au contenu, non au nom |
| CE-04 | Une pièce jointe au dossier | L'intervenante la retire avec le motif « Mauvais usager » | La pièce reste listée, retirée, et ne se télécharge plus | Retrait motivé, conservation avec le dossier |
| CE-05 | Le dossier de Louise | Le pilotage clinique joint un PDF | Refus faute de droit | Droits par permission |
