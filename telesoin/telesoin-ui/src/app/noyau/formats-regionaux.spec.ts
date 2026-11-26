import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { urlApi } from './configuration';
import { DateRegionale, NombreRegional, regionDe, regionDuDocument } from './formats-regionaux';
import { LibellesDeLInterface } from './libelles';

@Component({
  selector: 'ts-essai-formats',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, NombreRegional],
  template: `<span class="date">{{ le | date: 'longDate' : 'UTC' }}</span><span class="nombre">{{ 1234.5 | number: '1.1-1' }}</span>`,
})
class EssaiFormats {
  protected readonly le = '2026-11-25T12:00:00Z';
}

/** Dates et nombres au format de la langue servie (critère 1.2, ADR-0121). */
describe('Formats régionaux', () => {
  afterEach(() => {
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  it('suivent la langue servie, sans recharger : français canadien, puis anglais canadien', async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const ecran = TestBed.createComponent(EssaiFormats);
    ecran.detectChanges();
    const element: HTMLElement = ecran.nativeElement;
    expect(element.querySelector('.date')?.textContent).toBe('25 novembre 2026');
    expect(element.querySelector('.nombre')?.textContent?.replace(/\s/g, ' ')).toBe('1 234,5');

    const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
    TestBed.inject(HttpTestingController).expectOne(urlApi('/api/interface/libelles')).flush({});
    await choix;
    ecran.detectChanges();

    expect(element.querySelector('.date')?.textContent).toBe('November 25, 2026');
    expect(element.querySelector('.nombre')?.textContent).toBe('1,234.5');
    expect(regionDuDocument()).toBe('en-CA');
  });

  it('une région explicite l’emporte; une valeur absente ne rend rien', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const date = TestBed.runInInjectionContext(() => new DateRegionale());
    const nombre = TestBed.runInInjectionContext(() => new NombreRegional());

    expect(date.transform('2026-11-25T12:00:00Z', 'longDate', 'UTC', 'en-CA')).toBe('November 25, 2026');
    expect(date.transform(null)).toBeNull();
    expect(nombre.transform(2.5, '1.1-1', 'en-CA')).toBe('2.5');
    expect(nombre.transform(undefined)).toBeNull();
    expect(regionDe('fr')).toBe('fr-CA');
    document.documentElement.lang = 'fr';
    expect(regionDuDocument()).toBe('fr-CA');
  });
});
