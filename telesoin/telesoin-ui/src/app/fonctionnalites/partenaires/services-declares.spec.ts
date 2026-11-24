import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServicesDeclares, VueServiceDeclare } from './services-declares';

/** Services rendus hors plan (critère 8.5, ADR-0081) : déclarés au portail, reconnus ou contestés sur le mandat. */
describe('Services déclarés par le partenaire', () => {
  let fixture: ComponentFixture<ServicesDeclares>;
  let http: HttpTestingController;
  const portail = urlApi('/api/portail-partenaire/services-declares');
  const declarer = urlApi('/api/portail-partenaire/mandats/m-1/services-declares');
  const duMandat = urlApi('/api/mandats-partenaires/m-1/services-declares');
  const bain: VueServiceDeclare = { identifiant: 's-1', mandat: 'm-1', rendu: '2026-11-23', dureeEnMinutes: 45,
    description: 'Aide au bain', declarePar: 'julie', declareLe: '2026-11-23T10:00', etat: 'A_DECIDER', motif: null,
    decidePar: null, decideLe: null };
  const ailleurs: VueServiceDeclare = { ...bain, identifiant: 's-9', mandat: 'm-9' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function saisir(id: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(`#${id}`)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
  }

  function creer(mode: 'portail' | 'mandat', enCours = true): void {
    TestBed.configureTestingModule({ imports: [ServicesDeclares],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ServicesDeclares);
    fixture.componentRef.setInput('mode', mode);
    fixture.componentRef.setInput('mandat', 'm-1');
    fixture.componentRef.setInput('enCours', enCours);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('au portail : ne montre que ce mandat, puis déclare un service; un refus laisse la saisie', async () => {
    creer('portail');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(portail).flush([ailleurs]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun service déclaré hors plan.');
    const envoyer = racine().querySelector<HTMLButtonElement>('button[type="submit"]')!;
    expect(envoyer.disabled).toBeTrue();
    saisir('service-rendu-m-1', '2026-11-23');
    saisir('service-duree-m-1', '45');
    saisir('service-description-m-1', ' Aide au bain ');
    fixture.detectChanges();
    envoyer.click();
    const envoi = http.expectOne(declarer);
    expect(envoi.request.body).toEqual({ rendu: '2026-11-23', dureeEnMinutes: 45, description: 'Aide au bain' });
    envoi.flush([bain, ailleurs]);
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().textContent).toContain('2026-11-23 · 45 min — Aide au bain (en attente de l’établissement)');
    expect(racine().querySelector('[aria-label^="Reconnaître"]')).toBeNull();

    saisir('service-description-m-1', 'Autre');
    fixture.detectChanges();
    envoyer.click();
    http.expectOne(declarer).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#service-description-m-1')!.value).toBe('Autre');
  });

  it('au portail : mandat terminé, pas de formulaire; sans portail, liste vide', async () => {
    creer('portail', false);
    http.expectOne(portail).flush([{ ...bain, etat: 'CONTESTE', motif: 'Aucune visite' }]);
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().textContent).toContain('(contesté : Aucune visite)');

    TestBed.resetTestingModule();
    creer('portail');
    http.expectOne(portail).flush({}, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun service déclaré hors plan.');
  });

  it('sur le mandat : reconnaît, et conteste avec un motif; un refus garde l’état', async () => {
    creer('mandat');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(duMandat).flush([bain, { ...bain, identifiant: 's-2', rendu: '2026-11-22' }]);
    await stabiliser();
    expect(racine().querySelector('#service-rendu-m-1')).toBeNull();

    racine().querySelector<HTMLButtonElement>('[aria-label="Reconnaître le service du 2026-11-23"]')!.click();
    const reconnaissance = http.expectOne(urlApi('/api/mandats-partenaires/m-1/services-declares/s-1/decision'));
    expect(reconnaissance.request.body).toEqual({ reconnu: true, motif: null });
    reconnaissance.flush([{ ...bain, etat: 'RECONNU' }, { ...bain, identifiant: 's-2', rendu: '2026-11-22' }]);
    await stabiliser();
    expect(racine().textContent).toContain('(reconnu)');
    expect(succes).toHaveBeenCalledWith('Service reconnu', jasmine.any(String));

    const contester = racine().querySelector<HTMLButtonElement>('[aria-label="Contester le service du 2026-11-22"]')!;
    contester.click();
    fixture.detectChanges();
    expect(contester.getAttribute('aria-expanded')).toBe('true');
    const confirmer = racine().querySelector<HTMLButtonElement>('form button[type="submit"]')!;
    expect(confirmer.disabled).toBeTrue();
    saisir('service-motif-s-2', ' Aucune visite ce jour ');
    fixture.detectChanges();
    confirmer.click();
    const contestation = http.expectOne(urlApi('/api/mandats-partenaires/m-1/services-declares/s-2/decision'));
    expect(contestation.request.body).toEqual({ reconnu: false, motif: 'Aucune visite ce jour' });
    contestation.flush({}, { status: 409, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('form')).not.toBeNull();
    confirmer.click();
    http.expectOne(urlApi('/api/mandats-partenaires/m-1/services-declares/s-2/decision'))
      .flush([{ ...bain, etat: 'RECONNU' }, { ...bain, identifiant: 's-2', rendu: '2026-11-22', etat: 'CONTESTE',
        motif: 'Aucune visite ce jour' }]);
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(succes).toHaveBeenCalledWith('Service contesté', jasmine.any(String));

    racine().querySelector<HTMLButtonElement>('[aria-label^="Contester"]')?.click();
    expect(racine().textContent).toContain('(contesté : Aucune visite ce jour)');
  });

  it('sur le mandat : rouvrir puis refermer la contestation', async () => {
    creer('mandat');
    http.expectOne(duMandat).flush([bain]);
    await stabiliser();
    const contester = racine().querySelector<HTMLButtonElement>('[aria-label^="Contester"]')!;
    contester.click();
    fixture.detectChanges();
    expect(racine().querySelector('form')).not.toBeNull();
    contester.click();
    fixture.detectChanges();
    expect(racine().querySelector('form')).toBeNull();
  });
});
