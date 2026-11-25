import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { coffreChiffre, HorlogeReglable, PAQUET } from '../../intervenant/essais/doublures';
import { VeilleDeRevocation, effacerLAppareil, estUneRevocation, etatDeSession } from '../etat-de-session';

const reponse = (status: number, code: string | null = null) => ({ ok: status < 300, status,
  headers: { get: (nom: string) => (nom === 'X-Telesoin-Session' ? code : null) } });

describe('État de la session et effacement (16.11, 23.9)', () => {
  it('distingue ouverte, échue, révoquée et inconnue', () => {
    assert.equal(etatDeSession(reponse(200)), 'ouverte');
    assert.equal(etatDeSession(reponse(401)), 'fermee');
    assert.equal(etatDeSession(reponse(401, 'inactivite')), 'fermee');
    assert.equal(etatDeSession(reponse(401, 'revocation')), 'revoquee');
    assert.equal(etatDeSession(reponse(503)), 'inconnue');
    assert.equal(etatDeSession(null), 'inconnue');
    assert.equal(estUneRevocation(reponse(403, 'revocation')), false);
  });

  it('dit la révocation une fois par session', () => {
    const veille = new VeilleDeRevocation();
    let dites = 0;
    veille.observer(reponse(401, 'revocation'));
    const arreter = veille.ecouter(() => { dites += 1; });
    veille.sessionOuverte();
    veille.observer(reponse(200));
    veille.observer(reponse(401, 'revocation'));
    veille.observer(reponse(401, 'revocation'));
    assert.equal(dites, 1);
    veille.sessionOuverte();
    veille.observer(reponse(401, 'revocation'));
    assert.equal(dites, 2);
    arreter();
    veille.sessionOuverte();
    veille.observer(reponse(401, 'revocation'));
    assert.equal(dites, 2);
  });

  it('efface chaque chose, même si l’une résiste', async () => {
    const { coffre, stockage, trousseau } = coffreChiffre(new HorlogeReglable(new Date('2026-11-20T12:00:00Z')));
    await coffre.ecrire('paquet', PAQUET, PAQUET.expireA);
    assert.equal(await effacerLAppareil([() => { throw new Error('résiste'); }, () => coffre.effacerTout()]), false);
    assert.equal(stockage.valeurs.size, 0);
    assert.equal(trousseau.cles.size, 0);
    assert.equal(await effacerLAppareil([() => coffre.effacerTout()]), true);
  });
});
