# Cas d'essai — US-422 : rapprocher les factures des prestataires (application)

- **Exigences** : Devis 9.1 — « les services facturés concordent avec les services autorisés et réalisés lorsque les
  données de réalisation et de facturation sont disponibles »; 7.4 (le facturé comparé à l'autorisé et au rendu).
- **Objets essayés** : `RapprocherLesFactures` (ADR-0067), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/facturation/factures-des-prestataires.feature`.
- **Données** : l'EÉSAD a une entente pour l'aide à domicile, un tarif de 35 $ l'heure, un mandat pour Louise, et
  1 h 30 d'aide réalisée chez elle le 2 mars 2027.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Les données ci-dessus | Le pilote importe une facture : 1,5 h le 2 mars pour 52,50 $ | La ligne concorde; montant attendu 52,50 $ | 9.1 : facturé = autorisé = réalisé |
| CE-02 | Les données ci-dessus | Le pilote importe 2 h le 3 mars pour 70 $ | La ligne est « non réalisée » | 9.1 : écart du réalisé |
| CE-03 | Les données ci-dessus | Le pilote importe 1,5 h le 2 mars pour 60 $ | La ligne est « montant hors tarif » | 9.1 : écart au tarif de l'entente |
| CE-04 | La facture de CE-02 | Le pilote l'approuve sans motif | Refus « exige un motif » | Une approbation malgré des écarts est motivée |
| CE-05 | La facture de CE-02 | Le pilote la conteste pour « Visite non réalisée » | La facture est « CONTESTEE » avec ce motif | Décision motivée, une seule |
