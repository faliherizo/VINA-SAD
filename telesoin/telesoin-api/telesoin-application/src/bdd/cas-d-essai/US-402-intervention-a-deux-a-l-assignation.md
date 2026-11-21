# Cas d'essai — US-402 : la consigne qui exige deux intervenants, à l'assignation (application)

- **Exigence** : Devis 3.5 — « La SOLUTION met en évidence les consignes ou interventions requises pour une
  prestation sécuritaire »; règle de planification « intervention à deux » (ADR-0055), sous la gravité que
  l'établissement fixe (paramètre `conflitDeuxIntervenants` du module « planification », ADR-0040).
- **Objet essayé** : `AssignerLesIntervenants.assigner` avec le port `ConsignesExigeantDeuxIntervenants`
  implanté sur la fiche usager (`ConsignesExigeantDeuxIntervenantsDeLaFiche`), les consignes étant consignées
  et retirées par `GererLesConsignesDeSecurite`; doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/intervention-a-deux.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Louise a une consigne « Intervention à deux » en vigueur (« Chien agressif »); visite chez elle mardi 9 h – 11 h | Le pilotage assigne inf.a seule, avec un motif | Bloquée : « DEUX_INTERVENANTS_REQUIS », le conflit dit « Intervention à deux : Chien agressif » | Bloquant par défaut, la consigne dite en clair |
| CE-02 | Même situation | Le pilotage assigne inf.a et inf.b ensemble, avec un motif (inf.b n'a pas d'horaire) | Assignée aux deux | Deux intervenants satisfont la consigne |
| CE-03 | Même situation; la consigne a été retirée | Le pilotage assigne inf.a seule, sans motif | Assignée, sans avertissement | Une consigne retirée ne contrôle plus rien |
| CE-04 | Même situation; l'établissement n'en fait qu'un avertissement | Le pilotage assigne inf.a seule, sans motif | En attente d'un motif : « DEUX_INTERVENANTS_REQUIS » | Gravité paramétrable par établissement |
