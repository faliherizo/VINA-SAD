import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { PriseEnCharge, VuePriseEnCharge } from './prise-en-charge';

/** ADR-0166 : la prise en charge d'un usager par une équipe, sans télésurveillance. */
describe('Prise en charge par une équipe', () => {
  let http: HttpTestingController;
  let permis: boolean;

  const COURANTE: VuePriseEnCharge = {
    episode: 'ep-1', equipe: 'e-2', libelleEquipe: 'Soins Ouest', libelleEtat: 'Actif', depuis: '2026-11-30T15:00:00Z',
  };

  function monter(): ComponentFixture<PriseEnCharge> {
    const fixture = TestBed.createComponent(PriseEnCharge);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    return fixture;
  }

  async function stable(fixture: ComponentFixture<PriseEnCharge>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    permis = true;
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function choisirEtOuvrir(fixture: ComponentFixture<PriseEnCharge>, equipe: string): void {
    const page: HTMLElement = fixture.nativeElement;
    const liste = page.querySelector<HTMLSelectElement>('#equipe-prise-en-charge')!;
    liste.value = equipe;
    liste.dispatchEvent(new Event('change'));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('montre l’équipe responsable d’une prise en charge en cours, sans rien proposer', async () => {
    const fixture = monter();
    http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge')).flush(COURANTE);
    await stable(fixture);

    expect(fixture.nativeElement.textContent).toContain('Équipe responsable : Soins Ouest · Actif depuis le');
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
  });

  it('sans prise en charge ni permission : le dit, sans formulaire ni liste d’équipes', async () => {
    permis = false;
    const fixture = monter();
    http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge')).flush(null, { status: 204, statusText: 'No Content' });
    await stable(fixture);

    expect(fixture.nativeElement.textContent).toContain('Aucune équipe ne prend encore cet usager en charge.');
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
  });

  it('dit ce qui manque, puis ouvre la prise en charge, l’annonce et la relit', async () => {
    const fixture = monter();
    http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge')).flush(null, { status: 204, statusText: 'No Content' });
    await stable(fixture);
    http.expectOne(urlApi('/api/organisation/equipes')).flush([{ identifiant: 'e-2', libelle: 'Soins Ouest' }]);
    await stable(fixture);
    const ouvertes: string[] = [];
    fixture.componentInstance.ouverte.subscribe((message) => ouvertes.push(message));

    choisirEtOuvrir(fixture, '');
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent)
      .toContain("Choisissez l'équipe qui prend l'usager en charge.");

    choisirEtOuvrir(fixture, 'e-2');
    const envoi = http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge'));
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual({ equipe: 'e-2' });
    envoi.flush({ episode: 'ep-1' });
    await stable(fixture);
    http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge')).flush(COURANTE);
    await stable(fixture);

    expect(ouvertes).toEqual(["Prise en charge ouverte par l'équipe Soins Ouest."]);
    expect(fixture.nativeElement.textContent).toContain('Équipe responsable : Soins Ouest');
  });

  it('un refus de lecture, de la liste ou de l’ouverture ne casse rien', async () => {
    const fixture = monter();
    http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge')).flush('refus', { status: 403, statusText: 'Forbidden' });
    await stable(fixture);
    http.expectOne(urlApi('/api/organisation/equipes')).flush('refus', { status: 403, statusText: 'Forbidden' });
    await stable(fixture);
    fixture.componentInstance['equipes'].set([{ identifiant: 'e-2', libelle: 'Soins Ouest' }]);
    fixture.detectChanges();

    choisirEtOuvrir(fixture, 'e-2');
    http.expectOne(urlApi('/api/suivis/u-1/prise-en-charge')).flush('refus', { status: 422, statusText: 'Unprocessable' });
    await stable(fixture);

    expect(fixture.nativeElement.textContent).toContain('Aucune équipe ne prend encore cet usager en charge.');
    expect(fixture.nativeElement.querySelector('form')).not.toBeNull();
  });
});
