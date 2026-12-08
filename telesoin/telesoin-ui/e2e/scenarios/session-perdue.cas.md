# Cas e2e — session perdue : plus de messages d'erreur à l'ouverture ni à chaque page

- **Bogue** (signalé le 2026-12-08) : après connexion, et à chaque changement de page, des messages « Une erreur est
  survenue » s'ouvraient sans cesse. Reproduit sur la démo OVH : la session avait pris fin côté serveur (expirée ou
  fermée ailleurs) alors que l'onglet gardait l'identité. Chaque requête en vol répondait 401, et chacune était
  annoncée comme une erreur.
- **Correction** : un 401 sans motif, hors des adresses de session, n'est plus annoncé. La fin de session est
  constatée une seule fois : identité effacée, retour à la connexion avec « Votre session a pris fin. Reconnectez-vous
  pour continuer. ». Un mot de passe ou un code refusé à la connexion reste annoncé.
- **Données** : `e2e/donnees/session-perdue.json`; le double d'API, puis toutes les adresses `/api/**` refusées en
  401. Données fictives.
- **Contrôles** : axe-core sans violation et mise en page (360 à 1680 px) sur l'écran de connexion qui en résulte.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-SP-01 | Identité dans l'onglet, session close côté serveur | ouvrir `/accueil` | écran de connexion; le message « Votre session a pris fin… »; aucun « Une erreur est survenue » |
| CE-SP-02 | Connecté sur l'accueil, la session prend fin | aller à « Mon horaire » sans recharger | écran de connexion; le message une fois; aucun « Une erreur est survenue » |
