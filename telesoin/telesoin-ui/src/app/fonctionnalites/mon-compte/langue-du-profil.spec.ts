import { TestBed } from '@angular/core/testing';

import { LibellesDeLInterface } from '../../noyau/libelles';
import { LangueDuProfil } from './langue-du-profil';

/** La langue de l'interface, retenue au profil (critère 1.2, ADR-0120). */
describe('Langue du profil', () => {
  it('offre chaque langue, nommée et annoncée dans sa langue, la langue choisie cochée; un choix la change', () => {
    localStorage.removeItem('telesoin.langue');
    const choisirLaLangue = spyOn(TestBed.inject(LibellesDeLInterface), 'choisirLaLangue').and.resolveTo();
    const ecran = TestBed.createComponent(LangueDuProfil);
    ecran.detectChanges();
    const element: HTMLElement = ecran.nativeElement;

    expect(element.querySelector('legend')?.textContent?.trim()).toBe("Langue de l'interface");
    const choix = Array.from(element.querySelectorAll<HTMLInputElement>('input[type=radio]'));
    expect(choix.map((radio) => radio.value)).toEqual(['fr', 'en']);
    expect(choix.map((radio) => radio.checked)).toEqual([true, false]);
    expect(Array.from(element.querySelectorAll('label')).map((label) => [label.getAttribute('lang'), label.textContent?.trim()]))
      .toEqual([['fr', 'Français'], ['en', 'English']]);
    expect(choix[1].getAttribute('aria-describedby')).toBe('explication-langue');

    choix[1].click();
    expect(choisirLaLangue).toHaveBeenCalledOnceWith('en');
  });
});
