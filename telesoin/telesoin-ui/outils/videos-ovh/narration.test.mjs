/**
 * Cohérence de la narration synchronisée de la campagne OVH (ADR-0201) : node --test outils/videos-ovh/
 *
 * Chaque cas filmé dit ses phrases au moment de ses gestes (`dire('cle')`, e2e/ovh/librairie/narration.ts). Ce qui est
 * éprouvé ici, sans joindre le serveur : les phrases du fichier de données et les `dire` du cas se répondent une à
 * une, dans le même ordre — sinon la vidéo dirait autre chose que ce qu'elle montre —, et aucun cas filmé ne garde
 * une narration d'un seul tenant.
 */
import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { describe, it } from 'node:test';

const DOSSIER = join(process.cwd(), 'e2e/ovh');
/** Section d'accès : jamais filmée (campagne-ovh.md), sa narration n'est pas montée. */
const NON_FILMEES = new Set(['section-acces.spec.ts']);

/** Les cas d'un fichier d'essai : identifiant et corps, du `casOvh(` au suivant. */
export function casDuFichier(source) {
  const debuts = [...source.matchAll(/casOvh\(\s*\w+,\s*'(OVH-[^']+)'/g)];
  return debuts.map((debut, rang) => ({
    id: debut[1],
    corps: source.slice(debut.index, debuts[rang + 1]?.index ?? source.length),
  }));
}

/** Les clés dites par un corps de cas, dans l'ordre. */
export function clesDites(corps) {
  return [...corps.matchAll(/\bdire\(\s*'([^']+)'\s*\)/g)].map((appel) => appel[1]);
}

function fichiersFilmes() {
  return readdirSync(DOSSIER).filter((nom) => /^section-.*\.spec\.ts$/.test(nom) && !NON_FILMEES.has(nom));
}

function donneesDe(fichier) {
  const source = readFileSync(join(DOSSIER, fichier), 'utf8');
  // Les données du cas sont celles que le fichier importe sous le nom DONNEES, quel que soit l'ordre des imports.
  const json = /import\s+DONNEES\s+from\s+'\.\/(donnees\/[^']+\.json)'/.exec(source);
  assert.ok(json, `${fichier} : fichier de données introuvable`);
  return { source, donnees: JSON.parse(readFileSync(join(DOSSIER, json[1]), 'utf8')) };
}

describe('outils d’analyse', () => {
  it('découpe les cas et lit leurs phrases dans l’ordre', () => {
    const cas = casDuFichier("casOvh(D, 'OVH-1.1-1', async ({ dire }) => { await dire('a'); await dire( 'b' ); });\n"
      + "casOvh(D, 'OVH-1.1-2', async () => {});");
    assert.deepEqual(cas.map((un) => un.id), ['OVH-1.1-1', 'OVH-1.1-2']);
    assert.deepEqual(clesDites(cas[0].corps), ['a', 'b']);
    assert.deepEqual(clesDites(cas[1].corps), []);
  });
});

describe('narration synchronisée de la campagne OVH', () => {
  for (const fichier of fichiersFilmes()) {
    const { source, donnees } = donneesDe(fichier);
    for (const { id, corps } of casDuFichier(source)) {
      it(`${id} : ses phrases et ses gestes se répondent, dans l’ordre`, () => {
        const cas = donnees[id];
        assert.ok(cas, `${id} : aucune donnée`);
        assert.equal(cas.narration, undefined, `${id} : narration d'un seul tenant — la découper en étapes`);
        assert.ok(cas.etapes && Object.keys(cas.etapes).length > 0, `${id} : aucune étape`);
        assert.deepEqual(clesDites(corps), Object.keys(cas.etapes), `${id} : dire() et étapes diffèrent`);
      });
    }
  }
});
