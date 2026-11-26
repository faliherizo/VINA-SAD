# Cas d'essai — US-469 : importer les grilles tarifaires des prestataires (application)

- **Exigences** : Devis 9.1 — les services facturés concordent avec les services autorisés et réalisés; les tarifs
  qui servent au rapprochement viennent des grilles de l'organisme.
- **Objets essayés** : `ImporterLesGrillesTarifaires`, `LectureDeGrille`, `GrilleTarifaire`, `RapprochementDeFacture`
  (tarif le plus récent), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/facturation/grilles-tarifaires.feature`.
- **Données** : l'EÉSAD de la Côte, son entente « E-2027 » couvre le service « AIDE ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'entente E-2027 | Essayer à blanc une grille de deux lignes valides | 2 lignes acceptées, aucune refusée; aucun tarif inscrit | Essai à blanc |
| CE-02 | L'entente E-2027 | Essayer une grille dont une ligne vise « E-9 » et une autre l'unité « JOUR » | Lignes 2 et 3 refusées, chacune avec sa raison; mise en vigueur refusée | Refus ligne par ligne |
| CE-03 | L'essai de CE-01 | Mettre en vigueur avec le motif « Grille 2027 » | Version 1, 2 tarifs inscrits | Version datée |
| CE-04 | La version 1 (45 $ l'heure dès le 2027-01-01) | Mettre en vigueur une version 2 (50 $ dès le 2027-03-01) | Version 2; une heure du 2027-03-15 attend 50 $, une du 2027-02-15 attend 45 $ | La version la plus récente l'emporte |
| CE-05 | Une grille valide | Mettre en vigueur sans motif | Refus « exige un motif » | Décision motivée |
| CE-06 | Un intervenant | Essayer une grille | Refus d'accès | Refus par défaut |
