# Cas d'essai — US-507 : pièces jointes dans l'archive et dans le Bundle FHIR R4 (infrastructure)

- **Exigences** : Devis 3.8 (export complet selon les droits et les formats), 22.2 (formats documentés et
  exploitables), 3.7 (pièces jointes au dossier).
- **Décision** : ADR-0130.
- **Objet essayé** : `PaquetDuDossierZip` et `PaquetDuDossierFhir` (paquet `infrastructure.chronologie`), écrits en flux
  dans une `ArchiveTemporaire` chiffrée, sur un `DossierExporte` construit en mémoire : une photo versée (contenu PNG
  réel) et un résumé retiré du dossier pour « Mauvais usager ».
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/chronologie/pieces-jointes-dans-l-export.feature`.

| Cas | Format | Résultat attendu | Règle vérifiée |
|---|---|---|---|
| CE-01 | Archive ZIP | `pieces-jointes/<identifiant>-plaie.png` identique au contenu déposé; son empreinte SHA-256 au manifeste; `rubriques/pieces_jointes.json` décrit les deux pièces | Pièces livrées, vérifiables sans le logiciel |
| CE-02 | Archive ZIP | Aucun fichier pour la pièce retirée; sa description porte le motif du retrait; son contenu n'est jamais lu | Une pièce retirée n'est pas livrée |
| CE-03 | FHIR R4 | La photo est un `DocumentReference` `current` dont `attachment.data` est le contenu, avec `size` et `hash` (SHA-1); le résumé est `entered-in-error`, sans données; le Bundle tient les règles minimales | Format clinique documenté, contenu intégré |
| CE-04 | Archive ZIP | Le fichier temporaire de l'archive est chiffré sur disque, puis effacé une fois l'archive libérée | Mémoire bornée sans copie en clair laissée sur le serveur |
