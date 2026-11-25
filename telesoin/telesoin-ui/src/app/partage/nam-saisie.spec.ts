import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';

import { MasqueNam, NamPipe } from './nam';

@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MasqueNam, NamPipe, ReactiveFormsModule],
  template: `
    <input id="lie" tsMasqueNam [formControl]="nam" />
    <input id="libre" tsMasqueNam />
    <output>{{ 'lavj50010111' | nam }}</output>
  `,
})
class Hote {
  readonly nam = new FormControl('');
}

/** Masque de saisie du NAM : quatre lettres puis huit chiffres, à la frappe comme au collage. */
describe('Masque de saisie du NAM', () => {
  let fixture: ComponentFixture<Hote>;

  beforeEach(() => {
    fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
  });

  function saisir(selecteur: string, valeur: string): string {
    const champ = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    return champ.value;
  }

  const CAS: readonly [string, string][] = [
    ['lavj-5001 0111', 'LAVJ50010111'],
    ['LAVJ50010111999', 'LAVJ50010111'],
    ['LAVJ5OO1', 'LAVJ51'],
    ['LAVJ50010111', 'LAVJ50010111'],
    ['la', 'LA'],
    ['', ''],
  ];
  for (const [saisie, attendu] of CAS) {
    it(`« ${saisie} » devient « ${attendu} », dans le champ et dans le formulaire`, () => {
      expect(saisir('#lie', saisie)).toBe(attendu);
      expect(fixture.componentInstance.nam.value).toBe(attendu);
    });
  }

  it('n’émet qu’un changement par frappe, déjà nettoyé', () => {
    const emis: (string | null)[] = [];
    fixture.componentInstance.nam.valueChanges.subscribe((valeur) => emis.push(valeur));
    saisir('#lie', 'lavj');
    expect(emis).toEqual(['LAVJ']);
    expect(fixture.componentInstance.nam.value).toBe('LAVJ');
  });

  it('masque aussi un champ sans formulaire', () => {
    expect(saisir('#libre', 'lavj 50')).toBe('LAVJ50');
  });

  it('le filtre présente le NAM par groupes de quatre', () => {
    expect((fixture.nativeElement as HTMLElement).querySelector('output')!.textContent).toBe('LAVJ-5001-0111');
  });
});
