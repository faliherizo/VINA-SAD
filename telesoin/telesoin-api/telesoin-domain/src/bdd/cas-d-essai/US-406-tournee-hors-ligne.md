# Cas d'essai — US-406 et US-407 : tournée hors ligne et saisies de terrain (domaine)

- **Exigences** : Devis 6.8 — « fonctionne en mode hors ligne sécurisé […] et confirmer le service »;
  6.9 — « synchronisées automatiquement au retour de la connectivité, avec gestion des conflits et sans perte
  de données »; 16.11 — « minimisées, chiffrées et effacées selon une règle configurable ».
- **Objet essayé** : `OperationDeTerrain`, `LotDeSynchronisation`, `ReglesDeLaTournee`, `OperationRecue.Issue`
  (ADR-0050).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/tournee/tournee-hors-ligne.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Confirmation saisie sur la version 0 | Le serveur trouve la version 0 | Pas de conflit | Version optimiste |
| CE-02 | Confirmation saisie sur la version 0 | Le serveur trouve la version 1 | Conflit | Jamais d'écrasement |
| CE-03 | Note saisie sur la version 0 | Le serveur trouve la version 3 | Pas de conflit | Une note s'ajoute, ne remplace rien |
| CE-04 | Saisie datée 10 min dans l'avenir | Vérification de l'instant | Refus « heure de l'appareil » | Dérive tolérée de 5 min |
| CE-05 | Deux saisies sous le même identifiant | Constitution du lot | Refus « une fois par lot » | Idempotence non ambiguë |
| CE-06 | 101 saisies | Constitution du lot | Refus « découpez » | Lot borné à 100 |
| CE-07 | Établissement sans règle | Règles par défaut | Jour seul, 24 h | Défaut de produit (question 6.8) |
| CE-08 | Conservation demandée de 96 h | Règles de l'établissement | Refus « 72 » | Borne haute de conservation |
| CE-09 | Saisie appliquée | Inscription de l'issue | Aucun contenu conservé | Minimisation (23.9) |
| CE-10 | Conflit sans contenu | Inscription de l'issue | Refus « conserve » | Un conflit garde la saisie |
