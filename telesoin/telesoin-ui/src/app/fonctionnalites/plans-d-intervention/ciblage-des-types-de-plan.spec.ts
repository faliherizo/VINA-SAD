import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { CiblageDesTypesDePlan } from './ciblage-des-types-de-plan';
import { Ciblages } from './service-plans-d-intervention';

/**
 * Ciblage des types de plan (Devis 4.9, ADR-0056) : chaque type se relit avec son ciblage en mots; le choix
 * d'un type reprend son ciblage; l'enregistrement envoie les six dimensions; un refus se lit dans le flux.
 */
describe('Ciblage des types de plan', () => {
  const PTI = { identifiant: 't1', libelle: 'Plan thérapeutique infirmier (PTI)', interdisciplinaire: false,
    intersectoriel: false };
  const PI = { identifiant: 't2', libelle: 'Plan d’intervention (PI)', interdisciplinaire: false,
    intersectoriel: false };
  const CIBLAGES: Ciblages = {
    dimensions: {
      professions: [{ code: 'INFIRMIERE', libelle: 'Infirmière', active: true },
        { code: 'ERGO', libelle: 'Ergothérapeute', active: false }],
      roles: [{ code: 'ROLE_TS_INTERVENANT', libelle: 'ROLE_TS_INTERVENANT', active: true }],
      services: [], programmes: [], territoires: [],
      contextes: [{ code: 'DOMICILE', libelle: 'À domicile', active: true }],
    },
    types: [{ type: 't1', libelle: PTI.libelle, actif: true, dimensions: { professions: ['INFIRMIERE', 'INCONNU'],
      contextes: ['DOMICILE'] }, definiPar: 'pilote.cn', definiA: '2026-11-21T12:00:00Z' },
    { type: 't9', libelle: 'Type retiré', actif: false, dimensions: {}, definiPar: null, definiA: null }],
  };

  let fixture: ComponentFixture<CiblageDesTypesDePlan>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  async function demarrer(ciblagesLisibles = true): Promise<void> {
    fixture.detectChanges();
    http.expectOne(urlApi('/api/plans-d-intervention/types')).flush([PTI, PI]);
    const ciblages = http.expectOne(urlApi('/api/plans-d-intervention/ciblages'));
    if (ciblagesLisibles) {
      ciblages.flush(CIBLAGES);
    } else {
      ciblages.flush('refus', { status: 403, statusText: 'Forbidden' });
    }
    await stabiliser();
  }

  function choisir(type: string): void {
    const liste = racine().querySelector<HTMLSelectElement>('#ciblage-type')!;
    liste.value = type;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function cases(): HTMLInputElement[] {
    return Array.from(racine().querySelectorAll<HTMLInputElement>('.cases input[type="checkbox"]'));
  }

  function enregistrer(): void {
    racine().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CiblageDesTypesDePlan],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CiblageDesTypesDePlan);
  });

  afterEach(() => http.verify());

  it('relit chaque type actif avec son ciblage, en mots', async () => {
    await demarrer();

    const lignes = racine().querySelectorAll('.liste .ligne');
    expect(lignes.length).toBe(2);
    expect(lignes[0].textContent).toContain('Professions : Infirmière, INCONNU · Contextes d’intervention : À domicile');
    expect(lignes[0].textContent).toContain('Ciblé par pilote.cn');
    expect(lignes[1].textContent).toContain('Proposé à tous.');
    expect(racine().querySelector('.cases')).toBeNull();
    expect(racine().querySelector<HTMLButtonElement>('button[type="submit"]')!.disabled).toBeTrue();
  });

  it('choisir un type reprend son ciblage; l’enregistrement envoie les six dimensions', async () => {
    await demarrer();
    const notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');

    choisir('t1');
    await stabiliser();
    expect(cases().filter((caseACocher) => caseACocher.checked).length).toBe(2);
    expect(racine().textContent).toContain('Ergothérapeute (désactivée)');
    expect(racine().textContent).toContain('Aucune valeur dans l\'établissement.');
    cases()[0].click();
    cases()[1].click();
    cases()[2].click();
    fixture.detectChanges();
    enregistrer();
    const envoi = http.expectOne(urlApi('/api/plans-d-intervention/ciblages/t1'));
    expect(envoi.request.body).toEqual({ professions: ['INCONNU', 'ERGO'], roles: ['ROLE_TS_INTERVENANT'],
      services: [], programmes: [], territoires: [], contextes: ['DOMICILE'] });
    envoi.flush({ type: 't1', libelle: PTI.libelle, actif: true, dimensions: { professions: ['ERGO'] },
      definiPar: 'pilote.cn', definiA: '2026-11-21T13:00:00Z' });
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith(`Ciblage de « ${PTI.libelle} » enregistré.`);
    expect(racine().querySelector('.liste .ligne')!.textContent).toContain('Professions : Ergothérapeute');
  });

  it('un refus du serveur se lit sous le formulaire; un type non ciblé part vide', async () => {
    await demarrer();
    choisir('t2');
    await stabiliser();
    expect(cases().some((caseACocher) => caseACocher.checked)).toBeFalse();
    enregistrer();
    http.expectOne(urlApi('/api/plans-d-intervention/ciblages/t2')).flush(
      { detail: 'Valeur(s) inconnue(s) de l’établissement pour « professions » : PLOMBIER.' },
      { status: 422, statusText: 'Unprocessable Entity' });
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('PLOMBIER');

    choisir('');
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')).toBeNull();
    (fixture.componentInstance as unknown as { enregistrer(): Promise<void> }).enregistrer();
    http.expectNone(urlApi('/api/plans-d-intervention/ciblages/'));
  });

  it('sans ciblages lisibles, chaque type est dit proposé à tous; sans type, l’écran le dit', async () => {
    await demarrer(false);
    expect(racine().querySelector('.liste .ligne')!.textContent).toContain('Proposé à tous.');

    fixture = TestBed.createComponent(CiblageDesTypesDePlan);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/plans-d-intervention/types')).flush('panne', { status: 500, statusText: 'Erreur' });
    http.expectOne(urlApi('/api/plans-d-intervention/ciblages')).flush(CIBLAGES);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun type de plan actif.');
  });
});
