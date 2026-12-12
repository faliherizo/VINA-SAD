import { DOCUMENT } from '@angular/common';
import { TestBed } from '@angular/core/testing';

import { CANAL_DES_COMPTEURS, SignalDesCompteurs } from './signal-des-compteurs';

/** US-632 : l'invitation à relire les comptes de la barre, d'un onglet à l'autre et au retour sur l'onglet. */
describe('SignalDesCompteurs', () => {
  let signal: SignalDesCompteurs;
  let autre: BroadcastChannel;

  const attendre = () => new Promise((resolution) => setTimeout(resolution, 50));

  beforeEach(() => {
    TestBed.configureTestingModule({});
    signal = TestBed.inject(SignalDesCompteurs);
    autre = new BroadcastChannel(CANAL_DES_COMPTEURS);
  });

  afterEach(() => autre.close());

  it('part à zéro : rien n’invite encore à relire', () => {
    expect(signal.relances()).toBe(0);
  });

  it('un autre onglet qui lit invite celui-ci à relire', async () => {
    autre.postMessage('relire');
    await attendre();
    expect(signal.relances()).toBe(1);
  });

  it('signaler une lecture invite les autres onglets, sans s’inviter soi-même', async () => {
    const recus: unknown[] = [];
    autre.onmessage = (evenement) => recus.push(evenement.data);
    signal.signaler();
    await attendre();
    expect(recus).toEqual(['relire']);
    expect(signal.relances()).toBe(0);
  });

  it('le retour sur l’onglet invite à relire; le départ, non', () => {
    const document = TestBed.inject(DOCUMENT);
    const visibilite = spyOnProperty(document, 'visibilityState', 'get').and.returnValue('hidden');
    document.dispatchEvent(new Event('visibilitychange'));
    expect(signal.relances()).toBe(0);

    visibilite.and.returnValue('visible');
    document.dispatchEvent(new Event('visibilitychange'));
    expect(signal.relances()).toBe(1);
  });

  it('se tait à la destruction de l’application', async () => {
    TestBed.resetTestingModule();
    autre.postMessage('relire');
    await attendre();
    expect(signal.relances()).toBe(0);
  });
});
