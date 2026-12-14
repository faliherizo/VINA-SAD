# Cas e2e — écrans de l'intégration Entra ID (US-629, ADR-0249)

- **Spécification** : `e2e/scenarios/entra-id-ecrans.spec.ts` (projet `chrome`), sur l'API simulée dans
  le navigateur (`e2e/librairie/api-simulee.ts`).
- **Données** : `e2e/donnees/entra-id-ecrans.json` — locataire, groupe et comptes **fictifs**, non confidentiels.
- **Exigences** : devis 18.1 (contrôle par l'organisme), 18.8 (rôles par groupes, moindre privilège), 18.12 (protocole
  reconnu, `private_key_jwt`, vérification de `tid`).
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA — axe-core dans chaque état; à 360, 390, 768, 1280 et 1680 px : aucun
  débordement, aucun recouvrement, cibles ≥ 24 px (écrans du personnel).
- **Parcours de connexion** : contre le simulateur Entra (jetons v2.0 `tid`, `oid`, `groups`), éprouvé côté serveur;
  l'essai contre un vrai locataire de l'organisme reste `connexion-entra-reelle.spec.ts` (⛔ dépendance externe).

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| EI-01 | Exploitation › Identités — SQ-CN; Tenant ID « contoso.onmicrosoft.com »; « Préremplir » | Alerte « … sous la forme d'un GUID … » reliée au champ (`aria-invalid`, `aria-describedby`); rien n'est prérempli; axe-core sans violation à chaque largeur |
| EI-02 | Déclarer libellé, émetteur d'un **autre** locataire, client, `env:OIDC_SQ_CN`, locataire attendu `6f0b…`; enregistrer; « Essayer la connexion » | « fourni au serveur »; résultat en `role=alert` : « Essai échoué », « Échec — Le locataire déclaré concorde avec l'émetteur »; chaque vérification dite en texte, non par la couleur |
| EI-03 | Tenant ID `6f0b…`; « Préremplir » | Émetteur `https://login.microsoftonline.com/6f0b…/v2.0`; méthode « Certificat (private_key_jwt) » cochée; le libellé déjà saisi est conservé |
| EI-04 | Référence `env:OIDC_SQ_CN_CERTIFICAT`, approbation, « Lire les groupes »; enregistrer; essayer | Alerte « À renouveler » (certificat au 2026-12-30); essai : « Échec — Certificat valable plus de 30 jours », « Réussite — Le locataire … » |
| EI-05 | Revenir au secret partagé `env:OIDC_SQ_CN`; enregistrer; essayer | Résultat en `role=status` : « Essai réussi », « Clés de signature publiées (2) » |
| EI-06 | Administration › Rôles, section « Groupes du fournisseur d'identités »; « Déclarer la correspondance » sans saisie | Alerte « Saisissez l'identifiant du groupe et choisissez un rôle. » |
| EI-07 | Groupe `9a8b…`, nom « SAD — Infirmières CN », rôle « Soins à domicile — infirmière »; déclarer | La correspondance apparaît au tableau paginé |
| EI-08 | « Confirmer le rôle … pour inf.tremblay », puis « Refuser le rôle … pour inf.cote » | Chaque proposition quitte la file; « Aucune proposition en attente. » |
| EI-09 | « Retirer la correspondance du groupe SAD — Infirmières CN vers … » | « Aucune correspondance déclarée. »; axe-core sans violation |
| EI-10 | Administration › Comptes; « Liaison Entra ID — inf.tremblay »; identifiant d'objet « julie.tremblay@sante.quebec »; « Préparer la liaison » | Alerte « … doit être un GUID … » près du champ (`aria-invalid`, `aria-describedby`), focus rendu au champ; axe-core sans violation à chaque largeur (ADR-0261) |
| EI-11 | Identifiant d'objet `2222…` (déjà lié à un autre compte); préparer | Refus du serveur affiché près du champ : « … ouvre déjà un autre compte de l'établissement … » |
| EI-12 | Identifiant d'objet `1111…`; préparer; puis « Révoquer la liaison préparée »; fermer | « Liaison en attente de la première connexion », oid et « Expire le »; révoquée, le formulaire revient; fermé, le focus revient au bouton du compte. Dans la liste, un compte dont la liaison attend porte l'étiquette « Liaison Entra ID en attente » |
