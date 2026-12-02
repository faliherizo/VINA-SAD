import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CommandeDAbsence } from './service-horaires';
import { FormulaireDAbsence } from './formulaire-d-absence';

@Component({
  imports: [FormulaireDAbsence],
  template: `<ts-formulaire-d-absence [types]="types" prefixe="essai"
    (declaration)="declarations.push($event)" (abandon)="abandons.set(abandons() + 1)" />`,
})
class Hote {
  readonly types = [
    { id: 'maladie', code: 'MALADIE', libelle: 'Maladie', active: true },
    { id: 'formation', code: 'FORMATION', libelle: 'Formation', active: true },
  ];
  readonly declarations: CommandeDAbsence[] = [];
  readonly abandons = signal(0);
}

/** Déclarer une absence : type, journées entières ou heures précises, précision facultative (critère 5.1). */
describe('Formulaire d’absence', () => {
  let fixture: ComponentFixture<Hote>;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const champ = <T extends HTMLElement>(id: string): T => page().querySelector<T>(`#essai-${id}`)!;

  async function saisir(id: string, valeur: string): Promise<void> {
    const element = champ<HTMLInputElement | HTMLSelectElement>(id);
    element.value = valeur;
    element.dispatchEvent(new Event(element instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
    await fixture.whenStable();
  }

  async function soumettre(): Promise<void> {
    page().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    fixture.detectChanges();
    await fixture.whenStable();
  }

  beforeEach(async () => {
    fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('propose les types reçus, chaque champ avec son libellé préfixé', () => {
    expect([...champ<HTMLSelectElement>('type').options].map((option) => option.textContent))
      .toEqual(['— Choisissez —', 'Maladie', 'Formation']);
    expect(page().querySelector('label[for="essai-du"]')?.textContent).toBe('Du');
    expect(page().querySelector('form')?.getAttribute('aria-label')).toBe('Déclarer une absence');
    expect(champ('debut')).withContext('journées entières par défaut : pas d’heures').toBeNull();
  });

  it('en journées entières, va de minuit du premier jour au minuit suivant le dernier; « au » vide vaut « du »', async () => {
    await saisir('type', 'maladie');
    await saisir('du', '2026-12-01');
    await saisir('motif', '   ');
    await soumettre();
    expect(fixture.componentInstance.declarations).toEqual([
      { type: 'maladie', debut: '2026-12-01T00:00', fin: '2026-12-02T00:00', motif: null },
    ]);
  });

  it('en heures précises, garde les heures saisies et la précision', async () => {
    const caseJournee = page().querySelector<HTMLInputElement>('input[type="checkbox"]')!;
    caseJournee.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    await saisir('type', 'formation');
    await saisir('du', '2026-12-01');
    await saisir('au', '2026-12-03');
    await saisir('debut', '09:00');
    await saisir('fin', '12:00');
    await saisir('motif', ' Colloque ');
    await soumettre();
    expect(fixture.componentInstance.declarations).toEqual([
      { type: 'formation', debut: '2026-12-01T09:00', fin: '2026-12-03T12:00', motif: 'Colloque' },
    ]);
  });

  it('« Annuler » abandonne sans rien déclarer', () => {
    page().querySelector<HTMLButtonElement>('button[type="button"]')!.click();
    expect(fixture.componentInstance.abandons()).toBe(1);
    expect(fixture.componentInstance.declarations).toEqual([]);
  });
});
