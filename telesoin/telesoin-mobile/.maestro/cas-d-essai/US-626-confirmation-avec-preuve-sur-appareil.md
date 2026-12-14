# Cas d'essai — confirmation avec preuve sur l'appareil, signature sur place dans VinaSign (US-626)

- **Exigences** : Devis 7.6 (plusieurs mécanismes de confirmation du service selon les profils); demande du
  2026-11-25 (« l'écran mobile de confirmation avec preuve n'a pas été essayé sur un appareil »); demande du
  2026-12-11 (pavé de signature tactile, comme VinaSign).
- **Décisions** : ADR-0103, ADR-0118, ADR-0209, ADR-0262.
- **Parcours** : `.maestro/15-preuve-signature-tracee.yaml` à `.maestro/18-preuve-session-vinasign.yaml` (sous-parcours
  `ouvrir-les-preuves.yaml`, `ecrire-le-signataire.yaml`), joués par `outils/demontrer-sur-appareils.sh` après les
  écrans de l'intervenante, la doublure remise à zéro avant chacun (le service confirmé par l'un ne l'est plus pour le
  suivant). Après chaque parcours, le script lit ce que la doublure a reçu (`GET /__controle/etat`, `confirmations`).
- **Données** : `.maestro/donnees/demonstration.json` — `confirmation.occurrence` (trois mécanismes mobiles offerts,
  signature sur place retenue par l'établissement, origine = celle de la doublure), `confirmation.signataire`.
- **Simulateur de VinaSign** : la doublure sert `GET /integre/{jeton}` (adresse à usage unique), page qui signe ou
  refuse puis avise l'application par le pont de la vue native (`window.ReactNativeWebView.postMessage`), comme
  l'interface du signataire de VinaSign sur la branche `correctifs-telesoin`. Une confirmation nommant une enveloppe
  est refusée (422) tant que le simulateur ne la dit pas signée pour la même commande.
- **Non éprouvé ici** : le vrai VinaSign (contrat du port : `SignaturePersonnelleVinaSignContratTest`, en conteneurs);
  la vraie API (US-652 b, contre OVH); l'appareil physique.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| CP-M-01 | Fiche de la visite, « Réalisé », « Confirmer en ligne avec une preuve », « Signature de l’usager » | Nom écrit; deux traits au doigt dans la zone (ouverte en « Tracer »); « Confirmer maintenant » | « Signature tracée. »; « Service confirmé, avec sa preuve. »; la doublure reçoit une signature `USAGER`, tracé `M … L …` d'au moins 5 segments, sans enveloppe |
| CP-M-02 | Idem | Nom écrit; « Taper son nom (sans tracer) »; « Confirmer maintenant » | La zone disparaît, l'avis du nom tapé paraît; confirmé; la doublure reçoit une signature sans tracé |
| CP-M-03 | Position de l'émulateur réglée; « Confirmation géolocalisée sur place » | « Relever ma position » (permission accordée « pendant l'utilisation »); « Confirmer maintenant » | « Position relevée (incertitude … m) »; confirmé; la doublure reçoit latitude, longitude et incertitude (le vrai serveur n'en garde que le constat et la distance arrondie) |
| CP-M-04 | « Signature de l’usager », nom écrit, « Signer sur place dans une session VinaSign » | « Confirmer maintenant »; dans la session, « Refuser de signer »; « Fermer sans signer » | Avis de la session (ce qui part chez VinaSign); « Remettez l’appareil à Louise Tremblay »; « La personne a refusé de signer… »; « Signature sur place abandonnée : rien n’est confirmé. »; l'enveloppe est annulée, rien n'est confirmé |
| CP-M-05 | CP-M-04 | « Confirmer maintenant »; « Signer le récapitulatif » | Nouvelle session (adresse neuve); à l'avis « signé », la confirmation part d'elle-même avec l'enveloppe; « Service confirmé, avec sa preuve. »; la doublure reçoit **une** confirmation nommant l'enveloppe signée |
