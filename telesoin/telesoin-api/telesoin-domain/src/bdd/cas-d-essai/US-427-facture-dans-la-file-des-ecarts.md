# Cas d'essai — US-427 : le service facturé rejoint la file des écarts

- **Exigence** : Devis 7.4 — rapprocher le service **autorisé, planifié, rendu et facturé**, et signaler les écarts.
- **Objets essayés** : `Rapprochement.facturation`, `ServiceFacture.facture` (domaine); `RapprocherLesServices`
  (application), lisant les lignes facturées par le port `ServicesFactures` (adaptateur `ServicesFacturesJdbc`) —
  ADR-0071.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/servicerendu/facture-dans-la-file-des-ecarts.feature`.
- **Autres preuves** : `RapprochementTest` › facturation, `ServicesRendusApplicationTest` › facture,
  `FacturationSurPostgresTest` (lecture des lignes), e2e `services-rendus.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Occurrence rendue et autorisée; une ligne de facture concordante, même usager, jour et service | Rapprocher | Aucun écart; la ligne facture l'occurrence | 7.4 : le facturé concordant ne fait pas écart |
| CE-02 | Même occurrence; une seconde ligne en double | Rapprocher | Écart « FACTURE_EN_ECART » | 7.4 : un facturé discordant fait écart sur l'occurrence |
| CE-03 | Une ligne du lendemain | Rapprocher | La ligne ne facture pas l'occurrence | 7.4 : le rattachement exige le même jour |
| CE-04 | Une ligne dont le NAM n'est pas reconnu | Rapprocher | La ligne ne facture pas l'occurrence | 7.4 : on ne devine pas l'usager |
| CE-05 | Une ligne facturée pour un usager de la file, sans occurrence ce jour-là | Lire la file | Listée à part, « Facturé sans occurrence planifiée » (application) | 7.4 : le facturé sans planifié se voit |
