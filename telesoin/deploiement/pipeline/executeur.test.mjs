import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { ExecuteurDeProcessus, ExecuteurDeSimulation, citer, enLigne } from './executeur.mjs';

// Contrat du port, rejoué contre chaque adaptateur (LSP) : rend toujours { code, sortie, erreur }, chaînes comprises.
const ADAPTATEURS = {
  processus: () => new ExecuteurDeProcessus(),
  simulation: () => new ExecuteurDeSimulation({ ecrire: () => {} }),
};

for (const [nom, fabriquer] of Object.entries(ADAPTATEURS)) {
  describe(`contrat de l'exécuteur — ${nom}`, () => {
    it('rend un code numérique et deux chaînes', () => {
      const resultat = fabriquer().executer(['true']);
      assert.equal(typeof resultat.code, 'number');
      assert.equal(typeof resultat.sortie, 'string');
      assert.equal(typeof resultat.erreur, 'string');
      assert.equal(resultat.code, 0);
    });

    it('accepte une entrée standard sans la refuser', () => {
      assert.equal(fabriquer().executer(['cat'], { entree: 'x' }).code, 0);
    });
  });
}

describe('ExecuteurDeProcessus', () => {
  it('passe argv sans shell : un argument piégé reste un argument', () => {
    const { sortie } = new ExecuteurDeProcessus().executer(['printf', '%s', '$(echo piege); rm -rf /']);
    assert.equal(sortie, '$(echo piege); rm -rf /');
  });

  it('transmet l\'entrée standard et rend la sortie et le code', () => {
    const executeur = new ExecuteurDeProcessus();
    assert.equal(executeur.executer(['cat'], { entree: 'secret' }).sortie, 'secret');
    const echec = executeur.executer(['sh', '-c', 'echo non >&2; exit 3']);
    assert.deepEqual([echec.code, echec.erreur], [3, 'non\n']);
  });

  it('rend 127 quand le programme est introuvable', () => {
    const { code, erreur } = new ExecuteurDeProcessus().executer(['programme-qui-n-existe-pas-telesoin']);
    assert.equal(code, 127);
    assert.match(erreur, /ENOENT/);
  });

  it('rend 1 quand le processus est tué (statut nul) et des chaînes vides sans sortie', () => {
    const lancer = () => ({ status: null, stdout: null, stderr: null });
    assert.deepEqual(new ExecuteurDeProcessus({ lancer }).executer(['x']), { code: 1, sortie: '', erreur: '' });
  });
});

describe('ExecuteurDeSimulation', () => {
  it('affiche la commande sans l\'exécuter, et jamais l\'entrée standard', () => {
    const lignes = [];
    const executeur = new ExecuteurDeSimulation({ ecrire: (l) => lignes.push(l) });
    executeur.executer(['az', 'keyvault', 'secret', 'set', '--name', 'n'], { entree: 'mot-de-passe-tres-secret' });
    executeur.executer(['az', 'ad', 'app', 'create', '--display-name', 'telesoin livraison']);
    assert.deepEqual(lignes, [
      '[simulation] az keyvault secret set --name n   # entrée standard fournie, non affichée',
      "[simulation] az ad app create --display-name 'telesoin livraison'",
    ]);
    assert.ok(!lignes.join('').includes('mot-de-passe-tres-secret'));
    assert.equal(executeur.commandes.length, 2);
  });

  it('écrit par défaut sur la sortie standard', () => {
    assert.doesNotThrow(() => new ExecuteurDeSimulation().executer(['true']));
  });
});

describe('citer', () => {
  it('laisse les arguments simples et cite les autres, apostrophes comprises', () => {
    assert.equal(citer('--scope=/subscriptions/x'), '--scope=/subscriptions/x');
    assert.equal(citer("l'été"), "'l'\\''été'");
    assert.equal(enLigne(['a', 'b c']), "a 'b c'");
  });
});
