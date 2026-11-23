# Cas d'essai — US-402 : index patient maître et doublons d'usagers (application)

- **Exigences** : Devis 3.1 — créer ou rapprocher le dossier à partir de l'index patient maître; 19.7 — conserver les
  identifiants des systèmes sources, prévenir les doublons, rapprocher, fusionner et annuler une fusion de façon
  contrôlée; 19.9 — s'interfacer avec l'index patient (A28, A31, A04, A08, A24, A40, A47, A37) sans perte de données.
- **Objets essayés** : `SynchroniserAvecLIndexPatient`, `GererLesDoublonsDUsagers` (ADR-0065), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/index-patient-et-doublons.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun dossier pour le NAM de Louise | L'index envoie A28 : P-1, NAM, Tremblay Louise | Un dossier est créé (source « Index patient maître ») et porte P-1 | 3.1 : créer depuis l'index |
| CE-02 | Le dossier de Louise, inscrit à la main | L'index envoie A04 : P-7 avec le même NAM | Le dossier est rapproché par le NAM et porte P-7; aucun second dossier | 19.7 : prévenir les doublons, rapprocher |
| CE-03 | Le dossier créé en CE-01 | L'index envoie A31 : P-1, nom Tremblay-Côté | Le nom est mis à jour; le changement est à l'historique de la fiche | 19.9 : données démographiques reçues |
| CE-04 | Les dossiers P-1 et P-2 | L'index envoie A40 : P-1 survivant, MRG P-2 | Un doublon « Fusion reçue de l'index (A40) » est proposé; rien n'est fusionné d'office | 19.7 : fusion contrôlée |
| CE-05 | Le doublon de CE-04 | La personne à l'inscription fusionne avec un motif, puis annule la fusion | Le doublon est « Fusion annulée », deux décisions motivées | 19.7 : annulation contrôlée d'une fusion |
| CE-06 | Le doublon de CE-04 | La personne écarte sans motif | Refus « motivée » | Toute décision est motivée |
