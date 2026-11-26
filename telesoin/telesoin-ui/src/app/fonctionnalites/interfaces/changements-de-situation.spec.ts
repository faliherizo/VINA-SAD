import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ChangementsDeSituation } from './changements-de-situation';
import { VueChangement } from './service-interfaces';

/** Changements de situation reçus (critère 5.4, ADR-0063) : suspendre ou écarter, une décision motivée. */
describe('Changements de situation', () => {
  let fixture: ComponentFixture<ChangementsDeSituation>;
  let http: HttpTestingController;
  const liste = urlApi('/api/interfaces/changements-de-situation');
  const hospitalisation: VueChangement = {
    identifiant: 'c-1', usager: 'u-1', nomUsager: 'Tremblay, Louise', nature: 'HOSPITALISATION',
    libelleNature: 'Hospitalisation', proposeUneSuspension: true, survenue: '2026-11-24T12:15:00Z', source: 'DCI_CHU',
    signaleLe: '2026-11-24T12:16:00Z', aDecider: true, issue: null, suspension: null, motif: null, decidePar: null,
    decideLe: null, annulation: null,
  };
  const retour: VueChangement = { ...hospitalisation, identifiant: 'c-2', nature: 'RETOUR_A_DOMICILE',
    libelleNature: 'Retour à domicile', proposeUneSuspension: false };
  const decide: VueChangement = { ...hospitalisation, identifiant: 'c-3', aDecider: false, issue: 'SUSPENDU',
    suspension: 's-1', motif: 'Hospitalisé au CHU', decidePar: 'pilote', decideLe: '2026-11-24T13:00:00Z' };
  const ecarte: VueChangement = { ...decide, identifiant: 'c-4', issue: 'ECARTE', motif: null };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
  }

  function bouton(texte: string, dans: ParentNode = racine()): HTMLButtonElement {
    return Array.from(dans.querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [ChangementsDeSituation], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ChangementsDeSituation);
    fixture.detectChanges();
    const premiere = http.expectOne((r) => r.url === liste);
    expect(premiere.request.params.get('aDecider')).toBe('true');
    premiere.flush([hospitalisation, retour]);
    http.expectOne(urlApi('/api/referentiels/motif-de-suspension'))
      .flush([{ id: 'motif-1', code: 'HOSPITALISATION', libelle: 'Hospitalisation' }]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('propose de suspendre une hospitalisation, et seulement d’écarter un retour à domicile', () => {
    const sections = racine().querySelectorAll('section');
    expect(sections[0].textContent).toContain('Hospitalisation — Tremblay, Louise');
    expect(bouton('Suspendre les services', sections[0])).toBeDefined();
    expect(bouton('Suspendre les services', sections[1])).toBeUndefined();
    expect(bouton('Écarter l', sections[1]).disabled).toBeTrue();
  });

  it('suspend avec le motif, la période et la précision, puis recharge', async () => {
    saisir('#motif-c-1', 'motif-1', 'change');
    saisir('#du-c-1', '2026-11-25');
    saisir('#au-c-1', '2026-12-05');
    saisir('#precision-c-1', ' Hospitalisée au CHU ');
    fixture.detectChanges();
    bouton('Suspendre les services').click();
    const requete = http.expectOne(urlApi('/api/interfaces/changements-de-situation/c-1/suspension'));
    expect(requete.request.body).toEqual({ motif: 'motif-1', precision: 'Hospitalisée au CHU', du: '2026-11-25',
      au: '2026-12-05', services: [] });
    requete.flush({ ...decide, identifiant: 'c-1' });
    await stabiliser();
    http.expectOne((r) => r.url === liste).flush([retour]);
    await stabiliser();
    expect(racine().querySelectorAll('section').length).toBe(1);
  });

  it('suspend sans dernier jour ni précision', async () => {
    saisir('#motif-c-1', 'motif-1', 'change');
    fixture.detectChanges();
    bouton('Suspendre les services').click();
    const requete = http.expectOne(urlApi('/api/interfaces/changements-de-situation/c-1/suspension'));
    expect(requete.request.body.au).toBeNull();
    expect(requete.request.body.precision).toBeNull();
    requete.flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
  });

  it('écarte avec un motif, puis montre aussi les décidés', async () => {
    const sections = racine().querySelectorAll('section');
    saisir('#ecart-c-2', 'Services déjà repris');
    fixture.detectChanges();
    bouton('Écarter l', sections[1]).click();
    const requete = http.expectOne(urlApi('/api/interfaces/changements-de-situation/c-2/ecart'));
    expect(requete.request.body).toEqual({ motif: 'Services déjà repris' });
    requete.flush({ ...retour, aDecider: false, issue: 'ECARTE' });
    await stabiliser();
    http.expectOne((r) => r.url === liste).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun changement de situation à décider');

    racine().querySelector<HTMLInputElement>('#situations-decides')!.click();
    const tous = http.expectOne((r) => r.url === liste);
    expect(tous.request.params.get('aDecider')).toBe('false');
    tous.flush([decide, ecarte]);
    await stabiliser();
    expect(racine().textContent).toContain('Services suspendus par pilote');
    expect(racine().textContent).toContain('Hospitalisé au CHU');
    expect(racine().textContent).toContain('Écarté par pilote');
  });

  it('une annulation par la source revient à traiter : on en prend acte avec un motif, sans suspendre', async () => {
    const annulation = { source: 'DCI_CHU', le: '2026-11-24T14:00:00Z', motif: null, par: null, priseLe: null };
    racine().querySelector<HTMLInputElement>('#situations-decides')!.click();
    http.expectOne((r) => r.url === liste).flush([{ ...decide, aDecider: true, annulation },
      { ...hospitalisation, identifiant: 'c-5', aDecider: false,
        annulation: { ...annulation, motif: 'Séjour annulé', par: 'pilote', priseLe: '2026-11-24T15:00:00Z' } }]);
    await stabiliser();
    const sections = racine().querySelectorAll('section');
    expect(sections[0].textContent).toContain('Annulé par DCI_CHU');
    expect(sections[0].textContent).toContain('Services suspendus par pilote');
    expect(bouton('Suspendre les services', sections[0])).toBeUndefined();
    expect(sections[1].textContent).toContain('Annulation prise en acte par pilote');
    expect(sections[1].querySelector('form')).toBeNull();
    expect(bouton('Prendre acte', sections[0]).disabled).toBeTrue();
    saisir('#acte-c-3', ' Services à reprendre ');
    fixture.detectChanges();
    bouton('Prendre acte', sections[0]).click();
    const requete = http.expectOne(urlApi('/api/interfaces/changements-de-situation/c-3/prise-en-acte'));
    expect(requete.request.body).toEqual({ motif: 'Services à reprendre' });
    requete.flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
    bouton('Prendre acte', racine()).click();
    http.expectOne(urlApi('/api/interfaces/changements-de-situation/c-3/prise-en-acte')).flush(decide);
    await stabiliser();
    http.expectOne((r) => r.url === liste).flush([]);
    await stabiliser();
  });

  it('sans motifs de suspension lisibles, la liste reste vide sans bloquer l’écran', async () => {
    const autre = TestBed.createComponent(ChangementsDeSituation);
    autre.detectChanges();
    http.expectOne((r) => r.url === liste).flush([hospitalisation]);
    http.expectOne(urlApi('/api/referentiels/motif-de-suspension')).flush({}, { status: 403, statusText: 'Interdit' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    autre.detectChanges();
    expect((autre.nativeElement as HTMLElement).querySelectorAll('#motif-c-1 option').length).toBe(1);
  });

  it('un refus d’écart ou de lecture laisse l’écran utilisable', async () => {
    saisir('#ecart-c-1', 'Erreur');
    fixture.detectChanges();
    bouton('Écarter l', racine().querySelectorAll('section')[0]).click();
    http.expectOne(urlApi('/api/interfaces/changements-de-situation/c-1/ecart')).flush({}, { status: 409, statusText: 'Déjà' });
    await stabiliser();
    racine().querySelector<HTMLInputElement>('#situations-decides')!.click();
    http.expectOne((r) => r.url === liste).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun changement de situation à décider');
  });
});
