import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { Palier } from './paliers.mjs';
import {
  TYPE_DE_PREDICAT, commandeDeLectureDesAttestations, commandeDeVerificationDeLEtiquette, deciderLaPromotion,
  lireLesAttestations, nombreDeSignataires, optionsDeVerificationCosign, predicatDePalier,
} from './promotion.mjs';
import { enveloppe, manifeste } from './essais/doublures.mjs';

const M = manifeste('1.2.3');
const reussi = (palier, version = '1.2.3') => ({ palier, version, resultat: 'reussi' });

function preuves(palier, { version, sauf } = {}) {
  return new Map(M.images.filter((i) => i.nom !== sauf).map((i) => [i.nom, [{ empreintes: [i.empreinte], predicat: reussi(palier, version) }]]));
}

describe('predicatDePalier', () => {
  it('décrit le palier franchi, la version, la cible et l\'exécution', () => {
    assert.deepEqual(predicatDePalier({ palier: Palier.depuis('dev'), version: '1.2.3', cible: 'ovh', execution: 'https://x/1', horodatage: 't' }),
      { palier: 'dev', version: '1.2.3', cible: 'ovh', resultat: 'reussi', execution: 'https://x/1', horodatage: 't' });
  });
});

describe('lireLesAttestations', () => {
  it('lit les enveloppes DSSE de cosign et ne garde que le prédicat des paliers', () => {
    const sortie = [
      enveloppe(reussi('dev'), [M.image('api').empreinte], TYPE_DE_PREDICAT),
      enveloppe({ autre: 1 }, [M.image('api').empreinte], 'https://cyclonedx.org/bom'),
      'pas du json',
      JSON.stringify({ payload: 'pas-du-base64-json' }),
      '',
    ].join('\n');
    assert.deepEqual(lireLesAttestations(sortie), [{ empreintes: [M.image('api').empreinte], predicat: reussi('dev') }]);
  });

  it('supporte une sortie vide, un énoncé sans sujet ni prédicat', () => {
    assert.deepEqual(lireLesAttestations(undefined), []);
    const nu = JSON.stringify({ payload: Buffer.from(JSON.stringify({ predicateType: TYPE_DE_PREDICAT, subject: [{}] })).toString('base64') });
    assert.deepEqual(lireLesAttestations(nu), [{ empreintes: ['sha256:'], predicat: {} }]);
    assert.deepEqual(lireLesAttestations(JSON.stringify({ payload: Buffer.from(JSON.stringify({ predicateType: TYPE_DE_PREDICAT })).toString('base64') }))[0].empreintes, []);
    assert.deepEqual(lireLesAttestations(JSON.stringify({})), []);
  });
});

describe('deciderLaPromotion', () => {
  it('admet dev depuis develop, sans preuve préalable', () => {
    const d = deciderLaPromotion({ palier: Palier.depuis('dev'), reference: 'refs/heads/develop', manifeste: M });
    assert.deepEqual(d, { admise: true, motifs: [] });
    assert.ok(Object.isFrozen(d) && Object.isFrozen(d.motifs));
  });

  it('admet preprod quand chaque image a franchi dev dans la même version', () => {
    const d = deciderLaPromotion({ palier: Palier.depuis('preprod'), reference: 'refs/heads/main', manifeste: M, attestationsParImage: preuves('dev') });
    assert.equal(d.admise, true);
  });

  it('refuse preprod pour une empreinte qui n\'a pas franchi dev, en nommant l\'image', () => {
    const d = deciderLaPromotion({ palier: Palier.depuis('preprod'), reference: 'refs/heads/main', manifeste: M, attestationsParImage: preuves('dev', { sauf: 'ui' }) });
    assert.equal(d.admise, false);
    assert.deepEqual(d.motifs, [`ui (${M.image('ui').empreinte}) n'a pas franchi le palier dev en version 1.2.3`]);
  });

  it('refuse une preuve d\'un autre palier, d\'une autre version, d\'une autre empreinte ou d\'un échec', () => {
    const palier = Palier.depuis('preprod');
    const essais = [
      preuves('preprod'),
      preuves('dev', { version: '1.2.2' }),
      new Map(M.images.map((i) => [i.nom, [{ empreintes: [`sha256:${'f'.repeat(64)}`], predicat: reussi('dev') }]])),
      new Map(M.images.map((i) => [i.nom, [{ empreintes: [i.empreinte], predicat: { ...reussi('dev'), resultat: 'echec' } }]])),
    ];
    for (const attestationsParImage of essais) {
      const d = deciderLaPromotion({ palier, reference: 'refs/heads/main', manifeste: M, attestationsParImage });
      assert.equal(d.motifs.length, 4);
    }
    assert.equal(deciderLaPromotion({ palier, reference: 'refs/heads/main', manifeste: M }).motifs.length, 4, 'sans aucune attestation');
  });

  it('refuse la production depuis une branche, ou sans étiquette signée', () => {
    const prod = Palier.depuis('prod');
    const depuisMain = deciderLaPromotion({ palier: prod, reference: 'refs/heads/main', manifeste: M, attestationsParImage: preuves('preprod'), etiquetteVerifiee: true });
    assert.deepEqual(depuisMain.motifs, ['la référence « refs/heads/main » ne peut pas être déployée au palier prod']);
    const nonSignee = deciderLaPromotion({ palier: prod, reference: 'refs/tags/v1.2.3', manifeste: M, attestationsParImage: preuves('preprod') });
    assert.deepEqual(nonSignee.motifs, ['le palier prod exige une étiquette de version signée par un signataire autorisé']);
  });

  it('admet la production : étiquette signée et preprod franchie', () => {
    const d = deciderLaPromotion({ palier: Palier.depuis('prod'), reference: 'refs/tags/v1.2.3', manifeste: M, attestationsParImage: preuves('preprod'), etiquetteVerifiee: true });
    assert.equal(d.admise, true);
  });

  it('refuse de sauter un palier : une preuve de dev ne suffit pas à la production', () => {
    const d = deciderLaPromotion({ palier: Palier.depuis('prod'), reference: 'refs/tags/v1.2.3', manifeste: M, attestationsParImage: preuves('dev'), etiquetteVerifiee: true });
    assert.equal(d.admise, false);
    assert.match(d.motifs[0], /n'a pas franchi le palier preprod/);
  });

  it('refuse une référence absente', () => {
    assert.match(deciderLaPromotion({ palier: Palier.depuis('dev'), manifeste: M }).motifs[0], /référence «  »/);
  });
});

describe('commandes cosign et git', () => {
  it('vérifie sans clé contre l\'identité du gabarit (GitHub) ou avec la clé du Key Vault (Azure DevOps)', () => {
    assert.deepEqual(optionsDeVerificationCosign({ identite: '^https://github.com/o/r/', emetteur: 'https://token.actions.githubusercontent.com' }),
      ['--certificate-identity-regexp', '^https://github.com/o/r/', '--certificate-oidc-issuer', 'https://token.actions.githubusercontent.com']);
    assert.deepEqual(optionsDeVerificationCosign({ cle: 'azurekms://kv.vault.azure.net/cle', identite: 'ignorée' }), ['--key', 'azurekms://kv.vault.azure.net/cle']);
    assert.throws(() => optionsDeVerificationCosign({ identite: 'seule' }), /TELESOIN_COSIGN_CLE/);
  });

  it('lit les attestations du seul type des paliers, par empreinte', () => {
    const argv = commandeDeLectureDesAttestations(M.image('api'), { cle: 'k' });
    assert.deepEqual(argv, ['cosign', 'verify-attestation', '--type', TYPE_DE_PREDICAT, '--key', 'k', M.image('api').reference]);
  });

  it('vérifie l\'étiquette par signature SSH contre la liste des signataires', () => {
    assert.deepEqual(commandeDeVerificationDeLEtiquette('v1.2.3', '/s'),
      ['git', '-c', 'gpg.format=ssh', '-c', 'gpg.ssh.allowedSignersFile=/s', 'verify-tag', 'v1.2.3']);
  });

  it('compte les signataires hors commentaires et lignes vides', () => {
    assert.equal(nombreDeSignataires('# commentaire\n\n  \nmoi@x namespaces="git" ssh-ed25519 AAAA\n'), 1);
    assert.equal(nombreDeSignataires(undefined), 0);
  });
});
