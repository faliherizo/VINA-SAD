# ADR-0209 — L'usager signe sur place, sur l'appareil de l'intervenante, dans une session intégrée de VinaSign

- **Statut** : Accepté
- **Date** : 2026-12-10
- **Exigences** : Devis **7.6** (confirmation du service rendu par la signature de l'usager); Loi 25 / LPRPSP
  (minimisation : rien du dossier ne part chez le fournisseur); Loi concernant le cadre juridique des technologies
  de l'information (lien entre la signature et le document, intégrité); WCAG 2.2 AA / SGQRI 008 3.0 (fenêtre
  tendue à l'usager : cibles de 44 px)
- **S'appuie sur** : ADR-0103 (mécanismes de confirmation à preuve, signature sur l'appareil scellée par le
  fournisseur), ADR-0126 (signature personnelle par VinaSign : port `ServiceDeSignaturePersonnelle`, intégration de
  l'iframe, attestation de l'utilisateur), ADR-0093 (sceau électronique); côté VinaSign : VS-ADR-010 (signataire
  « sur place »), VS-142 et VS-143 (enveloppe « empreinte » de bout en bout), VS-ADR-015 (horodatage vérifié jusqu'aux
  ancres déclarées)
- **Migration** : Liquibase 248 (`preuve_de_confirmation.enveloppe`, contrainte `ck_preuve_de_confirmation_enveloppe`)
- **Story** : US-606

## Contexte et problème

Depuis ADR-0103, l'usager confirme le service en signant **sur l'appareil** de l'intervenante — tracé ou nom tapé —
et Télésoin fait sceller l'empreinte du récapitulatif par le fournisseur de sceau. ADR-0126 a branché VinaSign pour
la signature **personnelle** du professionnel, mais a laissé en « Reste » la signature de l'usager dans une session
intégrée : VinaSign n'avait ni signataire sans courriel ni attestation, ni écran capable de signer une enveloppe sans
document (défauts 1 à 4 d'ADR-0126). Ces défauts sont corrigés sur la branche `correctifs-telesoin` de VinaSign
(signataire `sur-place`, enveloppe `empreinte` portant titre et SHA-256, écran du signataire qui présente l'empreinte).

Il reste à décider comment Télésoin s'en sert : l'usager, ou son représentant légal, n'a pas de compte; c'est
l'intervenante présente qui est authentifiée, et c'est elle que VinaSign doit attester; et la confirmation ne doit
être consignée qu'une fois la signature **relue chez VinaSign**, jamais crue de l'appareil.

## Options envisagées

1. **Attendre une solution native de l'organisme** (statu quo d'ADR-0126) : la signature de l'usager reste un tracé
   scellé par Télésoin; le défaut était chez VinaSign, désormais corrigé. Rejetée.
2. **Session suivie en base, comme la signature personnelle** (table d'état des enveloppes, conclusion par
   `…/conclusion`, webhooks) : une seconde machine à états pour un acte qui n'existe qu'au moment de la confirmation,
   et des enveloppes orphelines à purger quand la confirmation n'arrive jamais. Rejetée.
3. **Reprendre la branche `lot-signature-usager` (US-525, ADR-0137 jamais fusionné)** : implémentation antérieure plus
   large (consentement 16.18, CMS par signataire, vérification), restée loin derrière `develop` (migrations 184-185
   prises depuis, modèle des preuves refondu par ADR-0103 et ADR-0123). La porter coûte plus que refaire sur le modèle
   actuel. Rejetée; ses idées d'écran ont été reprises.
4. **Sans état : l'empreinte du récapitulatif lie l'enveloppe à la confirmation** (retenue).

## Décision

- **Port du domaine des services rendus** `SignaturesSurPlace` (`offre`, `ouvrir`, `sceauDeLaSignature`, `annuler`),
  indépendant du module signature; adaptateur `SignaturesSurPlaceParLeFournisseur` (infrastructure) qui le traduit vers
  `ServiceDeSignaturePersonnelle` d'ADR-0126. `SignatairePersonnel` (scellée) s'ouvre à `SignataireSurPlace` : nom
  déclaré, qualité (`usager` ou `representant-legal`), personne représentée (exigée pour un représentant, interdite
  autrement) et `SignataireAtteste` de l'intervenante présente — c'est elle que VinaSign atteste (`sub`, méthodes,
  instant d'authentification).
- **Ouverture** `POST /api/services-rendus/occurrences/{occurrence}/signature-sur-place` (201, corps : la
  confirmation telle qu'elle sera envoyée). `SignatureSurPlaceDeLUsager.ouvrir` passe **les mêmes contrôles que la
  confirmation** (`PreparationDeLaConfirmation`, extraite de `ConfirmerLesServicesRendus`) : intervenante assignée,
  permission de recueillir la signature, mécanisme activé, saisie complète. Elle recalcule le récapitulatif, en tire
  l'empreinte SHA-256 et ouvre chez VinaSign une enveloppe `empreinte` intitulée « Confirmation d'un service à
  domicile » dont la référence externe porte cette empreinte (`telesoin-sha256-<hex>-<réf>`). Seuls partent chez
  VinaSign : l'empreinte, le nom déclaré, la qualité et, pour un représentant, le nom de l'usager — jamais le texte du
  récapitulatif ni aucun autre renseignement du dossier.
- **Confirmation** : la preuve nomme l'enveloppe (`CommandePreuve.SignatureRecueillie.enveloppe`); le récapitulatif
  est recalculé, et `SignaturesSurPlace.sceauDeLaSignature` exige que VinaSign dise l'enveloppe **signée** et sur
  **exactement** cette empreinte — sinon refus (`…sur-place-pas-signee`, `…sur-place-refusee-par-le-fournisseur`).
  `SignatureDeLUsager.signeeSurPlace` conserve récapitulatif (« Signature : en personne, sur l'appareil de
  l'intervenant, dans une session de vinasign »), sceau horodaté du fournisseur et enveloppe, **sans tracé**
  (invariant du domaine et contrainte `ck_preuve_de_confirmation_enveloppe`).
- **Annulation** `POST …/signature-sur-place/{enveloppe}/annulation` (204) : la fenêtre refermée sans signature
  abandonne l'enveloppe, seulement si elle porte l'empreinte de la même confirmation; une enveloppe déjà signée n'est
  pas annulée (`…sur-place-deja-signee`). Ouverture et annulation sont journalisées
  (`OUVRIR_UNE_SIGNATURE_SUR_PLACE`, `ANNULER_UNE_SIGNATURE_SUR_PLACE`).
- **Configuration** (refus par défaut) : `telesoin.signature-electronique.sur-place.par-etablissement.<code>=vinasign`
  retient le fournisseur par établissement; `…sur-place.niveau` (défaut `simple` : l'attesté est l'intervenante, pas
  le signataire); l'origine de l'iframe est `…vinasign.origine-signataire`, retenue seulement si `…vinasign.serveur`
  est configuré. Un fournisseur retenu mais non configuré fait refuser le démarrage. Sans réglage, rien n'est offert :
  l'usager signe sur l'appareil comme avant.
- **Interface** : la vue de l'occurrence porte `signatureSurPlace` (fournisseur, origine) quand l'établissement l'offre
  et que l'usager peut signer; la saisie de la preuve propose alors une troisième façon de signer; « Confirmer »
  ouvre la session puis la fenêtre `ts-fenetre-de-signature-sur-place` (dialogue modal, iframe sur l'origine
  configurée seulement, avis VS-055); à « signé », la confirmation part avec l'enveloppe; fermeture, refus ou erreur
  abandonnent l'enveloppe et rien n'est confirmé.

## Conséquences

- **Positives** : la signature de l'usager peut être portée par un fournisseur qualifié, attestant l'intervenante
  présente, sans compte ni courriel pour l'usager; aucune table d'état ni purge; le lien entre l'enveloppe et ce qui
  est confirmé est vérifiable (empreinte dans la référence externe, sceau sur la même empreinte); le domaine ignore
  VinaSign.
- **Négatives et limites** :
  - une enveloppe ouverte dont l'annulation échoue (réseau coupé, onglet fermé) reste chez VinaSign jusqu'à son
    expiration; rien n'est consigné côté Télésoin;
  - l'empreinte est recalculée : une confirmation modifiée entre l'ouverture et l'envoi est refusée, il faut rouvrir
    une session;
  - les webhooks de VinaSign ne servent pas à la signature sur place (l'état est relu à la confirmation);
  - **application mobile non couverte** : la signature sur place s'y fait encore par tracé (ADR-0103);
  - les images `vinasign-serveur` et `vinasign-icp` doivent être construites depuis la branche
    `correctifs-telesoin` de VinaSign (`VINASIGN_RACINE=…/VinaSign-correctifs-telesoin sh
    outils/vinasign/preparer-images.sh`); depuis VS-ADR-015, ces images exigent que le harnais Testcontainers
    (`BacASableVinaSign`) déclare la racine de l'ICP du bac à sable comme ancre d'horodatage
    (`VINASIGN_HORODATAGE_ANCRES`) — sans quoi tout scellement répond 500 et les essais de contrat échouent : le
    harnais et les images s'intègrent ensemble. D'autres étiquettes se choisissent par `-Dvinasign.image` et
    `-Dvinasign.image-icp`;
  - ⛔ externes : le niveau d'attestation retenu par l'organisme (D-04), l'enregistrement de Télésoin chez VinaSign en
    production (origine, portées, clé) et la fusion de la branche `correctifs-telesoin` par l'équipe de VinaSign.
- **Preuves** : `SignatureSurPlaceTest`, `SignataireSurPlaceTest` (domaine); `SignatureSurPlaceApplicationTest` et
  BDD `signer-sur-place.feature` (cas `US-606-signature-de-l-usager-sur-place.md`); `SignaturesSurPlaceParLeFournisseurTest`,
  `SignatureSurPlaceControllerTest`, contrat `ContratDuServiceDeSignaturePersonnelle` rejoué contre le simulateur et
  contre le vrai VinaSign (`SignaturePersonnelleVinaSignContratTest`, Testcontainers); `ConfigurationSignatureElectroniqueTest`,
  `ServicesRendusSurPostgresTest`; Karma `fenetre-de-signature-sur-place.spec.ts`, `occurrence-a-rendre.spec.ts`,
  `preuves-de-confirmation.spec.ts`; e2e `signature-sur-place-vinasign.spec.ts` (axe-core, mise en page de 360 à
  1 680 px).
