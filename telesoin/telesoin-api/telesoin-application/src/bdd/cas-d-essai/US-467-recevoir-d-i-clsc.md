# Cas d'essai — US-467 : recevoir d'I-CLSC demandes, épisodes, assignations, statuts et identifiants (application)

- **Exigences** : Devis 19.8 — « les demandes, épisodes, assignations, statuts et informations connexes créés ou reçus
  dans I-CLSC sont rendus disponibles dans la SOLUTION », I-CLSC restant système source; 3.1 — identifiants I-CLSC.
- **Objets essayés** : `RecevoirDICLSC`, `TraiterLesFaitsDICLSC`, `LotRecuDICLSC` (ADR-0112), sur doubles en mémoire
  (dépôt de fichiers simulé, journal d'interface, faits proposés).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/interfacage/reception-iclsc.feature`.
- **Format** : TSI1 d'hypothèse, symétrique du lot transmis (ADR-0064).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Louise porte « ICLSC-77 »; I-CLSC dépose un lot de deux faits pour elle | Passage de la réception | Lot « TRAITE », deux faits proposés à l'équipe, fichier classé | Reçu, journal, proposé |
| CE-02 | Le lot de CE-01 reçu | I-CLSC redépose le même lot | Doublon au journal; aucun fait de plus | Idempotent |
| CE-03 | Un lot dont un fait vise « ICLSC-99 », que personne ne porte | Réception, puis Paul porte « ICLSC-99 », reprise | Lot « EN_ERREUR »; puis « TRAITE » et le fait de Paul proposé | Rejouable sans perte |
| CE-04 | Un lot dont l'empreinte ne concorde pas | Réception | Lot « REJETE », aucun fait | Intégrité |
| CE-05 | Un identifiant I-CLSC « ICLSC-55 » reçu pour le NAM de Paul | Le pilote l'accepte | La fiche de Paul porte « ICLSC-55 » | Identifiant I-CLSC (3.1) |
| CE-06 | Un fait proposé | Le pilote l'écarte sans motif | Refus « exige un motif » | Décision motivée |
