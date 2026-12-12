# Cas d'essai — US-406 et US-407 : paquet de tournée et synchronisation (application)

- **Exigences** : Devis 6.4 — « transmet à l'intervenant son horaire […] et les renseignements nécessaires
  à chaque intervention »; 6.8 — hors ligne sécurisé; 6.9 — « synchronisées automatiquement […] avec gestion
  des conflits et sans perte de données ».
- **Objet essayé** : `TelechargerLaTournee.telecharger`, `SynchroniserLesSaisies.synchroniser` (ADR-0050), sur
  des ports en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/tournee/synchronisation-des-saisies.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une visite chez Jeanne, une visite annulée chez Paul | Téléchargement | Deux visites, un seul dossier (Jeanne) | Minimisation : rien de l'usager d'une visite annulée |
| CE-02 | Intervenante sans la permission de la tournée | Téléchargement | Accès refusé | Refus par défaut |
| CE-03 | Confirmation à jour | Synchronisation, puis renvoi du même lot | Appliquée, puis « déjà reçue », rejouée une seule fois | Idempotence |
| CE-04 | Service confirmé par un autre depuis le téléchargement | Synchronisation de la confirmation | En conflit, tâche de réconciliation ouverte, saisie conservée | Jamais d'écrasement |
| CE-05 | Occurrence hors de la tournée | Synchronisation | Refusée, rien de conservé | Pas de rejeu hors de sa tournée |
| CE-06 | Identifiant déjà reçu pour une autre saisie | Synchronisation | Lot refusé entier, rien rejoué | Identifiant non ambigu |
| CE-07 | Confirmation hors ligne qui dit le service, le lieu et deux tâches réalisées (US-620, critère 7.1) | Synchronisation | Appliquée; le service, le lieu et les tâches parviennent tels quels aux services rendus | Parité avec l'écran web |
| CE-08 | Confirmation hors ligne sans service, lieu ni tâches | Synchronisation | Appliquée; service et lieu absents (ceux du planifié), aucune tâche | Le planifié par défaut |
| CE-09 | Confirmation hors ligne qui dit le mode de réalisation « En visioconférence » (US-623, addenda 3 Q19) | Synchronisation | Appliquée; le mode parvient tel quel aux services rendus | Mode de réalisation, hors ligne compris |
