# Cas d'essai — US-555 : la note signée hors ligne, vérifiée à la réception

- **Exigences** : addenda 1, Q24 — une note clinique doit pouvoir être documentée **et signée** hors ligne, puis
  synchronisée au retour du réseau, avec identification du signataire, intégrité et traçabilité; Devis 4.8
  (signature), 6.8 (hors ligne), 6.9 (synchronisation sans perte).
- **Objets essayés** : `NoteSigneeHorsLigne`, `SignatureHorsLigne`, `AttestationDeSignatureHorsLigne` (domaine) —
  ADR-0171.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/tournee/note-signee-hors-ligne.feature`.
- **Autres preuves** : `NoteSigneeHorsLigneTest` (vecteur partagé avec l'appareil),
  `NoteSigneeHorsLigneApplicationTest`, `AttestationsHorsLigneEnMemoireTest`, `TourneeSurPostgresTest` ›
  note signée hors ligne et contrat du dépôt, BDD de démarrage `points-d-entree-de-la-note-signee-hors-ligne.feature`,
  mobile `signature-hors-ligne.test.ts`.
- **Données** : l'intervention de 9 h (14 h UTC) le 20 novembre 2026; l'intervenante `inf.tremblay`; la note
  « Bain donné, peau intacte. » de 45 minutes; la signature à 9 h 05 selon l'appareil.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Note signée par l'intervenante, intacte | Elle la transmet le lendemain | Reçue; l'attestation garde 9 h 05 (appareil) et l'instant de réception | Q24 : signataire, intégrité, traçabilité |
| CE-02 | Note signée, texte modifié ensuite | Elle la transmet | Refus « modifiée après sa signature » | Intégrité : l'empreinte couvre le texte |
| CE-03 | Note signée par l'intervenante | Une collègue la transmet sous sa session | Refus « seule cette personne peut la transmettre » | Identification du signataire |
| CE-04 | Horloge de l'appareil en avance de 10 minutes sur le serveur | Elle transmet aussitôt | Refus « datée dans l'avenir » | Horloge non fiable : bornée par le serveur |
| CE-05 | Horloge de l'appareil en retard : signature 10 minutes avant l'intervention | Elle la transmet | Refus « signée avant l'intervention » | Horloge non fiable : bornée par l'intervention |
| CE-06 | Session échue après la signature; deux jours sans réseau | Elle se reconnecte et transmet | Reçue; délai de transmission de deux jours | Session expirée : la signature reste celle de la personne |
| CE-07 | Empreinte tronquée | Elle la transmet | Refus « 64 chiffres hexadécimaux » | Forme de la preuve |
