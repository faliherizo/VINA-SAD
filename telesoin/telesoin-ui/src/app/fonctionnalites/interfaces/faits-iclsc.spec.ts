import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FaitsICLSC } from './faits-iclsc';
import { VueFaitICLSC } from './service-interfaces';

/** Faits reçus d'I-CLSC (critère 19.8, ADR-0112) : accepter ou écarter, avec un motif pour écarter. */
describe('Faits reçus d’I-CLSC', () => {
  let fixture: ComponentFixture<FaitsICLSC>;
  let http: HttpTestingController;
  const liste = urlApi('/api/interfaces/iclsc/faits');
  const demande: VueFaitICLSC = {
    identifiant: 'f-1', usager: 'u-1', nomUsager: 'Tremblay, Louise', nature: 'DEMANDE', libelleNature: 'Demande',
    identifiantICLSC: 'ICLSC-77', objet: 'D-12', survenu: '2027-02-28T14:00:00Z', codeDeService: 'SAD-01', detail: '',
    recuLe: '2027-03-01T10:00:00Z', aDecider: true, issue: null, motif: null, decidePar: null, decideLe: null,
  };
  const identifiant: VueFaitICLSC = { ...demande, identifiant: 'f-2', nature: 'IDENTIFIANT',
    libelleNature: 'Identifiant I-CLSC', objet: '', codeDeService: '' };
  const accepte: VueFaitICLSC = { ...demande, identifiant: 'f-3', aDecider: false, issue: 'ACCEPTE', decidePar: 'pilote',
    decideLe: '2027-03-01T11:00:00Z' };
  const ecarte: VueFaitICLSC = { ...accepte, identifiant: 'f-4', issue: 'ECARTE', motif: 'Erreur I-CLSC' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string, dans: ParentNode = racine()): HTMLButtonElement {
    return Array.from(dans.querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [FaitsICLSC], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FaitsICLSC);
    fixture.detectChanges();
    const premiere = http.expectOne((r) => r.url === liste);
    expect(premiere.request.params.get('aDecider')).toBe('true');
    premiere.flush([demande, identifiant]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('montre chaque fait et propose d’accepter, ou de porter l’identifiant à la fiche', () => {
    const sections = racine().querySelectorAll('section');
    expect(sections[0].textContent).toContain('Demande — Tremblay, Louise');
    expect(sections[0].textContent).toContain('D-12');
    expect(bouton('Accepter', sections[0])).toBeDefined();
    expect(bouton('Porter l’identifiant', sections[1])).toBeDefined();
    expect(bouton('Écarter', sections[0]).disabled).toBeTrue();
    expect(sections[1].textContent).not.toContain('Demande I-CLSC');
  });

  it('accepte sans motif, puis recharge', async () => {
    bouton('Accepter').click();
    const requete = http.expectOne(urlApi('/api/interfaces/iclsc/faits/f-1/acceptation'));
    expect(requete.request.body).toEqual({ motif: null });
    requete.flush(accepte);
    await stabiliser();
    http.expectOne((r) => r.url === liste).flush([identifiant]);
    await stabiliser();
    expect(racine().querySelectorAll('section').length).toBe(1);
  });

  it('écarte avec un motif, puis montre aussi les décidés', async () => {
    saisir('#motif-f-1', ' Erreur I-CLSC ');
    bouton('Écarter', racine().querySelectorAll('section')[0]).click();
    const requete = http.expectOne(urlApi('/api/interfaces/iclsc/faits/f-1/ecart'));
    expect(requete.request.body).toEqual({ motif: 'Erreur I-CLSC' });
    requete.flush(ecarte);
    await stabiliser();
    http.expectOne((r) => r.url === liste).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun fait reçu');
    racine().querySelector<HTMLInputElement>('#faits-decides')!.click();
    const tous = http.expectOne((r) => r.url === liste);
    expect(tous.request.params.get('aDecider')).toBe('false');
    tous.flush([accepte, ecarte, { ...identifiant, aDecider: false, issue: 'ACCEPTE', objet: '', detail: '' }]);
    await stabiliser();
    expect(racine().textContent).toContain('Accepté par pilote');
    expect(racine().textContent).toContain('Écarté par pilote');
    expect(racine().textContent).toContain('Erreur I-CLSC');
  });

  it('un refus de décision ou de lecture laisse l’écran utilisable', async () => {
    bouton('Porter l’identifiant').click();
    http.expectOne(urlApi('/api/interfaces/iclsc/faits/f-2/acceptation')).flush({}, { status: 422, statusText: 'x' });
    await stabiliser();
    racine().querySelector<HTMLInputElement>('#faits-decides')!.click();
    http.expectOne((r) => r.url === liste).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun fait reçu');
  });
});
