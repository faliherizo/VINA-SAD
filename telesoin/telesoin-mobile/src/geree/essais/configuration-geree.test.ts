import assert from 'node:assert/strict';
import { mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { describe, it } from 'node:test';

import {
  AUCUNE_CONFIGURATION_GEREE,
  CLES_GEREES,
  EffacementSelectif,
  EtatGere,
  SourceDeConfigurationDEssai,
  SourceDeConfigurationGeree,
  etablissementPermis,
  interpreter,
  lireLaConfigurationGeree,
  racineEnVigueur,
  refusADire,
  refusDEtablissement,
  suivreLaConfigurationGeree,
} from '../configuration-geree';

/** Le plugin Android est du JavaScript lu par Expo à la construction : on l'éprouve tel quel. */
const plugin = require(join(__dirname, '..', '..', '..', 'plugins', 'configuration-geree.js'));

class MemoireDEssai {
  readonly valeurs = new Map<string, string>();
  async getItem(cle: string) {
    return this.valeurs.get(cle) ?? null;
  }
  async setItem(cle: string, valeur: string) {
    this.valeurs.set(cle, valeur);
  }
  async removeItem(cle: string) {
    this.valeurs.delete(cle);
  }
}

function effacementCompte(reussit = true) {
  const compte = { fois: 0 };
  const memoire = new MemoireDEssai();
  return { compte, memoire, effacement: new EffacementSelectif(memoire, async () => {
    compte.fois += 1;
    return reussit;
  }) };
}

describe('Configuration gérée par MDM (23.8, ADR-0129)', () => {
  it('lit des valeurs valides; l’adresse perd sa barre finale, l’ordre peut être un nombre', () => {
    assert.deepEqual(interpreter({ racineApi: ' https://api.cisss.example:8443/telesoin/ ', etablissement: 'CISSS-BSL',
      ordreDEffacement: 7, IntuneMAMUPN: 'jeanne@cisss.example' }), {
      racineApi: 'https://api.cisss.example:8443/telesoin', etablissement: 'CISSS-BSL', ordreDEffacement: '7',
      refus: [],
    });
  });

  it('absentes ou vides, les valeurs n’imposent rien', () => {
    assert.deepEqual(interpreter({}), AUCUNE_CONFIGURATION_GEREE);
    assert.deepEqual(interpreter({ racineApi: '', etablissement: '  ', ordreDEffacement: null }),
      AUCUNE_CONFIGURATION_GEREE);
  });

  it('écarte et dit chaque valeur invalide, sans rien en appliquer', () => {
    const lue = interpreter({ racineApi: 'http://api.cisss.example', etablissement: 'CISSS BSL; DROP',
      ordreDEffacement: 'ligne\nautre' });
    assert.deepEqual([lue.racineApi, lue.etablissement, lue.ordreDEffacement], [null, null, null]);
    assert.deepEqual(lue.refus.map((refus) => refus.cle), ['racineApi', 'etablissement', 'ordreDEffacement']);
    assert.deepEqual(refusADire(lue)[0],
      'Réglage de votre organisation écarté — racineApi : l’adresse de l’API doit commencer par https:// et ne '
      + 'désigner qu’un serveur');
    assert.deepEqual(interpreter({ racineApi: 'https://a.example?x=1' }).refus.map((refus) => refus.cle), ['racineApi']);
    assert.deepEqual(interpreter({ etablissement: 42, racineApi: true, ordreDEffacement: Number.NaN }).refus
      .map((refus) => refus.motif), ['une valeur texte est attendue', 'une valeur texte est attendue',
      'une valeur texte est attendue']);
    assert.equal(interpreter({ ordreDEffacement: 'x'.repeat(129) }).refus.length, 1);
  });

  it('la configuration gérée prime sur la locale; un autre établissement est refusé', () => {
    const geree = interpreter({ racineApi: 'https://api.cisss.example', etablissement: 'CISSS-BSL' });
    assert.equal(racineEnVigueur(geree, 'https://saisie.example'), 'https://api.cisss.example');
    assert.equal(racineEnVigueur(AUCUNE_CONFIGURATION_GEREE, 'https://saisie.example'), 'https://saisie.example');
    assert.equal(etablissementPermis(geree, 'cisss-bsl'), true);
    assert.equal(etablissementPermis(geree, 'CIUSSS-CN'), false);
    assert.equal(etablissementPermis(AUCUNE_CONFIGURATION_GEREE, 'CIUSSS-CN'), true);
    assert.equal(refusDEtablissement(geree),
      'Cet appareil est réservé à l’établissement « CISSS-BSL » : ce compte n’y est pas inscrit.');
    assert.equal(refusDEtablissement(AUCUNE_CONFIGURATION_GEREE).includes('«  »'), true);
  });

  it('une source qui échoue n’impose rien, et le dit', async () => {
    const enPanne: SourceDeConfigurationGeree = {
      lire: async () => {
        throw new Error('module absent');
      },
      ecouter: () => () => undefined,
    };
    assert.deepEqual(await lireLaConfigurationGeree(enPanne), { ...AUCUNE_CONFIGURATION_GEREE,
      refus: [{ cle: 'source', motif: 'la configuration de l’organisation n’a pas pu être lue' }] });
  });

  it('un ordre d’effacement nouveau efface une fois; le même ne réefface pas; un autre réefface', async () => {
    const { compte, memoire, effacement } = effacementCompte();
    assert.equal(await effacement.appliquer(null), 'aucun-ordre');
    assert.equal(await effacement.appliquer('2026-11-26-1'), 'efface');
    assert.equal(await effacement.appliquer('2026-11-26-1'), 'deja-applique');
    assert.equal(await effacement.appliquer('2026-11-26-2'), 'efface');
    assert.equal(compte.fois, 2);
    assert.equal(memoire.valeurs.get('telesoin.geree.dernierOrdre'), '2026-11-26-2');
  });

  it('un effacement incomplet n’est pas retenu : il sera repris', async () => {
    const { compte, memoire, effacement } = effacementCompte(false);
    assert.equal(await effacement.appliquer('A'), 'echec');
    assert.equal(await effacement.appliquer('A'), 'echec');
    assert.equal(compte.fois, 2);
    assert.equal(memoire.valeurs.size, 0);
  });

  it('suit la console : lecture au départ, effacement à l’ordre poussé, plus rien après l’arrêt', async () => {
    const source = new SourceDeConfigurationDEssai({ racineApi: 'https://api.cisss.example' });
    const { compte, effacement } = effacementCompte();
    const etats: EtatGere[] = [];
    const suivi = suivreLaConfigurationGeree(source, effacement, (etat) => etats.push(etat));
    await suivi.premiereLecture;
    assert.deepEqual(etats.map((etat) => etat.effacement), ['aucun-ordre']);
    assert.equal(etats[0]?.configuration.racineApi, 'https://api.cisss.example');

    source.pousser({ ordreDEffacement: 'X1' });
    source.pousser({ ordreDEffacement: 'X1' });
    await new Promise((fin) => setTimeout(fin, 0));
    await new Promise((fin) => setTimeout(fin, 0));
    assert.deepEqual(etats.map((etat) => etat.effacement), ['aucun-ordre', 'efface', 'deja-applique']);
    assert.equal(compte.fois, 1);

    suivi.arreter();
    source.pousser({ ordreDEffacement: 'X2' });
    await new Promise((fin) => setTimeout(fin, 0));
    assert.equal(etats.length, 3);
  });

  it('un effacement qui lève une erreur est dit en échec', async () => {
    const effacement = new EffacementSelectif(new MemoireDEssai(), async () => {
      throw new Error('trousseau verrouillé');
    });
    const etats: EtatGere[] = [];
    await suivreLaConfigurationGeree(new SourceDeConfigurationDEssai({ ordreDEffacement: 'Z' }), effacement,
      (etat) => etats.push(etat)).premiereLecture;
    assert.deepEqual(etats.map((etat) => etat.effacement), ['echec']);
  });
});

describe('Plugin Expo des restrictions Android (23.8, ADR-0129)', () => {
  it('déclare exactement les clés que l’application lit (contrat)', () => {
    assert.deepEqual(plugin.RESTRICTIONS.map((restriction: { cle: string }) => restriction.cle), [...CLES_GEREES]);
    const xml: string = plugin.xmlDesRestrictions();
    for (const cle of CLES_GEREES) {
      assert.match(xml, new RegExp(`android:key="${cle}"`));
    }
    assert.match(xml, /android:restrictionType="string"/);
  });

  it('renvoie titre et description à des chaînes de ressource, seules admises par aapt (ADR-0132)', () => {
    const xml: string = plugin.xmlDesRestrictions([{ cle: 'a', titre: 'x', description: 'd' }]);
    assert.match(xml, /android:title="@string\/restriction_a_titre"/);
    assert.match(xml, /android:description="@string\/restriction_a_description"/);
    assert.doesNotMatch(plugin.xmlDesRestrictions(), /android:(title|description)="[^@]/);
    const chaines: string = plugin.chainesDesRestrictions([{ cle: 'a', titre: `l'x < y & "z"`, description: 'd' }]);
    assert.match(chaines, /<string name="restriction_a_titre">l\\'x &lt; y &amp; \\"z\\"<\/string>/);
    assert.match(chaines, /<string name="restriction_a_description">d<\/string>/);
    for (const cle of CLES_GEREES) {
      assert.match(plugin.chainesDesRestrictions(), new RegExp(`name="restriction_${cle}_description"`));
    }
  });

  it('mentionne la ressource au manifeste et l’écrit dans le projet Android', async () => {
    const manifeste = { manifest: { $: {}, application: [{ $: { 'android:name': '.MainApplication' } }] } };
    const config = plugin({ name: 'VINA TÉLÉSOIN', slug: 'telesoin-mobile' });
    const apres = await config.mods.android.manifest({ ...config, modResults: manifeste, modRequest: {} });
    assert.deepEqual(apres.modResults.manifest.application[0]['meta-data'], [{ $: {
      'android:name': 'android.content.APP_RESTRICTIONS', 'android:resource': '@xml/app_restrictions' } }]);

    const racine = mkdtempSync(join(tmpdir(), 'restrictions-'));
    try {
      await config.mods.android.dangerous({ ...config, modRequest: { platformProjectRoot: racine } });
      const ecrit = readFileSync(join(racine, 'app', 'src', 'main', 'res', 'xml', 'app_restrictions.xml'), 'utf8');
      assert.equal(ecrit, plugin.xmlDesRestrictions());
      const chaines = readFileSync(join(racine, 'app', 'src', 'main', 'res', 'values', 'restrictions_gerees.xml'), 'utf8');
      assert.equal(chaines, plugin.chainesDesRestrictions());
    } finally {
      rmSync(racine, { recursive: true, force: true });
    }
  });
});
