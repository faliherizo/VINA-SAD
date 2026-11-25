# Cas d'essai — US-455 : confirmer un service par signature de l'usager, géolocalisation ou appel (application)

- **Exigences** : Devis 7.6 — « La SOLUTION permet plusieurs mécanismes de confirmation du service selon les profils
  d'accès autorisés, sans imposer un mécanisme unique à tous les contextes. » Devis 8.5 (le partenaire confirme les
  services, mécanisme déjà livré, ADR-0047). Question 7.6 : « mobile intervenant, signature de l'usager,
  géolocalisation, appel téléphonique, portail partenaire ».
- **Objet essayé** : `ConfirmerLesServicesRendus.consulter` et `confirmer`, `CorrigerLesServicesRendus.proposer`;
  les stratégies `SignatureDeLUsagerRecueillie`, `ConfirmationGeolocalisee`, `AppelDeConfirmationConsigne` au registre
  `MecanismesDeConfirmation` (ADR-0043, ADR-0103), sur doubles en mémoire (`MondeDesPreuvesDeConfirmation`) : un
  fournisseur de signature d'essai fidèle au contrat du port de l'ADR-0093, un lieu localisé.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/servicerendu/confirmer-avec-preuve.feature`.

Situation commune : la visite d'hier chez Louise Tremblay, au « 12 rue des Érables » (localisé), assignée à
« inf.a » (intervenante, équipe SAD); « pilote » est au pilotage de la même équipe.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Paramètres par défaut | « inf.a » consulte la visite | Seul « PAR_L_INTERVENANT » lui est offert | Les mécanismes à preuve sont désactivés par défaut |
| CE-02 | L'établissement active les trois mécanismes | « inf.a », puis « pilote », consultent la visite | « inf.a » : intervenant, signature, géolocalisation; « pilote » : saisie, appel | Chaque mécanisme est permis par profil |
| CE-03 | Signature activée | « inf.a » fait signer Louise Tremblay d'un tracé | Version « SIGNATURE_DE_L_USAGER »; récapitulatif signé citant l'usager et le tracé; sceau du fournisseur intègre; seule l'empreinte transmise | Le récapitulatif est scellé, aucune donnée de santé ne part |
| CE-04 | Signature activée | Le fils de l'usager, représentant, tape son nom | Preuve sans tracé, « nom tapé par le signataire », qualité « REPRESENTANT » | Alternative à qui ne peut tracer |
| CE-05 | Signature activée; fournisseur injoignable | « inf.a » fait signer | Signature électronique indisponible; la visite reste sans service rendu | Aucune confirmation sans sa preuve |
| CE-06 | Géolocalisation activée | « inf.a » confirme à 120 m du lieu | Constat « DANS_LA_ZONE », distance 100 m, tolérance 250 m; aucune coordonnée dans la preuve | Minimisation de la position |
| CE-07 | Géolocalisation activée, tolérance 50 m | « inf.a » confirme à 120 m du lieu | Constat « HORS_DE_LA_ZONE » | La tolérance est un paramètre de l'établissement |
| CE-13 | Géolocalisation activée, arrondi 200 m | « inf.a » confirme à 120 m du lieu | Constat « DANS_LA_ZONE », distance 200 m | Le pas d'arrondi est un paramètre de l'établissement (50 m au moins) |
| CE-08 | Géolocalisation activée | « inf.a » refuse la permission à son appareil | Confirmation consignée, constat « PERMISSION_REFUSEE », sans distance | Le refus de la permission ne bloque pas, il se consigne |
| CE-09 | Appel activé | « pilote » consigne un appel d'hier 16 h 30, joint, « Louise », « Visite faite » | Version « APPEL_DE_CONFIRMATION » par « pilote »; appel joint, interlocuteur et issue conservés | L'appel est consigné par l'équipe |
| CE-10 | Appel activé | « pilote » consigne un appel daté de demain | Refus : l'appel a eu lieu avant d'être consigné | Pas d'appel à venir |
| CE-11 | Signature activée; visite confirmée par signature | « inf.a » propose une correction par signature | Refus : une correction se propose par un mécanisme sans preuve | La preuve atteste la confirmation |
| CE-12 | Signature activée, « inf.a » sans la permission de recueillir la signature | « inf.a » fait signer | Refus (accès) | Permission propre au mécanisme |
