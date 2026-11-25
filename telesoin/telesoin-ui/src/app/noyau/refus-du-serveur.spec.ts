import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { AnnonceDuRefus, RefusDuServeur } from './refus-du-serveur';

@Component({ imports: [AnnonceDuRefus], template: '<p [tsRefusDuServeur]="texte()">{{ texte() }}</p>' })
class Essai {
  readonly texte = signal<string | null>('Le mandat est terminé.');
}

describe('Refus du serveur annoncés en français (WCAG 3.1.2)', () => {
  it('le texte reçu du serveur annonce le français; un message traduit n’annonce rien', () => {
    const refus = TestBed.inject(RefusDuServeur);
    const essai = TestBed.createComponent(Essai);
    const p = () => {
      essai.detectChanges();
      return essai.nativeElement.querySelector('p') as HTMLElement;
    };
    expect(p().hasAttribute('lang')).toBeFalse();
    refus.recevoir('Le mandat est terminé.');
    expect(p().lang).toBe('fr');
    essai.componentInstance.texte.set('The server refused the request.');
    expect(p().hasAttribute('lang')).toBeFalse();
    essai.componentInstance.texte.set(null);
    expect(p().hasAttribute('lang')).toBeFalse();
  });

  it('ignore un detail absent, vide ou déjà reçu, et ne garde que les derniers', () => {
    const refus = TestBed.inject(RefusDuServeur);
    for (const detail of [undefined, null, 3, '  ']) refus.recevoir(detail);
    expect(refus.estEnFrancais('  ')).toBeFalse();
    refus.recevoir('premier');
    refus.recevoir('premier');
    for (let rang = 0; rang < 50; rang++) refus.recevoir(`refus ${rang}`);
    expect(refus.estEnFrancais('premier')).toBeFalse();
    expect(refus.estEnFrancais('refus 49')).toBeTrue();
  });
});
