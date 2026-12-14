# Cas e2e — identité numérique gouvernementale (SQIN) en option (US-649, ADR-0264)

- **Spécification** : `e2e/scenarios/identite-numerique.spec.ts` (projet `chrome`), sur l'API simulée dans le
  navigateur (`e2e/librairie/api-simulee.ts`).
- **Données** : `e2e/donnees/identite-numerique.json`. Fournisseur citoyen **simulé** (royaume Keycloak
  `telesoin-citoyen`, marque VINA), valeurs fictives. Ce n'est pas le service gouvernemental.
- **Exigences** : devis 18.1 (une identité, un compte par établissement), 18.2 (par établissement et par public,
  minimisation : `openid` seule), 18.4 (la garantie attestée tient lieu de second facteur), 18.12 (OIDC, PKCE S256).
- **Côté serveur** : la liaison `iss` + `sub` à l'activation, le refus « non liée », la garantie insuffisante et le
  refus « déjà liée » sont éprouvés contre un vrai Keycloak (`IdentiteNumeriqueSurKeycloakTest`), sur doubles
  (`identite-numerique.feature`, CE-01 à CE-07) et sur PostgreSQL et SQL Server (`IdentiteNumeriqueJpaSur*Test`).
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA, avec axe-core dans chaque état. Aux largeurs 360, 390, 768, 1280 et
  1680 px : aucun débordement, aucun recouvrement. Cibles : 44 px pour les écrans publics (connexion, activation),
  24 px pour l'écran du personnel (exploitation).

| Cas | Étapes | Attendu |
|---|---|---|
| IN-01 | Exploitation › Identités — SQ-CN : section « Identité numérique des usagers et des proches »; saisir libellé, émetteur, client, `env:TELESOIN_OIDC_DEMO_CITOYEN`, trois niveaux et le minimum `…:garantie:2`; cocher « Offrir… »; enregistrer | « Non configurée » au départ. Le `PUT` porte la référence du secret (jamais un secret), les niveaux et le minimum en liste, et `portees: []`. Ensuite : « Offerte aux usagers et aux proches — secret fourni au serveur ». Les libellés diffèrent de ceux du fournisseur du personnel. axe-core sans violation à chaque largeur |
| IN-02 | Connexion, l'établissement offrant l'identité numérique; « Se connecter avec Identité numérique (simulation VINA) » | Section « Usagers et proches » distincte de la connexion institutionnelle; bouton de 44 px; navigation de page entière vers l'adresse du fournisseur. axe-core sans violation à chaque largeur |
| IN-03 | Retour `/connexion?identite-numerique=non-liee`, puis `…=garantie-insuffisante` | Alerte « Aucun compte n'est lié… Activez d'abord votre compte… », puis « Le niveau de garantie… ne suffit pas… ». Le formulaire de mot de passe reste offert |
| IN-04 | Activation `/activation#jeton=…`, l'établissement l'offrant; choisir « Avec l'identité numérique »; code et date de naissance; « Activer avec l'identité numérique » | Les champs du mot de passe disparaissent. `POST /api/activation/identite-numerique` porte jeton, code et date, jamais de mot de passe, et rien dans l'adresse. Navigation vers le fournisseur. axe-core sans violation dans les deux voies |
| IN-05 | Retour `/activation?identite-numerique=activee`, puis `…=garantie-insuffisante`, puis `…=deja-liee` | Statut « Votre compte est ouvert et lié… »; puis alertes qui disent que rien n'a été activé ou modifié, avec « Ouvrez de nouveau le lien… »; « Aller à la connexion » mène à `/connexion` |
