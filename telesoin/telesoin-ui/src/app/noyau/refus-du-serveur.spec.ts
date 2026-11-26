import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { AnnonceDuRefus, PhraseAvecRefus } from './annonce-du-refus';
import { RefusDuServeur } from './refus-du-serveur';

@Component({ imports: [AnnonceDuRefus], template: '<p [tsRefusDuServeur]="texte()">{{ texte() }}</p>' })
class Essai {
  readonly texte = signal<string | null>('Le mandat est terminé.');
}

@Component({ imports: [PhraseAvecRefus], template: '<p><ts-phrase-avec-refus [phrase]="phrase()" /></p>' })
class EssaiDePhrase {
  readonly phrase = signal('Publication refused: La transition est orpheline.');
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

  it('un refus rédigé par le serveur dans la langue demandée l’annonce; une langue inconnue vaut le français (ADR-0121)', () => {
    const refus = TestBed.inject(RefusDuServeur);
    const essai = TestBed.createComponent(Essai);
    refus.recevoir('Le mandat est terminé.', 'en');
    essai.detectChanges();

    expect(essai.nativeElement.querySelector('p').lang).toBe('en');
    expect(refus.estEnFrancais('Le mandat est terminé.')).toBeFalse();
    refus.recevoir('Refus.', 'de');
    expect(refus.langueDe('Refus.')).toBe('fr');
  });

  it('une phrase traduite qui cite un refus l’annonce dans sa langue, le reste dans celle de l’écran (ADR-0121)', () => {
    const refus = TestBed.inject(RefusDuServeur);
    refus.recevoir('La transition est orpheline.');
    refus.recevoir('orpheline');
    const essai = TestBed.createComponent(EssaiDePhrase);
    essai.detectChanges();
    const morceaux = Array.from(essai.nativeElement.querySelectorAll('span') as NodeListOf<HTMLElement>);

    expect(morceaux.map((morceau) => [morceau.textContent, morceau.getAttribute('lang')])).toEqual([
      ['Publication refused: ', null],
      ['La transition est orpheline.', 'fr'],
    ]);
    expect(refus.morceaux('Rien à citer.')).toEqual([{ texte: 'Rien à citer.', langue: null }]);
    expect(refus.morceaux('orpheline')).toEqual([{ texte: 'orpheline', langue: 'fr' }]);
  });
});
