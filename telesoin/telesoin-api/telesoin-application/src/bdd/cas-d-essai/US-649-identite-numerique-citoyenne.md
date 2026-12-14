# Cas d'essai — US-649 : identité numérique gouvernementale (SQIN) en option (application)

- **Exigence** : Devis 18.1 (une personne, un sujet), 18.2 (fédération par établissement et par public), 18.4 (le
  niveau de garantie attesté tient lieu de second facteur), 18.12 (fournisseurs d'identité externes); ADR-0264, qui
  complète ADR-0244; étude [`compte-de-l-usager.md`](../../../../../../docs/XX977349-261102/analyse/compte-de-l-usager.md).
- **Objets essayés** : `ActiverParIdentiteNumerique.commencer` / `achever`, puis
  `SeConnecterParIdentiteNumerique.commencer` / `achever`, sur doubles en mémoire (`PortailDeLUsagerDEssai`,
  `IdentiteNumeriqueEnMemoire`, dont le fournisseur citoyen simulé atteste un `sub` et un niveau `acr`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/identite/identite-numerique.feature`.
- **Principe** : l'identité numérique ne crée jamais de compte à la volée. L'usager ou le proche invité prouve son
  invitation (jeton, code de remise, date de naissance), passe chez le fournisseur citoyen, et c'est au retour seulement
  que l'émetteur et le sujet (`iss` + `sub`) sont liés au compte. Les connexions suivantes ne désignent que ce compte.
- **Échelle d'essai** : `loa1 < loa2 < loa3`, minimum `loa2` à la Capitale-Nationale.
- **Bout en bout** : `IdentiteNumeriqueSurKeycloakTest` (royaume Keycloak « citoyen » simulé, PostgreSQL réel);
  l'écran, par `e2e/scenarios/identite-numerique.spec.ts` (IN-01 à IN-04).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rita est invitée au portail; la Capitale-Nationale offre l'identité numérique | Rita active avec une identité attestée `loa3` | Son compte est ouvert et lié à l'identité; l'invitation est consommée | Liaison `iss` + `sub` à l'activation |
| CE-02 | Le compte de Rita est lié (CE-01) | Rita se connecte avec la même identité, attestée `loa2` | Session d'usager ouverte, sans second facteur | La garantie tient lieu de second facteur |
| CE-03 | Aucun compte n'est lié à l'identité `sub-inconnu` | Elle se connecte | Refus « identité non liée »; aucun compte ouvert | Jamais à la volée |
| CE-04 | Rita est invitée | Elle active avec une identité attestée `loa1` | Refus « garantie insuffisante »; aucune liaison; l'invitation reste active | Minimum exigé pour lier |
| CE-05 | Le compte de Rita est lié; elle n'a aucun second facteur | Elle se connecte avec une identité attestée `loa1` | Refus « garantie insuffisante » | Sans garantie ni second facteur, le mot de passe reste |
| CE-06 | L'identité `sub-rita` ouvre déjà un autre compte de l'établissement | Rita active avec elle | Refus « déjà liée »; l'invitation reste active | Une identité, un compte par établissement |
| CE-07 | L'établissement n'offre pas l'identité numérique (désactivée) | Rita choisit d'activer avec elle | Refus « non offerte »; l'invitation reste active | Désactivée par défaut, offerte par établissement |
