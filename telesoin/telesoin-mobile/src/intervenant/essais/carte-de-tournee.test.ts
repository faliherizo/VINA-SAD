import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  adresseDesGlyphes, adresseDuFondDeCarte, BORDURE_DES_VOIES, COULEUR_DES_NOMS, COULEUR_DES_VOIES, COULEUR_DU_FOND, COULEUR_DU_TRACE, decoderLaPolyligne,
  donneesDeLaCarte, etatDeLaCarte, jourLocal, POLICE_DES_NOMS, rapportDeContraste, styleDeLaCarte, TEXTE_DU_REPERE,
} from '../carte-de-tournee';
import { PaquetDeTournee, TrajetDeTournee } from '../contrats';
import { libelles, sansCarte } from '../libelles';
import { PAQUET } from './doublures';

/**
 * Carte de la tournée sur l'appareil (critère 6.4, ADR-0104) : ce qu'elle montre, et quand elle se retire en laissant
 * la liste. Cas d'essai : cas-d-essai-carte-de-tournee.md.
 */

// Départ (48.45, -68.52), un coin de rue (48.40, -68.60), la visite (48.43, -68.54), retour au départ.
const PAR_LES_RUES = 'o{ufH~xeaLnwH~rNozD_vJ_|B_|B';

const TRAJET: TrajetDeTournee = {
  jour: '2026-11-20',
  departLatitude: 48.45,
  departLongitude: -68.52,
  arrets: [
    { occurrence: 'occ-2', rang: 2, latitude: 48.44, longitude: -68.51 },
    { occurrence: 'occ-1', rang: 1, latitude: 48.43, longitude: -68.54 },
  ],
  trace: PAR_LES_RUES,
};

const AVEC_TRAJET: PaquetDeTournee = { ...PAQUET, trajet: TRAJET };
const EN_LIGNE = { aujourdHui: '2026-11-20', enLigne: true, archive: 'https://telesoin.exemple/tuiles/rimouski.pmtiles' };

describe('Carte de la tournée — quand elle se montre', () => {
  it('CE-01 : en ligne, avec un fond et la route du jour, la carte montre le tracé et les visites numérotées', () => {
    const etat = etatDeLaCarte({ paquet: AVEC_TRAJET, ...EN_LIGNE });

    assert.equal(etat.montree, true);
    assert.ok(etat.montree);
    assert.equal(etat.archive, EN_LIGNE.archive);
    assert.deepEqual(etat.donnees.reperes.map((repere) => [repere.rang, repere.occurrence]), [[1, 'occ-1'], [2, 'occ-2']]);
  });

  it('CE-02 : hors ligne, la carte se retire et dit que la liste demeure', () => {
    const etat = etatDeLaCarte({ paquet: AVEC_TRAJET, ...EN_LIGNE, enLigne: false });

    assert.deepEqual(etat, { montree: false, raison: 'hors-ligne' });
    assert.match(sansCarte('hors-ligne'), /Hors ligne.*liste des visites.*reste complète/);
  });

  it('CE-03 : sans route du jour, sans fond configuré ou avec la route d’un autre jour, elle le dit', () => {
    assert.deepEqual(etatDeLaCarte({ paquet: PAQUET, ...EN_LIGNE }), { montree: false, raison: 'sans-trajet' });
    assert.deepEqual(etatDeLaCarte({ paquet: { ...PAQUET, trajet: null }, ...EN_LIGNE }),
      { montree: false, raison: 'sans-trajet' });
    assert.deepEqual(etatDeLaCarte({ paquet: { ...PAQUET, trajet: { ...TRAJET, arrets: [] } }, ...EN_LIGNE }),
      { montree: false, raison: 'sans-trajet' });
    assert.deepEqual(etatDeLaCarte({ paquet: AVEC_TRAJET, ...EN_LIGNE, archive: null }),
      { montree: false, raison: 'sans-fond' });
    assert.deepEqual(etatDeLaCarte({ paquet: AVEC_TRAJET, ...EN_LIGNE, aujourdHui: '2026-11-21' }),
      { montree: false, raison: 'autre-jour' });
    for (const raison of ['sans-fond', 'sans-trajet', 'autre-jour', 'hors-ligne'] as const) {
      assert.match(sansCarte(raison), /liste des visites/, raison);
    }
  });
});

describe('Carte de la tournée — ce qu’elle montre', () => {
  it('CE-04 : le chemin planifié par les rues, et une emprise qui le contient avec chaque visite', () => {
    const donnees = donneesDeLaCarte(TRAJET, PAQUET.visites);

    assert.equal(donnees.surLeReseau, true);
    assert.deepEqual(donnees.ligne, [[-68.52, 48.45], [-68.6, 48.4], [-68.54, 48.43], [-68.52, 48.45]]);
    assert.deepEqual(donnees.depart, [-68.52, 48.45]);
    assert.deepEqual(donnees.emprise, [-68.6, 48.4, -68.51, 48.45]);
  });

  it('CE-05 : sans tracé lisible, les visites sont reliées en ligne droite dans l’ordre de la route', () => {
    for (const trace of [null, '', '_p~iF', '_p~iF~ps|U']) {
      const donnees = donneesDeLaCarte({ ...TRAJET, trace }, PAQUET.visites);
      assert.equal(donnees.surLeReseau, false, String(trace));
      assert.deepEqual(donnees.ligne, [[-68.52, 48.45], [-68.54, 48.43], [-68.51, 48.44], [-68.52, 48.45]]);
    }
  });

  it('CE-06 : chaque pastille se décrit par son rang, l’heure et le service de la visite, comme dans la liste', () => {
    const donnees = donneesDeLaCarte(TRAJET, PAQUET.visites);
    assert.deepEqual(donnees.reperes.map((repere) => repere.description),
      ['Visite 1, 09:00 — Soins infirmiers', 'Visite 2, 13:00 — Soins infirmiers']);
    const sansService = donneesDeLaCarte(TRAJET, PAQUET.visites.map((visite) => ({ ...visite, service: null })));
    assert.equal(sansService.reperes[0]!.description, 'Visite 1, 09:00');
    assert.equal(donneesDeLaCarte(TRAJET, []).reperes[0]!.description, 'Visite 1');
  });

  it('CE-07 : minimisation — la carte ne porte que des positions et des rangs, aucun nom ni renseignement de santé', () => {
    const texte = JSON.stringify(etatDeLaCarte({ paquet: AVEC_TRAJET, ...EN_LIGNE }));
    for (const dossier of PAQUET.dossiers) {
      assert.ok(!texte.includes(dossier.nom), 'nom');
      dossier.consignes.forEach((consigne) => assert.ok(!texte.includes(consigne), 'consigne'));
      dossier.plans.forEach((plan) => assert.ok(!texte.includes(plan), 'plan'));
      assert.ok(!texte.includes(dossier.adresse ?? '§'), 'adresse');
    }
  });
});

describe('Carte de la tournée — style et fond', () => {
  it('CE-08 : le style ne lit que l’archive configurée et ses glyphes — ni planche d’icônes, ni service tiers', () => {
    const donnees = donneesDeLaCarte(TRAJET, PAQUET.visites);
    const style = styleDeLaCarte(EN_LIGNE.archive, donnees);
    const texte = JSON.stringify(style);

    assert.deepEqual(style.sources['fond'], { type: 'vector', url: `pmtiles://${EN_LIGNE.archive}` });
    assert.ok(!('sprite' in style));
    const glyphes = adresseDesGlyphes(EN_LIGNE.archive);
    assert.equal(style.glyphs, glyphes);
    assert.ok(glyphes.endsWith('/glyphes/{fontstack}/{range}.pbf'));
    assert.equal(glyphes.slice(0, glyphes.indexOf('glyphes/')), EN_LIGNE.archive.slice(0, EN_LIGNE.archive.lastIndexOf('/') + 1));
    assert.deepEqual([...texte.matchAll(/https?:\/\/[^"]+/g)].map((trouve) => trouve[0]), [glyphes, EN_LIGNE.archive]);
    assert.deepEqual(style.layers.map((couche) => couche.id),
      ['fond', 'voies-bordure', 'voies', 'noms-des-voies', 'trace', 'depart']);
    const noms = style.layers.find((couche) => couche.id === 'noms-des-voies')!;
    assert.deepEqual(noms.layout?.['text-field'], ['get', 'nom']);
    assert.deepEqual(noms.layout?.['text-font'], [POLICE_DES_NOMS]);
    assert.equal(noms.layout?.['symbol-placement'], 'line');
    assert.deepEqual(noms.filter, ['has', 'nom']);
    assert.equal(style.layers.find((couche) => couche.id === 'trace')!.paint['line-dasharray'], undefined);
    const enLigneDroite = styleDeLaCarte(EN_LIGNE.archive, { ...donnees, surLeReseau: false });
    assert.deepEqual(enLigneDroite.layers.find((couche) => couche.id === 'trace')!.paint['line-dasharray'], [2, 1.5]);
  });

  it('CE-09 : le tracé contraste à 3:1 avec le fond et les voies; le chiffre des pastilles à 4,5:1 (WCAG 1.4.11, 1.4.3)', () => {
    for (const surface of [COULEUR_DU_FOND, COULEUR_DES_VOIES, BORDURE_DES_VOIES]) {
      assert.ok(rapportDeContraste(COULEUR_DU_TRACE, surface) >= 3, surface);
    }
    assert.ok(rapportDeContraste(TEXTE_DU_REPERE, COULEUR_DU_TRACE) >= 4.5);
    for (const surface of [COULEUR_DU_FOND, COULEUR_DES_VOIES, BORDURE_DES_VOIES]) {
      assert.ok(rapportDeContraste(COULEUR_DES_NOMS, surface) >= 4.5, `noms sur ${surface}`);
    }
    assert.ok(Math.abs(rapportDeContraste('#000000', '#ffffff') - 21) < 1e-6);
  });

  it('CE-10 : l’adresse du fond se règle par environnement; en clair, seulement vers le poste de développement', () => {
    assert.equal(adresseDuFondDeCarte(undefined, 'https://api.exemple'), null);
    assert.equal(adresseDuFondDeCarte('  ', 'https://api.exemple'), null);
    assert.equal(adresseDuFondDeCarte('/tuiles/rimouski.pmtiles', 'https://api.exemple'),
      'https://api.exemple/tuiles/rimouski.pmtiles');
    assert.equal(adresseDuFondDeCarte('tuiles/rimouski.pmtiles', 'https://api.exemple'),
      'https://api.exemple/tuiles/rimouski.pmtiles');
    assert.equal(adresseDuFondDeCarte('https://tuiles.exemple/r.pmtiles', 'http://localhost:8080'),
      'https://tuiles.exemple/r.pmtiles');
    assert.equal(adresseDuFondDeCarte('/tuiles/r.pmtiles', 'http://localhost:8080'), 'http://localhost:8080/tuiles/r.pmtiles');
    assert.equal(adresseDuFondDeCarte('http://10.0.2.2:8080/r.pmtiles', 'x'), 'http://10.0.2.2:8080/r.pmtiles');
    assert.equal(adresseDuFondDeCarte('http://tuiles.exemple/r.pmtiles', 'x'), null);
  });

  it('décode la polyligne de référence, et refuse ce qui est tronqué ou hors de l’alphabet', () => {
    assert.deepEqual(decoderLaPolyligne('_p~iF~ps|U_ulLnnqC_mqNvxq`@'),
      [[-120.2, 38.5], [-120.95, 40.7], [-126.453, 43.252]]);
    assert.deepEqual(decoderLaPolyligne(''), []);
    assert.equal(decoderLaPolyligne('_p~'), null);
    assert.equal(decoderLaPolyligne('ab cd'), null);
    assert.equal(decoderLaPolyligne('ab\u007fcd'), null);
  });

  it('date le jour local de l’appareil, mois et jour sur deux chiffres', () => {
    assert.equal(jourLocal(new Date(2026, 0, 5, 23, 59)), '2026-01-05');
    assert.equal(jourLocal(new Date(2026, 10, 20, 0, 1)), '2026-11-20');
  });

  it('nomme la carte et sa légende en toutes lettres', () => {
    assert.match(libelles.carteResume, /liste des visites/);
    assert.match(libelles.legendeParLesRues, /par les rues/);
    assert.match(libelles.legendeEnLigneDroite, /ligne droite/);
    assert.match(libelles.attribution, /OpenStreetMap.*ODbL/);
    assert.match(libelles.carteEchec, /reste complète/);
  });
});
