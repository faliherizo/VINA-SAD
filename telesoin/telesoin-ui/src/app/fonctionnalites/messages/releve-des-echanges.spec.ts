import { TestBed } from '@angular/core/testing';

import { ServiceEchangesSecurises } from '../echanges/service-echanges-securises';
import { ReleveDesEchanges } from './releve-des-echanges';

/** US-580 : le nombre de non-lus des échanges, relevé en fond pour l'entrée « Messages » de la barre. */
describe('Relevé des échanges', () => {
  let discussions: jasmine.Spy;
  let releve: ReleveDesEchanges;

  const reponse = (nonLus: number) => ({ nonLus, discussions: [], peutCreerUnGroupe: false, peutEcrireADeux: false });

  beforeEach(() => {
    jasmine.clock().install();
    discussions = jasmine.createSpy('discussions').and.resolveTo(reponse(2));
    TestBed.configureTestingModule({ providers: [{ provide: ServiceEchangesSecurises, useValue: { discussions } }] });
    releve = TestBed.inject(ReleveDesEchanges);
  });

  afterEach(() => {
    releve.arreter();
    jasmine.clock().uninstall();
  });

  it('relève d’emblée, en fond, puis chaque minute; un second démarrage ne double rien', async () => {
    releve.demarrer();
    releve.demarrer();
    await Promise.resolve();
    await Promise.resolve();
    expect(discussions).toHaveBeenCalledOnceWith(true);
    expect(releve.nonLus()).toBe(2);

    discussions.and.resolveTo(reponse(5));
    jasmine.clock().tick(ReleveDesEchanges.PERIODE_MS);
    await Promise.resolve();
    await Promise.resolve();
    expect(discussions).toHaveBeenCalledTimes(2);
    expect(releve.nonLus()).toBe(5);
  });

  it('reste muet sur un refus et garde le dernier compte; l’arrêt remet le compte à zéro', async () => {
    releve.constater(4);
    discussions.and.rejectWith(new Error('refus'));
    releve.demarrer();
    await Promise.resolve();
    await Promise.resolve();
    expect(releve.nonLus()).toBe(4);

    releve.arreter();
    expect(releve.nonLus()).toBe(0);
    jasmine.clock().tick(ReleveDesEchanges.PERIODE_MS);
    expect(discussions).toHaveBeenCalledTimes(1);
  });
});
