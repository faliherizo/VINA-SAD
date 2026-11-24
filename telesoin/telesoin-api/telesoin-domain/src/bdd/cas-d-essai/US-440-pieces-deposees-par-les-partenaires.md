# Cas d'essai — US-440 : les pièces déposées par les partenaires, en quarantaine

- **Exigence** : Devis 8.4 — échanges bidirectionnels avec les partenaires autorisés, pièces jointes comprises : le
  partenaire dépose à son tour un document que l'établissement reçoit.
- **Objets essayés** : `PieceDeposeeParLePartenaire` (domaine); `PiecesDeposeesParLesPartenaires` (application) —
  ADR-0089.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/pieces-deposees-par-les-partenaires.feature`.
- **Autres preuves** : `PieceDeposeeParLePartenaireTest`, `PartenairesApplicationTest` › pièces déposées par le
  partenaire, `DossierPourLesPiecesDeposeesTest`, `PiecesDeposeesSurPostgresTest`, `DestructionSurPostgresTest`,
  `PiecesDeposeesControllerTest`, Karma `pieces-deposees.spec.ts`, e2e `partenaires.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Mandat en cours | Le partenaire dépose un PDF déclaré « application/pdf » | Pièce en quarantaine, hors du dossier | 8.4 : rien n'entre seul au dossier |
| CE-02 | Mandat en cours | Le partenaire dépose un exécutable renommé « rapport.pdf » | Refus | La signature binaire décide, pas le nom ni le type déclaré |
| CE-03 | Mandat en cours | Le partenaire dépose un PDF déclaré « image/png » | Refus | Le type déclaré doit correspondre au contenu |
| CE-04 | Mandat en cours | Le partenaire dépose « ../../rapport.pdf » | Nom gardé : « rapport.pdf » | Le nom est assaini |
| CE-05 | Pièce en quarantaine, non analysée | L'équipe l'accepte | Acceptée, versée au dossier | L'acceptation d'une pièce non analysée reste possible |
| CE-06 | Pièce en quarantaine | L'équipe la refuse sans motif | Refus | Un refus est motivé |
| CE-07 | Pièce acceptée | L'équipe la refuse | Refus | Une seule décision |
| CE-08 | Pièce où l'analyseur a détecté une menace | L'équipe l'accepte | Refus | Une menace détectée n'entre pas au dossier |
| CE-09 | Mandat terminé | Le partenaire dépose un PDF | Refus | Seulement sur un mandat en cours |
