import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { TypeDeSuivi, VueDuTypeDeSuivi } from './type-de-suivi';

const ADRESSE = urlApi('/api/suivis/u-1/type-de-suivi');

const PAR_DEFAUT: VueDuTypeDeSuivi = {
  episode: 'e-1',
  debut: '2027-01-05',
  type: 'LONG_TERME',
  declare: false,
  finPrevue: null,
  historique: [],
};

/** Type de suivi court ou long terme de l'épisode ouvert (US-630, ADR-0250). */
describe('Type de suivi', () => {
  let fixture: ComponentFixture<TypeDeSuivi>;
  let http: HttpTestingController;
  let page: HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function texte(): string {
    return page.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  function soumettre(): void {
    page.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [TypeDeSuivi],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(TypeDeSuivi);
    fixture.componentRef.setInput('usager', 'u-1');
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre le long terme par défaut, puis déclare un court terme motivé', async () => {
    http.expectOne(ADRESSE).flush(PAR_DEFAUT);
    await stabiliser();
    expect(texte()).toContain('Type en vigueur : Long terme');
    expect(texte()).toContain('aucun type déclaré');
    expect(page.querySelector('table')).toBeNull();
    const succes = spyOn(TestBed.inject(Notifications), 'succes');

    const fin = page.querySelector('#type-de-suivi-fin') as HTMLInputElement;
    fin.value = '2027-03-01';
    fin.dispatchEvent(new Event('input'));
    const type = page.querySelector('#type-de-suivi-type') as HTMLSelectElement;
    type.value = 'COURT_TERME';
    type.dispatchEvent(new Event('change'));
    const motif = page.querySelector('#type-de-suivi-motif') as HTMLTextAreaElement;
    motif.value = '  Post-opératoire  ';
    motif.dispatchEvent(new Event('input'));
    await stabiliser();
    soumettre();
    await stabiliser();
    const refusee = http.expectOne(ADRESSE);
    expect(refusee.request.method).toBe('PUT');
    expect(refusee.request.body).toEqual({ finPrevue: '2027-03-01', type: 'COURT_TERME', motif: 'Post-opératoire' });
    refusee.flush({ title: 'Motif requis' }, { status: 422, statusText: 'Unprocessable Entity' });
    await stabiliser();
    expect(succes).not.toHaveBeenCalled();

    soumettre();
    await stabiliser();
    http.expectOne(ADRESSE).flush({
      ...PAR_DEFAUT,
      type: 'COURT_TERME',
      declare: true,
      finPrevue: '2027-03-01',
      historique: [{ type: 'COURT_TERME', finPrevue: '2027-03-01', motif: 'Post-opératoire', auteur: 'inf', decideeLe: '2027-01-06T15:00:00Z' }],
    });
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Type de suivi déclaré', 'Le suivi compte désormais au court terme.');
    expect(texte()).toContain('Type en vigueur : Court terme');
    expect(texte()).toContain('Fin prévue le');
    expect(page.querySelectorAll('tbody tr').length).toBe(1);
    expect((page.querySelector('#type-de-suivi-motif') as HTMLTextAreaElement).value).toBe('');
  });

  it('envoie une saisie vide comme « déduit », et dit l’absence d’épisode ouvert', async () => {
    http.expectOne(ADRESSE).flush(PAR_DEFAUT);
    await stabiliser();
    soumettre();
    await stabiliser();
    const declaree = http.expectOne(ADRESSE);
    expect(declaree.request.body).toEqual({ finPrevue: null, type: null, motif: null });
    declaree.flush(PAR_DEFAUT);
    await stabiliser();

    fixture.componentRef.setInput('usager', 'u-2');
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(urlApi('/api/suivis/u-2/type-de-suivi')).flush({ title: 'Aucun épisode' }, { status: 404, statusText: 'Not Found' });
    await stabiliser();
    expect(texte()).toContain('Aucun épisode de suivi ouvert');
  });
});
