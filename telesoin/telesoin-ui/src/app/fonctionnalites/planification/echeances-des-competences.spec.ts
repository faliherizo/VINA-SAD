import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { EcheancesDesCompetences } from './echeances-des-competences';
import { ReleveDesEcheances, ServicePlanification } from './service-planification';

/** US-582 (ADR-0185) : le relevé des échéances des compétences, son horizon, ses états en mots, son export CSV. */
describe('Échéances des compétences', () => {
  let service: jasmine.SpyObj<ServicePlanification>;
  let fixture: ComponentFixture<EcheancesDesCompetences>;

  const RELEVE: ReleveDesEcheances = {
    aujourdHui: '2026-11-23', horizon: 60, echeances: [
      { intervenant: 'inf.gagnon', competence: 'c-1', code: 'RCR', libelle: 'RCR', valideJusquau: '2026-11-20',
        etat: 'ECHUE', jours: -3 },
      { intervenant: 'inf.roy', competence: 'c-2', code: 'PDSB', libelle: 'PDSB', valideJusquau: '2026-11-23',
        etat: 'A_ECHOIR', jours: 0 },
      { intervenant: 'inf.tremblay', competence: 'c-3', code: 'PERMIS', libelle: 'Permis de conduire valide',
        valideJusquau: '2026-12-10', etat: 'A_ECHOIR', jours: 17 },
    ],
  };

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePlanification>('ServicePlanification', ['echeances']);
    TestBed.configureTestingModule({ providers: [{ provide: ServicePlanification, useValue: service }] });
  });

  async function monter(): Promise<HTMLElement> {
    fixture = TestBed.createComponent(EcheancesDesCompetences);
    fixture.detectChanges();
    await stabiliser();
    return fixture.nativeElement as HTMLElement;
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  const texte = (element: Element | null | undefined) => (element as HTMLElement | null)?.innerText?.replace(/\s+/g, ' ').trim();

  it('dit chaque échéance en mots, dans un tableau légendé, à l’horizon de l’établissement; s’exporte en CSV', async () => {
    service.echeances.and.resolveTo(RELEVE);
    const page = await monter();
    expect(service.echeances).toHaveBeenCalledWith(undefined);
    expect(texte(page.querySelector('caption'))).toBe('Échéances des 60 prochains jours, échues comprises, au 2026-11-23');
    expect([...page.querySelectorAll('tbody tr')].map((ligne) => texte(ligne))).toEqual([
      'inf.gagnon RCR 2026-11-20 Échue depuis 3 jour(s)',
      'inf.roy PDSB 2026-11-23 À échoir aujourd’hui',
      'inf.tremblay Permis de conduire valide 2026-12-10 À échoir dans 17 jour(s)',
    ]);
    expect(page.querySelector('td.echue')).not.toBeNull();
    expect(page.querySelector('a[download]')!.getAttribute('href'))
      .toBe(`${urlApi('/api/planification/competences/echeances/csv')}?jours=60`);
    expect(page.querySelector<HTMLSelectElement>('#horizon-des-echeances')!.selectedOptions[0].textContent?.trim())
      .toBe('60 jours');
  });

  it('un autre horizon relit le relevé; un horizon fixé hors de la liste y est ajouté; vide, il le dit', async () => {
    service.echeances.and.resolveTo({ aujourdHui: '2026-11-23', horizon: 45, echeances: [] });
    const page = await monter();
    expect([...page.querySelectorAll('option')].map((option) => option.textContent?.trim()))
      .toEqual(['30 jours', '45 jours', '60 jours', '90 jours', '180 jours', '365 jours']);
    expect(texte(page.querySelector('.meta'))).toBe('Aucune compétence n’échoit dans les 45 prochains jours.');

    service.echeances.and.resolveTo({ ...RELEVE, horizon: 30 });
    const choix = page.querySelector<HTMLSelectElement>('#horizon-des-echeances')!;
    choix.selectedIndex = 0;
    choix.dispatchEvent(new Event('change'));
    await stabiliser();
    expect(service.echeances).toHaveBeenCalledWith(30);
    expect(page.querySelectorAll('option').length).toBe(6);
  });

  it('une lecture en échec le dit, et « Réessayer » relit', async () => {
    service.echeances.and.rejectWith(new Error('réseau'));
    const page = await monter();
    expect(texte(page.querySelector('.meta'))).toBe('Les échéances ne peuvent pas être lues pour le moment.');
    service.echeances.and.resolveTo(RELEVE);
    page.querySelector<HTMLButtonElement>('button')!.click();
    await stabiliser();
    expect(page.querySelectorAll('tbody tr').length).toBe(3);
  });
});
