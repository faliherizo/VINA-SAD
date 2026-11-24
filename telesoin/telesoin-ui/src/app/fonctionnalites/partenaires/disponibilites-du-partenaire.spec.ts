import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { DisponibilitesDuPartenaire, VueDisponibilites } from './disponibilites-du-partenaire';

/** Disponibilités des partenaires (critère 8.4, ADR-0077) : déclarées au portail, lues au répertoire. */
describe('Disponibilités du partenaire', () => {
  let fixture: ComponentFixture<DisponibilitesDuPartenaire>;
  let http: HttpTestingController;
  const portail = urlApi('/api/portail-partenaire/disponibilites');
  const jour = { du: '2026-11-23', au: '2026-11-30', places: 4, precision: 'Équipe de jour', par: 'julie',
    le: '2026-11-23T10:00' };
  const vue: VueDisponibilites = { partenaire: 'p-1', aujourdhui: jour, declarees: [jour] };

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

  function creer(mode: 'portail' | 'repertoire', partenaire = ''): void {
    TestBed.configureTestingModule({ imports: [DisponibilitesDuPartenaire],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DisponibilitesDuPartenaire);
    fixture.componentRef.setInput('mode', mode);
    fixture.componentRef.setInput('partenaire', partenaire);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('au portail : lit, puis déclare une période et ses places', async () => {
    creer('portail');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(portail).flush({ partenaire: 'p-1', aujourdhui: null, declarees: [] });
    await stabiliser();
    expect(racine().textContent).toContain('Aucune disponibilité déclarée pour aujourd\'hui.');
    const declarer = racine().querySelector<HTMLButtonElement>('button[type="submit"]')!;
    expect(declarer.disabled).toBeTrue();

    saisir('dispo-du', '2026-11-23');
    saisir('dispo-au', '2026-11-30');
    saisir('dispo-places', '4');
    saisir('dispo-precision', ' Équipe de jour ');
    fixture.detectChanges();
    declarer.click();
    const envoi = http.expectOne(portail);
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual({ du: '2026-11-23', au: '2026-11-30', places: 4, precision: 'Équipe de jour' });
    envoi.flush(vue);
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().textContent).toContain('Disponibilité aujourd\'hui : 4 place(s), jusqu\'au 2026-11-30 — Équipe de jour.');
    expect(racine().querySelector('[aria-label="Disponibilités déclarées"]')!.textContent)
      .toContain('Du 2026-11-23 au 2026-11-30 : 4 place(s) — Équipe de jour');
  });

  it('au portail : un refus laisse la saisie, et une précision vide part nulle', async () => {
    creer('portail');
    http.expectOne(portail).flush(vue);
    await stabiliser();
    saisir('dispo-du', '2026-11-23');
    saisir('dispo-au', '2026-11-23');
    saisir('dispo-places', '0');
    fixture.detectChanges();
    racine().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    const envoi = http.expectOne(portail);
    expect(envoi.request.body.precision).toBeNull();
    envoi.flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#dispo-places')!.value).toBe('0');
  });

  it('au répertoire : lit celle du partenaire, sans formulaire', async () => {
    creer('repertoire', 'p-1');
    http.expectOne(urlApi('/api/partenaires/p-1/disponibilites')).flush({ ...vue, declarees: [
      jour, { ...jour, precision: null, du: '2026-12-01', au: '2026-12-31', places: 0 }] });
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().textContent).toContain('Du 2026-12-01 au 2026-12-31 : 0 place(s)');
  });

  it('sans droit, rien ne s’affiche', async () => {
    creer('repertoire', 'p-1');
    http.expectOne(urlApi('/api/partenaires/p-1/disponibilites')).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().querySelector('[role="status"]')).toBeNull();
  });
});
