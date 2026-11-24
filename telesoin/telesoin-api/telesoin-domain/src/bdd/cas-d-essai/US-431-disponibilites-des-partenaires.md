# Cas d'essai — US-431 : les disponibilités déclarées par les partenaires

- **Exigence** : Devis 8.4 — échanges bidirectionnels avec les partenaires autorisés relativement aux demandes, aux
  services et à leurs disponibilités.
- **Objets essayés** : `DisponibiliteDuPartenaire` (domaine); `DisponibilitesDesPartenaires` (application) — ADR-0077.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/disponibilites-des-partenaires.feature`.
- **Autres preuves** : `DisponibiliteDuPartenaireTest`, `PartenairesApplicationTest` › disponibilités,
  `DisponibilitesDesPartenairesSurPostgresTest`, Karma `disponibilites-du-partenaire.spec.ts`, e2e `partenaires.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | 4 places déclarées pour le mois | Lire le jour | 4 places | 8.4 : la disponibilité se lit |
| CE-02 | Puis 0 place déclarée pour une semaine du mois | Lire un jour de cette semaine | 0 place | 8.4 : la plus récente qui couvre le jour fait foi |
| CE-03 | Même situation | Lire un jour après la semaine | 4 places | 8.4 : la déclaration plus ancienne vaut encore hors de la semaine |
| CE-04 | Aucune déclaration ne couvre le jour | Lire | Aucune | 8.4 : rien n'est supposé |
| CE-05 | Période qui finit avant de commencer | Déclarer | Refus | 8.4 : une période va du premier au dernier jour |
