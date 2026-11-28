import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { ACTIONS, deciderLeRetourArriere, motifsDEchec } from './retour-arriere.mjs';

const SAIN = { miseEnPlace: true, sante: true, verification: [], precedentExiste: true, retourAutomatique: false };

describe('deciderLeRetourArriere', () => {
  it('ne fait rien quand tout est vert', () => {
    assert.deepEqual(deciderLeRetourArriere(SAIN), { action: ACTIONS.AUCUNE, motifs: [] });
  });

  it('revient en arrière sur services malades, essai de fumée en échec ou mise en place ratée', () => {
    assert.deepEqual(deciderLeRetourArriere({ ...SAIN, sante: false }), { action: ACTIONS.RETOUR_ARRIERE, motifs: ['les services ne sont pas devenus sains'] });
    assert.deepEqual(deciderLeRetourArriere({ ...SAIN, verification: ['version servie « 1 »'] }).action, ACTIONS.RETOUR_ARRIERE);
    assert.deepEqual(deciderLeRetourArriere({ ...SAIN, miseEnPlace: false, sante: false }).motifs, ['la mise en place a échoué']);
  });

  it('n\'agit pas deux fois quand la mise en place a déjà rétabli la version précédente (helm --atomic)', () => {
    assert.equal(deciderLeRetourArriere({ ...SAIN, miseEnPlace: false, sante: false, retourAutomatique: true }).action, ACTIONS.DEJA_FAIT);
  });

  it('revient quand même en arrière si la mise en place a réussi mais la vérification échoue (helm --atomic ne voit pas l\'essai de fumée)', () => {
    assert.equal(deciderLeRetourArriere({ ...SAIN, verification: ['x'], retourAutomatique: true }).action, ACTIONS.RETOUR_ARRIERE);
  });

  it('dit l\'impossibilité au premier déploiement d\'un palier', () => {
    const decision = deciderLeRetourArriere({ ...SAIN, sante: false, precedentExiste: false });
    assert.equal(decision.action, ACTIONS.IMPOSSIBLE);
    assert.equal(decision.motifs.at(-1), 'premier déploiement du palier : aucune version précédente');
  });

  it('accepte une vérification absente', () => {
    assert.deepEqual(motifsDEchec({ miseEnPlace: true, sante: true }), []);
  });
});
