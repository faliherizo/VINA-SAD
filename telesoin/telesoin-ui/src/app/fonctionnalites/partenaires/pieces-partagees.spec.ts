import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { PiecesPartagees, VuePartage, VuePartagesDuMandat } from './pieces-partagees';

/** Pièces ouvertes aux partenaires (critères 8.2 et 8.4, ADR-0080) : ouvertes et retirées sur un mandat, lues au portail. */
describe('Pièces partagées avec le partenaire', () => {
  let fixture: ComponentFixture<PiecesPartagees>;
  let http: HttpTestingController;
  const duMandat = urlApi('/api/mandats-partenaires/m-1/pieces');
  const portail = urlApi('/api/portail-partenaire/pieces');
  const ouverte: VuePartage = { identifiant: 'p-1', mandat: 'm-1', piece: 'pj-1', titre: 'Ordonnance de pansements',
    categorie: 'Ordonnance', nomDuFichier: 'ordonnance.pdf', par: 'inf.a', le: '2026-11-23T10:00', actif: true };
  const disponible = { piece: 'pj-2', titre: 'Photo de la plaie', categorie: 'Photo', nomDuFichier: 'plaie.jpg' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(mode: 'mandat' | 'portail', enCours = true): void {
    TestBed.configureTestingModule({ imports: [PiecesPartagees],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PiecesPartagees);
    fixture.componentRef.setInput('mode', mode);
    fixture.componentRef.setInput('mandat', 'm-1');
    fixture.componentRef.setInput('enCours', enCours);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('sur un mandat : rien par défaut, puis ouvre une pièce et retire le partage', async () => {
    creer('mandat');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(duMandat).flush({ mandat: 'm-1', partages: [], disponibles: [disponible] });
    await stabiliser();
    expect(racine().textContent).toContain('rien n\'est partagé par défaut');
    const ouvrir = racine().querySelector<HTMLButtonElement>('button[type="submit"]')!;
    expect(ouvrir.disabled).toBeTrue();

    const choix = racine().querySelector<HTMLSelectElement>('#piece-m-1')!;
    choix.value = 'pj-2';
    choix.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    ouvrir.click();
    const envoi = http.expectOne(duMandat);
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual({ piece: 'pj-2' });
    envoi.flush({ mandat: 'm-1', partages: [ouverte], disponibles: [] } satisfies VuePartagesDuMandat);
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Pièce ouverte', jasmine.any(String));
    expect(racine().textContent).toContain('Ordonnance de pansements — ouverte le 2026-11-23 par inf.a');
    expect(racine().querySelector('form')).toBeNull();

    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer le partage de Ordonnance de pansements"]')!.click();
    const retrait = http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces/p-1/retrait'));
    expect(retrait.request.body.motif).toBeTruthy();
    retrait.flush({ mandat: 'm-1', partages: [{ ...ouverte, actif: false }], disponibles: [disponible] });
    await stabiliser();
    expect(racine().textContent).toContain('partage retiré');
    expect(succes).toHaveBeenCalledTimes(2);
  });

  it('sur un mandat : un refus laisse la liste; mandat terminé : lecture seule; sans droit : rien', async () => {
    creer('mandat');
    http.expectOne(duMandat).flush({ mandat: 'm-1', partages: [ouverte], disponibles: [disponible] });
    await stabiliser();
    const choix = racine().querySelector<HTMLSelectElement>('#piece-m-1')!;
    choix.value = 'pj-2';
    choix.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    racine().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    http.expectOne(duMandat).flush({}, { status: 422, statusText: 'Refus' });
    racine().querySelector<HTMLButtonElement>('[aria-label^="Retirer le partage"]')!.click();
    http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces/p-1/retrait')).flush({}, { status: 404, statusText: 'Non' });
    await stabiliser();
    expect(racine().textContent).toContain('Ordonnance de pansements — ouverte');

    TestBed.resetTestingModule();
    creer('mandat', false);
    http.expectOne(duMandat).flush({ mandat: 'm-1', partages: [ouverte], disponibles: [disponible] });
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().querySelector('[aria-label^="Retirer le partage"]')).toBeNull();

    TestBed.resetTestingModule();
    creer('mandat');
    http.expectOne(duMandat).flush({}, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().textContent!.trim()).toBe('');
  });

  it('au portail : liste et télécharge les documents partagés; aucun : le dit', async () => {
    creer('portail');
    http.expectOne(portail).flush([ouverte, { ...ouverte, identifiant: 'p-2', categorie: null, nomDuFichier: null }]);
    await stabiliser();
    expect(racine().textContent).toContain('Documents partagés');
    expect(racine().textContent).toContain('Ordonnance de pansements · Ordonnance — partagé le 2026-11-23');
    const creerUrl = spyOn(URL, 'createObjectURL').and.returnValue('blob:x');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    const boutons = racine().querySelectorAll<HTMLButtonElement>('button');
    boutons[0].click();
    http.expectOne(urlApi('/api/portail-partenaire/pieces/p-1/contenu')).flush(new Blob(['%PDF']));
    await stabiliser();
    expect(creerUrl).toHaveBeenCalled();
    expect(clic).toHaveBeenCalled();
    expect(revoquer).toHaveBeenCalledWith('blob:x');
    boutons[1].click();
    http.expectOne(urlApi('/api/portail-partenaire/pieces/p-2/contenu')).flush(new Blob(['x']));
    await stabiliser();
    expect(clic).toHaveBeenCalledTimes(2);
    boutons[0].click();
    http.expectOne(urlApi('/api/portail-partenaire/pieces/p-1/contenu'))
      .flush(new Blob([]), { status: 404, statusText: 'Retiré' });
    await stabiliser();
    expect(clic).toHaveBeenCalledTimes(2);

    TestBed.resetTestingModule();
    creer('portail');
    http.expectOne(portail).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun document partagé avec vous.');
  });
});
