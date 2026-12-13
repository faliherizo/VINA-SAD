// Essais du VINA Annuaire simulé (US-629) : node --test serveur.test.mjs
import assert from 'node:assert/strict';
import { createHash, createPrivateKey, createPublicKey, randomUUID, sign, verify, X509Certificate } from 'node:crypto';
import { mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, before, describe, it } from 'node:test';

import { genererCertificat } from './generer-certificat.mjs';
import { creerServeur, empreintes } from './serveur.mjs';

const A = '5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d';
const B = '6b0c1d2e-3f4a-4b5c-9d6e-8f9a0b1c2d3e';
const AUTRE = '99999999-9999-4999-8999-999999999999';
const RETOUR = 'http://localhost:4310/api/session/federation/retour';
const SECRET = 'secret-d-essai';
const GROUPE = 'a1a1a1a1-0000-4000-8000-000000000001';

const b64url = (t) => Buffer.from(t).toString('base64url');
const defi = (v) => b64url(createHash('sha256').update(v, 'ascii').digest());
const decoder = (jwt) => JSON.parse(Buffer.from(jwt.split('.')[1], 'base64url').toString('utf8'));

let dossier;
let serveur;
let origine;
let certificats;
let etranger;

before(async () => {
  dossier = mkdtempSync(join(tmpdir(), 'entra-simule-'));
  certificats = genererCertificat(join(dossier, 'client'));
  etranger = genererCertificat(join(dossier, 'etranger'));
  const configuration = {
    dossier,
    locataires: [
      {
        tid: A, nom: 'A',
        utilisateurs: [
          { oid: 'o-1', preferred_username: 'inf.tremblay', name: 'Julie Tremblay', groups: [GROUPE], amr: ['pwd', 'mfa'] },
          { oid: 'o-2', preferred_username: 'inf.ailleurs', name: 'Ailleurs', groups: [], autreLocataire: AUTRE },
          { oid: 'o-3', preferred_username: 'inf.inactive', name: 'Inactive', desactive: true },
        ],
        clients: [
          { client_id: 'telesoin', redirect_uris: [RETOUR], certificat: certificats.certificat, groupMembershipClaims: true },
          { client_id: 'telesoin-secret', redirect_uris: [RETOUR], secret: SECRET },
        ],
      },
      { tid: B, nom: 'B', utilisateurs: [{ oid: 'o-1', preferred_username: 'inf.tremblay', name: 'Autre' }],
        clients: [{ client_id: 'telesoin-secret', redirect_uris: [RETOUR], secret: SECRET }] },
    ],
  };
  serveur = creerServeur({ configuration });
  await new Promise((ok) => serveur.listen(0, '127.0.0.1', ok));
  origine = `http://127.0.0.1:${serveur.address().port}`;
});

after(() => {
  serveur.close();
  rmSync(dossier, { recursive: true, force: true });
});

function parametres(client, verificateur, ajouts = {}) {
  return new URLSearchParams({ client_id: client, redirect_uri: RETOUR, response_type: 'code', scope: 'openid',
    state: 'etat-'.padEnd(40, 'x'), nonce: 'nonce-'.padEnd(40, 'y'), code_challenge: defi(verificateur),
    code_challenge_method: 'S256', ...ajouts });
}

/** Le navigateur et la personne : la page, puis le choix du compte; rend l'adresse de retour. */
async function autoriser({ tid = A, client = 'telesoin', oid = 'o-1', verificateur = 'v'.repeat(50), ajouts = {} } = {}) {
  const p = parametres(client, verificateur, ajouts);
  const page = await fetch(`${origine}/${tid}/oauth2/v2.0/authorize?${p}`);
  assert.equal(page.status, 200);
  p.set('compte', oid);
  const reponse = await fetch(`${origine}/${tid}/oauth2/v2.0/authorize`, { method: 'POST', redirect: 'manual',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: p });
  assert.equal(reponse.status, 302);
  return new URL(reponse.headers.get('location'));
}

function assertion(client, { cle = certificats.cle, cert = certificats.certificat, aud, jti = randomUUID(), exp, entete = {} } = {}) {
  const maintenant = Math.floor(Date.now() / 1000);
  const { x5tS256 } = empreintes(readFileSync(cert, 'utf8'));
  const e = { alg: 'RS256', typ: 'JWT', 'x5t#S256': x5tS256, ...entete };
  const r = { iss: client, sub: client, aud: aud ?? `${origine}/${A}/oauth2/v2.0/token`, jti, iat: maintenant,
    nbf: maintenant, exp: exp ?? maintenant + 300 };
  const signe = `${b64url(JSON.stringify(e))}.${b64url(JSON.stringify(r))}`;
  return `${signe}.${b64url(sign('RSA-SHA256', Buffer.from(signe), createPrivateKey(readFileSync(cle, 'utf8'))))}`;
}

async function jeton(corps, tid = A) {
  const reponse = await fetch(`${origine}/${tid}/oauth2/v2.0/token`, { method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams(corps) });
  return { statut: reponse.status, corps: await reponse.json() };
}

async function codePourCertificat(oid = 'o-1') {
  return (await autoriser({ oid })).searchParams.get('code');
}

function echangeParCertificat(code, options = {}) {
  return { grant_type: 'authorization_code', code, redirect_uri: RETOUR, client_id: 'telesoin',
    code_verifier: 'v'.repeat(50), client_assertion_type: 'urn:ietf:params:oauth:client-assertion-type:jwt-bearer',
    client_assertion: assertion('telesoin', options) };
}

describe('découverte et clefs', () => {
  it('publie l’émetteur v2.0 du locataire et ses points', async () => {
    const d = await (await fetch(`${origine}/${A}/v2.0/.well-known/openid-configuration`)).json();
    assert.equal(d.issuer, `${origine}/${A}/v2.0`);
    assert.equal(d.token_endpoint, `${origine}/${A}/oauth2/v2.0/token`);
    assert.equal(d.jwks_uri, `${origine}/${A}/discovery/v2.0/keys`);
    assert.deepEqual(d.code_challenge_methods_supported, ['S256']);
    assert.ok(d.token_endpoint_auth_methods_supported.includes('private_key_jwt'));
  });

  it('publie une clef RSA identifiée', async () => {
    const { keys } = await (await fetch(`${origine}/${A}/discovery/v2.0/keys`)).json();
    assert.equal(keys.length, 1);
    assert.equal(keys[0].kty, 'RSA');
    assert.ok(keys[0].kid);
    assert.equal(keys[0].d, undefined);
  });

  it('refuse un locataire inconnu', async () => {
    assert.equal((await fetch(`${origine}/inconnu/v2.0/.well-known/openid-configuration`)).status, 404);
  });
});

describe('autorisation', () => {
  it('montre une page accessible qui se dit simulateur, en français ou en anglais', async () => {
    const p = parametres('telesoin', 'v'.repeat(50));
    const fr = await (await fetch(`${origine}/${A}/oauth2/v2.0/authorize?${p}`)).text();
    assert.match(fr, /<html lang="fr">/);
    assert.match(fr, /Ce n’est pas Microsoft Entra ID/);
    assert.match(fr, /<label for="compte-0">Julie Tremblay \(inf\.tremblay\)<\/label>/);
    const en = await (await fetch(`${origine}/${A}/oauth2/v2.0/authorize?${p}`, { headers: { 'Accept-Language': 'en-CA' } })).text();
    assert.match(en, /<html lang="en">/);
    assert.match(en, /This is not Microsoft Entra ID/);
  });

  it('refuse une adresse de retour non inscrite, sans rediriger', async () => {
    const p = parametres('telesoin', 'v'.repeat(50), { redirect_uri: 'https://ailleurs.exemple/retour' });
    const r = await fetch(`${origine}/${A}/oauth2/v2.0/authorize?${p}`, { redirect: 'manual' });
    assert.equal(r.status, 400);
    assert.equal(r.headers.get('location'), null);
  });

  it('exige PKCE S256', async () => {
    const p = parametres('telesoin', 'v'.repeat(50), { code_challenge_method: 'plain' });
    const r = await fetch(`${origine}/${A}/oauth2/v2.0/authorize?${p}`, { redirect: 'manual' });
    assert.equal(r.status, 302);
    assert.equal(new URL(r.headers.get('location')).searchParams.get('error'), 'invalid_request');
  });

  it('refuse un compte désactivé', async () => {
    const retour = await autoriser({ oid: 'o-3' });
    assert.equal(retour.searchParams.get('error'), 'access_denied');
  });

  it('rend le code et l’état à l’adresse de retour', async () => {
    const retour = await autoriser();
    assert.equal(`${retour.origin}${retour.pathname}`, RETOUR);
    assert.ok(retour.searchParams.get('code'));
    assert.equal(retour.searchParams.get('state'), 'etat-'.padEnd(40, 'x'));
  });
});

describe('échange du code', () => {
  it('par secret : jeton v2.0 avec tid et oid, sans groups si le client ne les demande pas', async () => {
    const code = (await autoriser({ client: 'telesoin-secret' })).searchParams.get('code');
    const { statut, corps } = await jeton({ grant_type: 'authorization_code', code, redirect_uri: RETOUR,
      client_id: 'telesoin-secret', client_secret: SECRET, code_verifier: 'v'.repeat(50) });
    assert.equal(statut, 200);
    const r = decoder(corps.id_token);
    assert.equal(r.ver, '2.0');
    assert.equal(r.iss, `${origine}/${A}/v2.0`);
    assert.equal(r.aud, 'telesoin-secret');
    assert.equal(r.tid, A);
    assert.equal(r.oid, 'o-1');
    assert.equal(r.groups, undefined);
    assert.equal(r.azp, undefined);
    assert.equal(r.nonce, 'nonce-'.padEnd(40, 'y'));
  });

  it('signe le jeton d’une clef publiée', async () => {
    const code = (await autoriser({ client: 'telesoin-secret' })).searchParams.get('code');
    const { corps } = await jeton({ grant_type: 'authorization_code', code, redirect_uri: RETOUR,
      client_id: 'telesoin-secret', client_secret: SECRET, code_verifier: 'v'.repeat(50) });
    const [e, r, s] = corps.id_token.split('.');
    const { keys } = await (await fetch(`${origine}/${A}/discovery/v2.0/keys`)).json();
    assert.equal(JSON.parse(Buffer.from(e, 'base64url')).kid, keys[0].kid);
    const cle = createPublicKey({ key: keys[0], format: 'jwk' });
    assert.ok(verify('RSA-SHA256', Buffer.from(`${e}.${r}`), cle, Buffer.from(s, 'base64url')));
  });

  it('sub est propre à l’application, oid ne l’est pas', async () => {
    const parSecret = decoder((await jeton({ grant_type: 'authorization_code',
      code: (await autoriser({ client: 'telesoin-secret' })).searchParams.get('code'), redirect_uri: RETOUR,
      client_id: 'telesoin-secret', client_secret: SECRET, code_verifier: 'v'.repeat(50) })).corps.id_token);
    const parCertificat = decoder((await jeton(echangeParCertificat(await codePourCertificat()))).corps.id_token);
    assert.notEqual(parSecret.sub, parCertificat.sub);
    assert.equal(parSecret.oid, parCertificat.oid);
  });

  it('refuse un secret erroné', async () => {
    const code = (await autoriser({ client: 'telesoin-secret' })).searchParams.get('code');
    const { statut, corps } = await jeton({ grant_type: 'authorization_code', code, redirect_uri: RETOUR,
      client_id: 'telesoin-secret', client_secret: 'faux', code_verifier: 'v'.repeat(50) });
    assert.equal(statut, 401);
    assert.equal(corps.error, 'invalid_client');
  });

  it('refuse un vérificateur PKCE faux, puis le code déjà consommé', async () => {
    const code = (await autoriser({ client: 'telesoin-secret' })).searchParams.get('code');
    const corps = { grant_type: 'authorization_code', code, redirect_uri: RETOUR, client_id: 'telesoin-secret',
      client_secret: SECRET, code_verifier: 'w'.repeat(50) };
    assert.equal((await jeton(corps)).corps.error, 'invalid_grant');
    assert.equal((await jeton({ ...corps, code_verifier: 'v'.repeat(50) })).corps.error, 'invalid_grant');
  });

  it('par certificat (private_key_jwt) : accepté, avec les groupes', async () => {
    const { statut, corps } = await jeton(echangeParCertificat(await codePourCertificat()));
    assert.equal(statut, 200, JSON.stringify(corps));
    const r = decoder(corps.id_token);
    assert.deepEqual(r.groups, [GROUPE]);
    assert.deepEqual(r.amr, ['pwd', 'mfa']);
    assert.equal(r.tid, A);
  });

  it('par certificat : x5t (SHA-1) accepté aussi', async () => {
    const { x5t } = empreintes(readFileSync(certificats.certificat, 'utf8'));
    const { statut } = await jeton(echangeParCertificat(await codePourCertificat(), { entete: { 'x5t#S256': undefined, x5t } }));
    assert.equal(statut, 200);
  });

  it('refuse une assertion signée d’une autre clé (même empreinte annoncée)', async () => {
    const { statut, corps } = await jeton(echangeParCertificat(await codePourCertificat(), { cle: etranger.cle }));
    assert.equal(statut, 401);
    assert.match(corps.error_description, /signature/);
  });

  it('refuse un certificat non inscrit', async () => {
    const { corps } = await jeton(echangeParCertificat(await codePourCertificat(), { cle: etranger.cle, cert: etranger.certificat }));
    assert.match(corps.error_description, /empreinte/);
  });

  it('refuse une audience erronée', async () => {
    const { corps } = await jeton(echangeParCertificat(await codePourCertificat(), { aud: `${origine}/${B}/oauth2/v2.0/token` }));
    assert.match(corps.error_description, /audience/);
  });

  it('refuse une assertion expirée', async () => {
    const { corps } = await jeton(echangeParCertificat(await codePourCertificat(), { exp: Math.floor(Date.now() / 1000) - 600 }));
    assert.match(corps.error_description, /expirée/);
  });

  it('refuse une assertion rejouée (jti)', async () => {
    const jti = randomUUID();
    assert.equal((await jeton(echangeParCertificat(await codePourCertificat(), { jti }))).statut, 200);
    const { statut, corps } = await jeton(echangeParCertificat(await codePourCertificat(), { jti }));
    assert.equal(statut, 401);
    assert.match(corps.error_description, /rejouée/);
  });

  it('refuse le secret à un client qui s’authentifie par certificat', async () => {
    const { statut } = await jeton({ grant_type: 'authorization_code', code: await codePourCertificat(),
      redirect_uri: RETOUR, client_id: 'telesoin', client_secret: SECRET, code_verifier: 'v'.repeat(50) });
    assert.equal(statut, 401);
  });

  it('autreLocataire : le jeton porte un tid qui n’est pas celui de l’émetteur', async () => {
    const r = decoder((await jeton(echangeParCertificat(await codePourCertificat('o-2')))).corps.id_token);
    assert.equal(r.iss, `${origine}/${A}/v2.0`);
    assert.equal(r.tid, AUTRE);
  });

  it('un certificat d’essai se relit comme celui de Key Vault : clé puis certificat dans un même PEM', () => {
    const pem = readFileSync(certificats.regroupe, 'utf8');
    assert.match(pem, /BEGIN PRIVATE KEY[\s\S]*BEGIN CERTIFICATE/);
    assert.ok(new X509Certificate(pem.slice(pem.indexOf('-----BEGIN CERTIFICATE-----'))).subject.includes('telesoin-certificat'));
  });
});
