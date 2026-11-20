import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { DossierChronologique } from './dossier-chronologique';

/**
 * Lot B2 — critère 3.6 (ADR-0042) : appliquer un filtre lit une seule fois, avec ce filtre. L'effet qui
 * suit l'usager et la vue ne doit pas dépendre des filtres appliqués : sinon, appliquer un filtre relance
 * l'effet, qui remet les filtres à zéro et relit tout le dossier.
 */
describe('Chronologie du dossier — filtres appliqués', () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';
  const CHRONOLOGIE = urlApi(`/api/registre-usagers/${USAGER}/dossier/chronologie`);
  let fixture: ComponentFixture<DossierChronologique>;
  let http: HttpTestingController;

  function lecturesDeLaChronologie(): TestRequest[] {
    return http.match((requete) => requete.url === CHRONOLOGIE);
  }

  function repondre(requete: TestRequest): void {
    requete.flush({
      page: { elements: [], numeroPage: 0, taillePage: 25, total: 0 },
      rubriques: [{ code: 'PLAN_D_INTERVENTION', libelle: 'Plan d’intervention' }],
    });
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [DossierChronologique],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DossierChronologique);
    fixture.componentRef.setInput('identifiant', USAGER);
    fixture.detectChanges();
    http.match(urlApi('/api/organisation/equipes')).forEach((requete) => requete.flush([]));
    lecturesDeLaChronologie().forEach(repondre);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('lit une seule fois, avec la rubrique cochée, et garde le filtre', async () => {
    const element = fixture.nativeElement as HTMLElement;
    (element.querySelector('button[aria-controls="filtres-du-dossier"]') as HTMLButtonElement).click();
    await stabiliser();
    const caseAcocher = element.querySelector('input[type="checkbox"]') as HTMLInputElement;
    caseAcocher.click();
    const appliquer = [...element.querySelectorAll('button[type="submit"]')]
      .find((bouton) => bouton.textContent?.includes('Appliquer les filtres')) as HTMLButtonElement;
    appliquer.click();
    await stabiliser();

    const lectures = lecturesDeLaChronologie();
    expect(lectures.length).toBe(1);
    expect(lectures[0].request.params.getAll('rubriques')).toEqual(['PLAN_D_INTERVENTION']);
    repondre(lectures[0]);
    await stabiliser();

    expect(lecturesDeLaChronologie().length).toBe(0);
    expect(element.textContent).toContain('Filtres (1 actifs)');
  });
});
