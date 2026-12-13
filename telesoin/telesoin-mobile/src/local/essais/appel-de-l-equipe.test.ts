import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { accuseDeLecture, appelQuiSonne, natureOuverteALUsager, peutRepondreIci } from '../appel-de-l-equipe';

const LOUISE = 'louise';
const appel = (identifiant: string, participants: readonly string[] = ['inf.roy']) =>
  ({ identifiant, libelleNature: 'Suivi', avecVideo: true, participants });

describe('Appel de l’équipe sur le téléphone (US-633)', () => {
  it('AE-01 : le plus récent des appels que l’on n’a ni rejoints ni refusés sonne', () => {
    const ouverts = [appel('a1'), appel('a2'), appel('a3', ['inf.roy', LOUISE])];
    assert.equal(appelQuiSonne(ouverts, LOUISE, new Set())?.identifiant, 'a2');
    assert.equal(appelQuiSonne(ouverts, LOUISE, new Set(['a2']))?.identifiant, 'a1');
    assert.equal(appelQuiSonne(ouverts, LOUISE, new Set(['a1', 'a2'])), null);
    assert.equal(appelQuiSonne([], LOUISE, new Set()), null);
  });

  it('AE-02 : on répond sur le web, et sur l’application installée qui embarque le module média natif (US-634)', () => {
    assert.equal(peutRepondreIci('web'), true);
    assert.equal(peutRepondreIci('android'), false);
    assert.equal(peutRepondreIci('ios'), false);
    assert.equal(peutRepondreIci('android', true), true);
    assert.equal(peutRepondreIci('ios', true), true);
    assert.equal(peutRepondreIci('ios', false), false);
  });

  it('AE-03 : l’accusé paraît sous les messages de son côté, jamais sous ceux de l’équipe', () => {
    assert.equal(accuseDeLecture({ roleAuteur: 'USAGER', lu: true }), 'Lu par votre équipe');
    assert.equal(accuseDeLecture({ roleAuteur: 'PROCHE_AIDANT', lu: false }), 'Envoyé — pas encore lu');
    assert.equal(accuseDeLecture({ roleAuteur: 'INTERVENANT', lu: false }), null);
    assert.equal(accuseDeLecture({ roleAuteur: 'PERSONNEL_MILIEU_VIE', lu: true }), null);
  });

  it('AE-04 : l’usager appelle sous la première nature active ouverte à l’usager, lue sur l’attribut', () => {
    const ouverte = { id: 'n-demande', active: true, attributs: { reserveeALEquipe: 'false' } };
    assert.equal(natureOuverteALUsager([
      { id: 'n-suivi', active: true, attributs: { reserveeALEquipe: 'true' } },
      { id: 'n-sans-attribut', active: true },
      { id: 'n-inactive', active: false, attributs: { reserveeALEquipe: 'false' } },
      ouverte,
    ]), 'n-demande');
    assert.equal(natureOuverteALUsager([{ id: 'n-suivi', active: true }]), null);
  });
});
