# VINA Annuaire simulé — à la forme d'Entra ID v2.0 (US-629, ADR-0249)

> **Ceci est un simulateur de VINA IT Solution. Ce n'est pas Microsoft Entra ID**, il n'en reprend ni la marque ni
> l'apparence, et aucun compte réel n'y figure. Il reproduit seulement ce que Télésoin attend d'un locataire Entra ID,
> pour que les essais de bout en bout tournent sans le locataire de l'organisme. L'essai contre un vrai locataire reste
> une étape de recette (`e2e/scenarios/connexion-entra-reelle.spec.ts`).

Serveur Node sans dépendance (`node:http`, `node:crypto`), un émetteur par locataire :

| Point | Adresse |
|---|---|
| Découverte | `/{tid}/v2.0/.well-known/openid-configuration` — émetteur `http://hôte:port/{tid}/v2.0` |
| Autorisation | `/{tid}/oauth2/v2.0/authorize` — page accessible (fr/en, WCAG 2.2 AA, cibles de 44 px) où l'on choisit un compte fictif; PKCE S256, `state` et `nonce` exigés; adresse de retour exacte |
| Jeton | `/{tid}/oauth2/v2.0/token` — code d'autorisation + PKCE; client par `client_secret_post` **ou** `private_key_jwt` (RFC 7523 : RS256 vérifiée contre le certificat inscrit, `x5t#S256` ou `x5t`, `iss` = `sub` = `client_id`, `aud` = point de jeton, `exp`, `jti` à usage unique) |
| Clefs | `/{tid}/discovery/v2.0/keys` — JWKS, `kid` |

Jeton d'identité : `ver` = `2.0`, `iss`, `aud`, `sub` (propre à l'application, comme sous Entra ID), `oid`, `tid`,
`preferred_username`, `name`, `nonce`, `iat`, `nbf`, `exp`, `auth_time`, `amr`, et `groups` si le client est inscrit
avec `groupMembershipClaims`. Pas d'`azp`.

Cas d'essai prévus par `config.exemple.json` (locataire A) : `inf.tremblay`, `inf.cote`, `dr.gagnon` (comptes Télésoin
de démonstration), `stagiaire` (présent dans l'annuaire, sans compte Télésoin : refusé), `inf.ailleurs` (marqué
`autreLocataire` : son jeton porte un `tid` différent de celui de l'émetteur, ce que la vérification explicite du `tid`
doit refuser). Le locataire B a un autre `inf.tremblay` (même UPN, autre personne). Un compte `desactive: true` est
refusé par la page (`access_denied`).

## Démarrer

```bash
cd telesoin/bac-a-sable/entra-simule
node generer-certificat.mjs            # certificats/client.pem : clé privée + certificat d'essai (jamais versionnés)
node serveur.mjs --port 8282 --config config.exemple.json
# ou : cd .. && docker compose up -d annuaire-vina-entra
```

La création du certificat passe par `openssl` : `node:crypto` sait lire un certificat X.509 (`X509Certificate`) mais
pas en fabriquer. `client.pem` a la forme du secret PEM d'un certificat Azure Key Vault (politique
`application/x-pem-file`) : la clé privée, puis le certificat.

Variables : `ENTRA_SIMULE_CLE` (fichier PEM de la clé de signature des jetons; sinon une clé RSA est tirée au démarrage),
`ENTRA_SIMULE_ADRESSE` (adresse publique, si elle diffère de l'en-tête `Host`).

## Déclarer le fournisseur dans Télésoin

L'API tourne sur le poste : l'émetteur doit être le même pour le navigateur et pour elle.

```bash
TELESOIN_FEDERATION_RETOUR=http://localhost:4310/api/session/federation/retour \
TELESOIN_OIDC_ENTRA_SIMULE_CERT="$(cat telesoin/bac-a-sable/entra-simule/certificats/client.pem)" \
TELESOIN_OIDC_ENTRA_SIMULE_SECRET=bac-a-sable-secret-annuaire-vina-non-confidentiel \
  java -jar telesoin-bootstrap/target/telesoin-bootstrap-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
```

Écran Exploitation › Établissement › Identités (ou `PUT /api/exploitation/etablissements/{code}/federation`) :

| Champ | Par certificat (recommandé) | Par secret |
|---|---|---|
| Émetteur | `http://localhost:8282/5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d/v2.0` (ou « Préremplir pour Entra ID » avec ce Tenant ID, puis remplacer l'hôte) | idem |
| Locataire (`tid`) | `5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d` | idem |
| Identifiant du client | `telesoin` | `telesoin-secret` |
| Méthode | `CERTIFICAT` | `SECRET_PARTAGE` |
| Référence | `env:TELESOIN_OIDC_ENTRA_SIMULE_CERT` | `env:TELESOIN_OIDC_ENTRA_SIMULE_SECRET` |
| Revendication | `preferred_username` | `preferred_username` |
| Lire les groupes | oui, avec la référence d'approbation de l'organisme (critère 18.2) | non (le client ne les émet pas) |

Groupes fictifs : `a1a1a1a1-0000-4000-8000-000000000001` (SAD — Infirmières), `…-000000000002` (SAD — Médecins).

## Essais

```bash
node --test serveur.test.mjs
```

De bout en bout : `telesoin-ui/e2e/scenarios/connexion-entra-simule.spec.ts` (cas `connexion-entra-simule.cas.md`),
activé par `E2E_FEDERATION_ENTRA_SIMULE=1`.
