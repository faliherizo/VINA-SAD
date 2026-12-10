# Cas d'essai — US-606 : la signature de l'usager sur place, dans une session intégrée de VinaSign (application)

- **Exigence** : Devis 7.6 — la confirmation du service rendu par la signature de l'usager. L'usager, ou son
  représentant légal, n'a pas de compte Télésoin : il signe **sur l'appareil de l'intervenante présente**, dans une
  session intégrée du fournisseur de signature (signataire « sur place » de VinaSign, enveloppe « empreinte ») —
  ADR-0209 (après ADR-0103 et ADR-0126; côté VinaSign, VS-ADR-010 et VS-143).
- **Objets essayés** : `SignatureSurPlaceDeLUsager.ouvrir` (`POST
  /api/services-rendus/occurrences/{occurrence}/signature-sur-place`), qui passe les contrôles de la confirmation
  (`PreparationDeLaConfirmation`) et n'envoie au fournisseur que l'empreinte du récapitulatif, le nom déclaré et, pour
  un représentant, celui de l'usager; `SignatureSurPlaceDeLUsager.annuler` (`POST …/signature-sur-place/{enveloppe}/
  annulation`); `ConfirmerLesServicesRendus.confirmer`, qui relit l'enveloppe signée chez le fournisseur
  (`SignatureDeLUsagerRecueillie`) et conserve son sceau avec la preuve.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/servicerendu/signer-sur-place.feature`.
- **Doubles** : `SignaturesSurPlaceDEssai`, qui tient le contrat du port `SignaturesSurPlace` (sceau sur l'empreinte
  exacte de l'enveloppe signée, annulation d'une enveloppe non signée de même empreinte); le contrat est rejoué contre
  le vrai VinaSign (`SignaturePersonnelleVinaSignContratTest`, Testcontainers) et son simulateur.
- **Autres preuves** : `SignatureSurPlaceTest` et `SignataireSurPlaceTest` (domaine),
  `SignatureSurPlaceApplicationTest`, `SignaturesSurPlaceParLeFournisseurTest`, `SignatureSurPlaceControllerTest`,
  `ConfigurationSignatureElectroniqueTest` › sur place, `ServicesRendusSurPostgresTest` › preuves, Karma
  `fenetre-de-signature-sur-place.spec.ts`, `occurrence-a-rendre.spec.ts`, `preuves-de-confirmation.spec.ts`, e2e
  `signature-sur-place-vinasign.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Signature de l'usager activée; l'établissement a retenu VinaSign pour signer sur place | inf.a consulte la visite | La signature sur place est offerte par « vinasign », avec l'origine de son interface intégrée | 7.6 : offerte seulement là où l'établissement l'a retenue |
| CE-02 | CE-01 | inf.a ouvre la session pour « Louise Tremblay », en qualité d'usager | Une enveloppe et l'adresse de sa session; le fournisseur reçoit une empreinte SHA-256, le nom déclaré et l'intervenante attestée — jamais le récapitulatif | Minimisation : seule l'empreinte part chez le fournisseur |
| CE-03 | CE-01 | inf.a ouvre la session pour « Marc Tremblay », représentant légal | Le fournisseur reçoit aussi le nom de la personne représentée, « Tremblay, Louise » | VS-ADR-010 : un représentant nomme qui il représente |
| CE-04 | CE-02, la personne a signé dans la session | inf.a confirme en nommant l'enveloppe | La visite est confirmée par « SIGNATURE_DE_L_USAGER »; la preuve nomme l'enveloppe, n'a pas de tracé, porte le sceau horodaté du fournisseur sur l'empreinte du récapitulatif | 7.6 : la preuve est relue chez le fournisseur, pas crue de l'appareil |
| CE-05 | CE-02, la personne n'a pas (encore) signé | inf.a confirme en nommant l'enveloppe | Refus; aucun service rendu | Aucune confirmation sans sa preuve |
| CE-06 | CE-02, la personne a signé | inf.a confirme une autre saisie (autre signataire) avec la même enveloppe | Refus « ne relie pas »; aucun service rendu | L'empreinte lie l'enveloppe à ce qui a été signé |
| CE-07 | CE-02 | inf.a abandonne la session (fenêtre refermée) | L'enveloppe est annulée chez le fournisseur | Rien ne reste à signer en suspens |
| CE-08 | L'établissement n'a pas retenu de fournisseur | inf.a consulte la visite, puis ouvre une session | Rien n'est offert; l'ouverture est refusée « n'est pas offerte » | Refus par défaut |
| CE-09 | CE-01 | Le pilotage, non assigné, ouvre une session | Accès refusé; rien n'est envoyé au fournisseur | Seule l'intervenante assignée qui peut recueillir la signature |
