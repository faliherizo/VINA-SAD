# ADR-0158 — Identité fédérée stable : le couple `iss` + `sub` fait foi, l'UPN ne sert qu'au premier rattachement

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Complète** : ADR-0025 (limite « Correspondance d'identité ») — ne la remplace pas
- **Exigences** : devis XX977349, section 18 — 18.1, 18.2, 18.7, 18.12; FONC-T02 (aucune suppression)
- **Documentation** : `02_architecture/16_federation_oidc_entra_id.md`

## Contexte et problème

L'audit de l'intégration OIDC pour Entra ID (code de `lot-ecriture-et-objets`) a constaté :

- à **chaque** connexion, le compte était retrouvé par la revendication configurée — `preferred_username` par défaut,
  c'est-à-dire l'**UPN** d'Entra ID — comparée à l'identifiant de connexion (`SeConnecterParFederation.compteDe`);
- rien du fournisseur n'était conservé : ni `sub`, ni `oid`;
- un UPN (comme un courriel) se **renomme** et se **réattribue**. Le compte d'une personne partie, et son accès aux
  dossiers de santé, passait à quiconque recevait son ancien UPN dans le même locataire; un UPN renommé faisait au
  contraire perdre son compte à la même personne. Microsoft déconseille explicitement `preferred_username` et `email`
  pour autoriser;
- un émetteur multi-locataire (`…/common/v2.0`, `…/organizations/v2.0`) était accepté à la saisie et n'échouait qu'à
  la découverte, sans message clair.

Les autres vérifications demandées (nonce, état rejoué, émetteur v1/v2) sont correctes : nonce comparé, demande
consommée au retour, égalité exacte de l'émetteur entre configuration, découverte et `iss`.

## Facteurs de décision

1. Une identité **stable et non réattribuable**, quelle que soit la DSI (QR-29 : Entra ID, SAG ou autre).
2. Le premier rattachement doit rester **faisable par l'administration** de l'établissement, qui connaît l'UPN d'une
   personne, pas son `sub` ni son `oid`.
3. Aucune donnée d'identité de plus que nécessaire (18.2) : ni jeton, ni courriel, ni nom.
4. Aucune suppression (FONC-T02); cloisonnement par établissement (ADR-0090).

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. Liaison `iss` + `sub` établie à la première connexion, trouvée par l'UPN (retenue)** | Standard OIDC (§ 5.7 : seule paire garantie stable), portable sur tout fournisseur; l'administration continue d'ouvrir les comptes par UPN; renommage suivi, réattribution refusée | Le `sub` d'Entra est propre à l'inscription d'application : changer d'inscription impose de dissocier les liaisons |
| B. `tid` + `oid` (Entra seulement) | Le même d'une application à l'autre du locataire | Propre à Microsoft; `oid` doit être demandé et lu comme revendication supplémentaire; un autre fournisseur (SAG) n'en a pas |
| C. Configurer `oid` comme revendication de rattachement (déjà possible) | Aucun code | L'identifiant de connexion du compte devrait être un GUID, saisi par l'administration : impraticable, et sans lien avec la connexion par mot de passe d'urgence |
| D. Garder `preferred_username` | Simple | Prise de compte par réattribution d'UPN : refusé |
| E. Provisionnement SCIM portant `externalId` | Lien posé par la DSI | Hors périmètre (ADR-0025, QR-29); n'existe pas encore |

## Décision

Option A.

- **Domaine** : `SujetInstitutionnel(emetteur, sujet)` — comparé tel quel, casse comprise, ≤ 255 caractères;
  `IdentiteAttestee` porte désormais ce sujet en plus de la revendication de rattachement; `LiaisonInstitutionnelle`
  (établissement, sujet, compte, instant) et son port `DepotLiaisonsInstitutionnelles`. `ConfigurationDeFederation`
  refuse un émetteur dont le premier segment est `common`, `organizations` ou `consumers`.
- **Application** (`SeConnecterParFederation.compteDe`) : si le sujet est lié, le compte lié fait foi (et doit
  appartenir à l'établissement); sinon le compte est retrouvé par la revendication de rattachement, refusé si un
  **autre** sujet du même émetteur y est déjà lié (réattribution), puis lié — après les contrôles d'activation et de
  réauthentification, pour ne jamais lier un compte refusé. Refus indifférencié à l'écran, motif au journal.
- **Infrastructure** : `ValidationDuJetonDIdentite` exige `sub` (motif `SUJET_ABSENT`); `DepotLiaisonsInstitutionnellesJdbc`.
- **Persistance** : Liquibase **202** `liaison_institutionnelle` — index uniques partiels (un sujet → un compte, un compte
  → un sujet par émetteur, tant que la liaison est en vigueur); dissociation datée et signée (`retiree_par`,
  `retiree_le`), jamais d'effacement; table cloisonnée (`telesoin_cloisonner`).
- **Rôles** : inchangé et réaffirmé — aucune revendication de rôle ou de groupe n'est lue (ADR-0007).
- **Bac à sable** : Keycloak 26.8.2, deux royaumes à la forme d'Entra ID v2.0 (`bac-a-sable/keycloak-entra`), service
  `entra-simule` du compose du bac à sable.

## Conséquences

### Positives

- Un UPN renommé suit la même personne; un UPN ou un courriel réattribué n'ouvre plus le compte de l'ancien titulaire.
- Portable : `iss` + `sub` vaut pour Entra ID, Keycloak, SAG.
- Rien de plus n'est conservé que l'émetteur et le sujet (ni jeton, ni attribut).

### Négatives

- **Changement d'inscription d'application chez Entra** = nouveaux `sub` : les liaisons de l'établissement doivent être
  dissociées (procédure SQL du doc 16, § 9.4) — aucun écran ne le fait encore.
- Deux premières connexions simultanées du même sujet : la seconde échoue sur l'index unique (erreur serveur, aucune
  liaison en double).
- Le profil `dev` (H2) n'a pas les index uniques partiels (changeset `dbms:postgresql`); le code les respecte, l'essai
  sur PostgreSQL réel les éprouve.

## Vérification

- Domaine : `FederationDomaineTest` (`SujetEtLiaison`, `emetteurMultiLocataire`, `emetteurDUnLocataire`).
- Application : `SeConnecterParFederationTest.IdentiteStable` (première connexion, UPN renommé, UPN réattribué,
  liaison orpheline, compte refusé non lié, autre émetteur).
- Infrastructure : `FederationOidcTest.IdentiteStable`, `FederationOidcTest.Refuse.sujetAbsent`.
- Intégration : `FederationEntraSurKeycloakTest` (Keycloak + PostgreSQL réels, Testcontainers).
- e2e : `connexion-federee-keycloak.spec.ts` (`E2E_FEDERATION_KEYCLOAK=1`), `connexion-entra-reelle.spec.ts`
  (facultatif, `TELESOIN_ESSAI_ENTRA_*`).
