# Cas d'essai — US-471 : témoins externes du journal et épuration sous gel

- **Exigence** : Devis 16.14 — journaux protégés contre l'altération, conservés; en appui de 16.19 (gel).
- **Objets essayés** : `AncrerLeJournal`, `VerifierLesAncragesDuJournal`, `EpurerSelonLeCalendrier` (application);
  `VerificationDesAncrages`, `RepereurDEcheances` (domaine); `CoffreDesAncragesS3` (infrastructure) — ADR-0115.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/journal/ancrage-externe-du-journal.feature` (CE-01 à CE-09);
  CE-10 à CE-12 sur PostgreSQL réel (`ConservationSurPostgresTest`) et au domaine (`ReperageEtEpurationTest`).
- **Autres preuves** : `VerificationDesAncragesTest`, `AncrageDuJournalApplicationTest`, `CoffreDesAncragesS3Test`
  (simulateur S3), `AncrageDuJournalSurMinioTest` (verrou COMPLIANCE réel), `ConservationSurPostgresTest` › gel.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Journal de trois entrées, coffre configuré | L'ordonnanceur ancre, deux fois | Un seul témoin de tête, au rang 3 | Dépôt idempotent |
| CE-02 | CE-01, puis deux entrées de plus | L'ordonnanceur ancre | Un second témoin, au rang 5 | Chaque tête est témoignée |
| CE-03 | CE-02 | L'administration vérifie les témoins | Deux témoins concordants, aucun écart | La chaîne suit ses témoins |
| CE-04 | CE-02, puis toute la chaîne est réécrite, empreintes recalculées | Vérifier les témoins | Écart « chaîne réécrite » au rang 3 | Une réécriture cohérente est décelée |
| CE-05 | CE-02, puis les deux dernières entrées et la tête sont effacées | Vérifier les témoins | Écart « entrées disparues » au rang 5 | Une troncature cohérente est décelée |
| CE-06 | CE-02, puis une épuration ancre le rang 3 | Ancrer, vérifier | Témoin d'épuration au rang 3; aucun écart | L'ancre d'épuration est témoignée |
| CE-07 | Coffre non configuré | L'ordonnanceur ancre; vérifier | Rien n'est déposé; « non configuré » | Absence dite, jamais tue |
| CE-08 | Coffre injoignable | Ancrer; vérifier | Échec compté; « injoignable » | Une panne ne passe pas pour une preuve |
| CE-09 | Compte sans permission du journal | Vérifier | Refus | Refus par défaut |
| CE-10 | Trois entrées échues, la deuxième désigne un usager gelé | Épurer | La première seule est retirée | Le gel ne retient que les entrées visées et celles qui les suivent |
| CE-11 | La première entrée échue désigne un usager gelé | Proposer | Rien à épurer du journal; la raison est dite | La chaîne ne s'épure que par le début |
| CE-12 | Un gel vise une catégorie | Proposer | L'épuration du journal est suspendue, la raison dite | Un gel de catégorie ne se rattache à aucune entrée |
