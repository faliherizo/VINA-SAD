import { TestBed } from '@angular/core/testing';

import { ThemeDeLInterface } from './theme-de-l-interface';

/** Le thème de l'interface, partagé par la barre et le panneau du compte (US-568). */
describe('Thème de l’interface', () => {
  afterEach(() => document.documentElement.removeAttribute('data-theme'));

  it('passe du système au clair, au sombre, puis revient au système, et le pose sur le document', () => {
    const theme = TestBed.inject(ThemeDeLInterface);
    expect(theme.theme()).toBe('systeme');

    theme.changer();
    expect(theme.theme()).toBe('clair');
    expect(document.documentElement.getAttribute('data-theme')).toBe('clair');

    theme.changer();
    expect(document.documentElement.getAttribute('data-theme')).toBe('sombre');

    theme.changer();
    expect(theme.theme()).toBe('systeme');
    expect(document.documentElement.hasAttribute('data-theme')).toBeFalse();
  });
});
