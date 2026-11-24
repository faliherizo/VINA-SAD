# Cas d'essai — US-444 : sceau électronique des actes de signature et vérification (application)

- **Exigences** : Devis 4.8 — « La SOLUTION permet la signature électronique, l'approbation et la cosignature selon le
  rôle, le type de document et les règles configurées. » Devis 4.2 — plans signés.
- **Objet essayé** : `SignerLesDocuments.signer`, `cosigner`, `refuser`, `verifier`; `ScellementDesSignatures`,
  `FournisseursDeSignatureElectronique` (ADR-0093), sur doubles en mémoire (`MondeDesSignatures`) : la signature
  authentifiée interne et un fournisseur tiers d'essai (`SignatureElectroniqueDEssai`), fidèle au contrat du port
  éprouvé contre le vrai VinaSign (`SignatureVinaSignContratTest`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/signature/scellement-des-signatures.feature`.

Situation commune : un établissement, une fiche d'évaluation de plaie rédigée par « inf.tremblay ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun fournisseur configuré | L'autrice signe, puis vérifie | Contenu intact; un sceau « interne » valide, sans horodatage tiers | La signature authentifiée interne reste le fournisseur par défaut |
| CE-02 | L'établissement est configuré pour le fournisseur tiers | L'autrice signe, puis vérifie | Un sceau du tiers, valide, horodaté, signataire attesté, niveau « CAdES-B-T » | Le fournisseur se choisit par configuration de l'établissement |
| CE-03 | Fournisseur tiers; fiche signée | Le contenu de la fiche change, puis vérification | Contenu modifié; le sceau est invalide | Un sceau ne couvre que l'empreinte scellée |
| CE-04 | Fournisseur tiers injoignable | L'autrice signe | Signature indisponible; la fiche reste « NON_SIGNE », aucun sceau | Aucun acte sans sceau |
| CE-05 | Règle : cosignature « SUPERVISION »; fiche signée | « sup.roy » refuse au motif « Objectif imprécis », puis vérification | Un seul sceau, celui de la signature | Un refus n'est pas scellé |
| CE-06 | Fiche signée | « ins.lavoie » (inscription) vérifie | Refus (accès) | Permission de consulter les signatures exigée |
