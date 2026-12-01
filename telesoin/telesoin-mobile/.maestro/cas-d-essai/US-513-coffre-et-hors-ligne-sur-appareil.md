# Cas d'essai — US-513 : trousseau, coffre et hors ligne sur simulateur iOS et émulateur Android

- **Exigences** : Devis 4.5, 6.4, 6.8, 6.9, 16.11 (ADR-0050, ADR-0057, ADR-0078, ADR-0118, ADR-0132).
- **Parcours** : `.maestro/01-connexion-et-tournee.yaml` à `.maestro/04-retour-du-reseau.yaml`; données
  `.maestro/donnees/demonstration.json`; joués par `outils/demontrer-sur-appareils.sh`, API servie par
  `outils/api-de-demonstration.mjs`.
- **Contrôles hors de l'écran** (script) : le stockage de l'application (AsyncStorage) ne contient ni le nom de
  l'usager, ni la consigne, ni le texte du brouillon; la clé du coffre est au trousseau (Keychain iOS; préférences
  chiffrées par une clé du Keystore Android); la doublure a reçu la saisie hors ligne une seule fois, à son heure de
  saisie (antérieure à sa réception).
- **Non éprouvé** : appareil physique (enclave sécurisée, Keystore matériel, vrai mode avion iOS — le simulateur
  iOS n'en a pas : la coupure y est faite par la doublure, qui ferme chaque connexion sans répondre).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| AP-01 | Application neuve, trousseau vide | Se connecter (intervenant) | « Tournée à jour »; bandeau « Tournée gardée chiffrée sur l'appareil; la clé est dans le trousseau du système. »; la visite du jour et sa consigne de sécurité |
| AP-02 | Fiche de la visite ouverte | Taper le début d'une note, attendre | « Note en cours gardée chiffrée sur l’appareil » |
| AP-03 | Brouillon gardé | Tuer l'application, la rouvrir | Le brouillon est relu (clé relue au trousseau, coffre déchiffré) |
| AP-04 | Stockage de l'application | Lire les fichiers de l'appareil | Aucun texte en clair : ni nom, ni consigne, ni brouillon |
| AP-05 | Réseau coupé (mode avion Android; doublure muette sur iOS) | Rouvrir l'application | « Hors ligne : tournée téléchargée le … »; la fiche reste lisible |
| AP-06 | Hors ligne | Écrire une note, « Signer et mettre la note en file » | « Saisie gardée sur l’appareil »; « Note — En attente d’envoi » |
| AP-07 | Saisie en attente | Rétablir le réseau, sans toucher l'écran | « Note — Envoyée » d'elle-même; la doublure l'a reçue une fois, `saisieA` antérieure à la réception |
| AP-08 | Chaque écran parcouru | Lire la hiérarchie d'accessibilité | Tout élément touchable porte un libellé et mesure au moins 44 points de côté |
