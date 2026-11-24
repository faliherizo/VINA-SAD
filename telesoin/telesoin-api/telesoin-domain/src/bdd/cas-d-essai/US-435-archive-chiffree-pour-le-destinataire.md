# Cas d'essai — US-435 : l'archive exportée, chiffrée pour la clé publique du destinataire

- **Exigence** : Devis 20.2 — « extraction sécurisée et exploitable », chiffrement décrit; 22.1 — stratégie de sortie;
  22.3 — canaux sécurisés.
- **Objets essayés** : `CleDuDestinataire`, `AlgorithmeDeLaCle`, `FormeDeLArchive` (domaine) — ADR-0083.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/donnees/archive-chiffree-pour-le-destinataire.feature`.
- **Autres preuves** : `CleDuDestinataireTest`, `DonneesDeLEtablissementApplicationTest` › archive chiffrée,
  `FinDeContratApplicationTest`, `ChiffreurOpenPgpTest` (aller-retour et altération détectée),
  `DechiffrementParGnuPgTest` (`gpg --decrypt` dans un conteneur), `DonneesDeLEtablissementSurPostgresTest` › clé du
  destinataire, Karma `donnees.spec.ts`, e2e `export-des-donnees.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune clé enregistrée | Annoncer la forme de l'archive | En clair | Sans clé, l'export reste possible, comme avant |
| CE-02 | Clé RSA de 4096 bits enregistrée | Annoncer la forme de l'archive | Chiffrée pour l'empreinte de cette clé | 20.2 : chiffrement pour le destinataire |
| CE-03 | — | Lire une clé RSA de 2048 bits | Refus « trop faible » | Seuil NIST SP 800-57 : RSA 3072 |
| CE-04 | — | Lire une clé ECDH de 256 bits | Acceptée | Courbe de 128 bits de sécurité |
| CE-05 | — | Lire une clé ElGamal de 4096 bits | Refus « non retenu » | Seuls RSA et ECDH sont retenus |
| CE-06 | Clé A annoncée | La clé B la remplace avant l'écriture | Refus, « relancez » | Le nom du fichier annoncé dit vrai |
