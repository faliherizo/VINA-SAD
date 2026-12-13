import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChoixDeLaRemise } from './choix-de-la-remise';
import { DemandeDeRemise } from './service-portail-de-l-usager';

@Component({
  imports: [ChoixDeLaRemise],
  template: `<ts-choix-de-la-remise identifiant="essai" [enMainPropreSeulement]="proche()" [(remise)]="remise" />`,
})
class Hote {
  readonly proche = signal(false);
  remise: DemandeDeRemise = { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' };
}

/** US-644 (ADR-0244) : le choix des canaux suit la règle des deux canaux, sans aucune adresse saisie. */
describe('Choix de la remise de l’invitation', () => {
  let fixture: ComponentFixture<Hote>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const valeurs = (nom: string): string[] =>
    [...racine().querySelectorAll<HTMLInputElement>(`input[name="${nom}"]`)].map((radio) => radio.value);

  function choisir(nom: string, valeur: string): void {
    const radio = racine().querySelector<HTMLInputElement>(`input[name="${nom}"][value="${valeur}"]`)!;
    radio.checked = true;
    radio.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
  });

  it('à l’écran par défaut : le code suit le lien, ni langue ni second canal à choisir', () => {
    expect(valeurs('essai-lien')).toEqual(['EN_PERSONNE', 'LETTRE', 'COURRIEL', 'TEXTO']);
    expect(valeurs('essai-code')).toEqual([]);
    expect(racine().textContent).toContain('Le code de remise accompagne le lien');
    expect(racine().querySelector('input[type="email"], input[type="tel"]')).toBeNull();
  });

  it('un lien par courriel propose le code en personne, par lettre ou par texto, et la langue', () => {
    choisir('essai-lien', 'COURRIEL');

    expect(fixture.componentInstance.remise).toEqual({ canalDuLien: 'COURRIEL', canalDuCode: 'EN_PERSONNE',
      langue: 'fr-CA' });
    expect(valeurs('essai-code')).toEqual(['EN_PERSONNE', 'LETTRE', 'TEXTO']);
    expect(racine().querySelector('[lang="en-CA"]')?.textContent).toBe('English');

    choisir('essai-code', 'TEXTO');
    choisir('essai-langue', 'en-CA');
    expect(fixture.componentInstance.remise).toEqual({ canalDuLien: 'COURRIEL', canalDuCode: 'TEXTO', langue: 'en-CA' });
  });

  it('passer au lien par texto retire le code par texto; revenir à l’écran remet le code avec le lien', () => {
    choisir('essai-lien', 'COURRIEL');
    choisir('essai-code', 'LETTRE');
    choisir('essai-lien', 'TEXTO');
    expect(fixture.componentInstance.remise.canalDuCode).toBe('LETTRE');

    choisir('essai-code', 'EN_PERSONNE');
    choisir('essai-lien', 'COURRIEL');
    choisir('essai-code', 'TEXTO');
    choisir('essai-lien', 'TEXTO');
    expect(fixture.componentInstance.remise.canalDuCode).toBe('EN_PERSONNE');
    expect(valeurs('essai-code')).toEqual(['EN_PERSONNE', 'LETTRE']);

    choisir('essai-lien', 'LETTRE');
    expect(fixture.componentInstance.remise.canalDuCode).toBe('LETTRE');
  });

  it('pour un proche, seulement en main propre', () => {
    fixture.componentInstance.proche.set(true);
    fixture.detectChanges();

    expect(valeurs('essai-lien')).toEqual(['EN_PERSONNE', 'LETTRE']);
  });

  it('chaque groupe a sa légende et son aide liée', () => {
    choisir('essai-lien', 'COURRIEL');

    const groupes = [...racine().querySelectorAll('fieldset')];
    expect(groupes.length).toBe(3);
    expect(groupes.every((groupe) => groupe.querySelector('legend')?.textContent?.trim())).toBeTrue();
    expect(racine().querySelector('#essai-aide-code')?.textContent).toContain('ni par courriel');
    expect(racine().querySelector('#essai-aide-lien')?.textContent).toContain('déjà inscrites à la fiche');
  });
});
