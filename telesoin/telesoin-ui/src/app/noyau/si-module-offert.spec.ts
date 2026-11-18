import { HttpClient, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, inject, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from './configuration';
import { ModulesOfferts } from './modules-offerts';
import { SiModuleOffert } from './si-module-offert';

/** Une sous-partie qui, comme l'assistant ou les échanges, interroge son API dès sa création. */
@Component({
  selector: 'ts-sous-partie-essai',
  template: `<section aria-label="Sous-partie">Sous-partie</section>`,
})
class SousPartie {
  constructor() {
    inject(HttpClient).get(urlApi('/api/assistant/essai')).subscribe({ error: () => undefined });
  }
}

@Component({
  imports: [SiModuleOffert, SousPartie],
  template: `
    <p>Écran hôte</p>
    <ts-sous-partie-essai *tsSiModuleOffert="module()" />
  `,
})
class Hote {
  readonly module = signal('ia-assistance');
}

/**
 * Sous-parties d'écran d'un autre module (FONC-T06).
 *
 * <p>Ce qui compte : module offert, la sous-partie est là et son appel part; module éteint, elle
 * est absente et <strong>aucun</strong> appel ne part; offre inconnue, rien ne change; offre en
 * route, la sous-partie attend — sans quoi l'appel refusé partirait avant la réponse.
 */
describe('Sous-partie d’un autre module', () => {
  let fixture: ComponentFixture<Hote>;
  let http: HttpTestingController;
  const modules = urlApi('/api/navigation/modules');
  const appel = urlApi('/api/assistant/essai');

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Hote],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function sousPartie(): Element | null {
    return (fixture.nativeElement as HTMLElement).querySelector('section[aria-label="Sous-partie"]');
  }

  async function offrir(reponse: object | string, options?: { status: number; statusText: string }): Promise<void> {
    http.expectOne(modules).flush(reponse, options);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('attend l’offre sans rien créer ni appeler', () => {
    expect(sousPartie()).toBeNull();
    http.expectNone(appel);
    http.expectOne(modules);
  });

  it('module offert : la sous-partie est là, et son appel part', async () => {
    await offrir(['plateforme', 'ia-assistance']);

    expect(sousPartie()).not.toBeNull();
    http.expectOne(appel).flush({});
  });

  it('module éteint : la sous-partie est absente, et aucun appel ne part', async () => {
    await offrir(['plateforme']);

    expect(sousPartie()).toBeNull();
    http.expectNone(appel);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Écran hôte');
  });

  it('offre inconnue : la sous-partie s’affiche comme avant', async () => {
    await offrir('panne', { status: 503, statusText: 'Indisponible' });

    expect(sousPartie()).not.toBeNull();
    http.expectOne(appel).flush({});
  });

  it('retire la sous-partie quand l’offre change sous elle', async () => {
    await offrir(['plateforme', 'ia-assistance']);
    http.expectOne(appel).flush({});
    expect(sousPartie()).not.toBeNull();

    fixture.componentInstance.module.set('education');
    fixture.detectChanges();
    expect(sousPartie()).toBeNull();
    http.expectNone(appel);
  });

  it('une offre déjà connue s’applique dès la création, sans nouvelle requête', async () => {
    await offrir(['plateforme']);
    const second = TestBed.createComponent(Hote);
    second.detectChanges();

    http.expectNone(modules);
    expect((second.nativeElement as HTMLElement).querySelector('section[aria-label="Sous-partie"]')).toBeNull();
    expect(TestBed.inject(ModulesOfferts).aMontrer('ia-assistance')).toBeFalse();
  });
});
