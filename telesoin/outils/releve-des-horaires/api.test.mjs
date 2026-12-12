// Essais des appels à la plateforme : node --test 'outils/releve-des-horaires/*.test.mjs'
import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { ErreurDAppel, attendreVraiment, avecReprises, clientDuReleve } from './api.mjs';

const CONFIG = { api: 'https://telesoin.exemple/api/externe/v1', jeton: 'https://idp.exemple/token',
  client: 'releve des horaires', secret: 's3cr:et', scope: 'telesoin.horaires.relever', essais: 3, delaiInitialMs: 100,
  delaiDeReponseSecondes: 5 };

const json = (corps, statut = 200) => new Response(JSON.stringify(corps), { status: statut,
  headers: { 'Content-Type': 'application/json' } });

/** Un double de fetch qui rejoue des réponses dans l'ordre et note chaque appel. */
function doublure(...reponses) {
  const appels = [];
  const fetch = async (adresse, options) => {
    appels.push({ adresse, options });
    const suivante = reponses.shift();
    if (suivante instanceof Error) throw suivante;
    return suivante();
  };
  return { fetch, appels };
}

const jeton = (valeur = 'j1', expire = 300) => () => json({ access_token: valeur, expires_in: expire });

describe('clientDuReleve', () => {
  it('obtient un jeton par client credentials, puis relève une page en JSON', async () => {
    const { fetch, appels } = doublure(jeton(), () => json({ format: 'telesoin.releve-des-horaires' }));
    const client = clientDuReleve(CONFIG, { fetch });

    const page = await client.pageJson({ page: 0, taille: 10 });

    assert.equal(page.format, 'telesoin.releve-des-horaires');
    assert.equal(appels[0].adresse, CONFIG.jeton);
    assert.equal(appels[0].options.method, 'POST');
    assert.equal(appels[0].options.body, 'grant_type=client_credentials&scope=telesoin.horaires.relever');
    assert.equal(Buffer.from(appels[0].options.headers.Authorization.slice(6), 'base64').toString(),
      'releve%20des%20horaires:s3cr%3Aet');
    assert.equal(appels[1].adresse, `${CONFIG.api}/releve/horaires?page=0&taille=10`);
    assert.equal(appels[1].options.headers.Authorization, 'Bearer j1');
    assert.equal(appels[1].options.headers.Accept, 'application/json');
    assert.ok(appels[1].options.signal instanceof AbortSignal);
  });

  it('garde le jeton tant qu\'il vaut, et le renouvelle 30 s avant son expiration', async () => {
    let instant = 0;
    const { fetch, appels } = doublure(jeton('j1', 90), () => new Response('a'), () => new Response('b'),
      jeton('j2', 90), () => new Response('c'));
    const client = clientDuReleve(CONFIG, { fetch, maintenant: () => instant });

    assert.equal(await client.pageCsv({ page: 0 }), 'a');
    instant = 59_000;
    assert.equal(await client.pageCsv({ page: 1 }), 'b');
    instant = 60_000;
    assert.equal(await client.pageCsv({ page: 2 }), 'c');

    assert.deepEqual(appels.map((a) => a.options.headers.Authorization ?? '').filter((h) => h.startsWith('Bearer')),
      ['Bearer j1', 'Bearer j1', 'Bearer j2']);
    assert.equal(appels[1].adresse, `${CONFIG.api}/releve/horaires.csv?page=0`);
    assert.equal(appels[1].options.headers.Accept, 'text/csv');
  });

  it('prend 60 s de validité quand le serveur de jetons n\'en dit rien', async () => {
    let instant = 0;
    const { fetch, appels } = doublure(() => json({ access_token: 'j1' }), () => new Response('a'),
      jeton('j2'), () => new Response('b'));
    const client = clientDuReleve(CONFIG, { fetch, maintenant: () => instant });
    await client.pageCsv({});
    instant = 30_000;
    await client.pageCsv({});
    assert.equal(appels.length, 4);
  });

  it('reprend une coupure réseau et un 503, en doublant le délai', async () => {
    const attentes = [];
    const journal = [];
    const { fetch } = doublure(jeton(), new TypeError('fetch failed'), () => new Response('indisponible', { status: 503 }),
      () => new Response('ok'));
    const client = clientDuReleve(CONFIG, { fetch, attendre: async (ms) => attentes.push(ms),
      journal: (...entree) => journal.push(entree) });

    assert.equal(await client.pageCsv({}), 'ok');
    assert.deepEqual(attentes, [100, 200]);
    assert.equal(journal[0][0], 'avertissement');
    assert.equal(journal[0][2].essai, 1);
    assert.match(journal[1][2].cause, /503 indisponible/);
  });

  it('abandonne après le dernier essai permis', async () => {
    const { fetch } = doublure(jeton(), () => new Response('', { status: 502 }), () => new Response('', { status: 502 }),
      () => new Response('', { status: 504 }));
    const client = clientDuReleve(CONFIG, { fetch, attendre: async () => {} });
    await assert.rejects(client.pageCsv({}), (e) => e instanceof ErreurDAppel && e.statut === 504 && e.reprenable);
  });

  it('ne reprend pas un refus : 403 sans le scope, 422 sur une fenêtre trop longue', async () => {
    for (const statut of [403, 422]) {
      const { fetch, appels } = doublure(jeton(), () => new Response('{"detail":"refusé"}', { status: statut }));
      const client = clientDuReleve(CONFIG, { fetch, attendre: async () => assert.fail('aucune reprise') });
      await assert.rejects(client.pageJson({}), (e) => e.statut === statut && !e.reprenable
        && e.message.includes('refusé'));
      assert.equal(appels.length, 2);
    }
  });

  it('renouvelle une fois un jeton refusé (401), mais ne reprend pas un secret refusé', async () => {
    const { fetch, appels } = doublure(jeton('j1'), () => new Response('', { status: 401 }), jeton('j2'),
      () => new Response('ok'));
    const client = clientDuReleve(CONFIG, { fetch, attendre: async () => {} });
    assert.equal(await client.pageCsv({}), 'ok');
    assert.equal(appels[3].options.headers.Authorization, 'Bearer j2');

    const refus = doublure(() => new Response('{"error":"unauthorized_client"}', { status: 401 }));
    const sansSecret = clientDuReleve(CONFIG, { fetch: refus.fetch, attendre: async () => assert.fail('aucune reprise') });
    await assert.rejects(sansSecret.pageCsv({}), (e) => e.statut === 401 && !e.reprenable);
  });

  it('refuse une réponse de jeton sans jeton', async () => {
    const { fetch } = doublure(() => json({ token_type: 'Bearer' }));
    await assert.rejects(clientDuReleve(CONFIG, { fetch }).pageJson({}), /aucun jeton/);
  });

  it('se sert par défaut du fetch et de l\'horloge de Node', () => {
    assert.equal(typeof clientDuReleve(CONFIG).pageJson, 'function');
  });
});

describe('avecReprises', () => {
  it('attend vraiment par défaut', async () => {
    const debut = Date.now();
    await attendreVraiment(20);
    assert.ok(Date.now() - debut >= 15);
  });

  it('rend le premier succès sans attendre', async () => {
    assert.equal(await avecReprises(async (essai) => essai, { essais: 3, delaiInitialMs: 1,
      attendre: () => assert.fail('aucune attente'), journal: () => {} }), 1);
  });

  it('propage aussitôt une erreur qui n\'est pas reprenable', async () => {
    await assert.rejects(avecReprises(async () => { throw new Error('bogue'); }, { essais: 3, delaiInitialMs: 1,
      attendre: () => assert.fail('aucune attente'), journal: () => {} }), /bogue/);
  });
});
