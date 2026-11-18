import { TestBed } from '@angular/core/testing';

import { Horloge } from './horloge';

/**
 * L'horloge injectée : l'heure courante, et le jour civil que les écrans proposent par défaut.
 */
describe('Horloge', () => {
  let horloge: Horloge;

  beforeEach(() => {
    horloge = TestBed.inject(Horloge);
  });

  it('lit l’heure courante', () => {
    const avant = Date.parse(new Date().toISOString());
    const lue = horloge.maintenant().getTime();

    expect(lue).toBeGreaterThanOrEqual(avant);
    expect(lue - avant).toBeLessThan(5_000);
  });

  it('dérive « aujourd’hui » de son propre instant, au jour civil local', () => {
    // Fixer l'instant suffit à fixer le jour : c'est ce qui rend la limite du jour éprouvable.
    const fixe = new Date('2026-11-19T04:30:00Z');
    spyOn(horloge, 'maintenant').and.returnValue(fixe);

    expect(horloge.aujourdHui()).toBe(fixe.toLocaleDateString('en-CA'));
    expect(horloge.aujourdHui(-1)).toBe(
      new Date(fixe.getFullYear(), fixe.getMonth(), fixe.getDate() - 1).toLocaleDateString('en-CA'),
    );
  });
});
