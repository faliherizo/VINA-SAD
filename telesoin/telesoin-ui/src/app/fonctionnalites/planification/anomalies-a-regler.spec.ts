import { ComponentFixture, TestBed } from '@angular/core/testing';

import { AnomaliesARegler } from './anomalies-a-regler';
import { VueAnomalie, VueAnomalies } from './anomalies-de-planification';
import { ServicePlanification } from './service-planification';

const RELEVE: VueAnomalies = { du: '2026-12-01', au: '2026-12-07', anomalies: [
  { occurrence: 'o-2', jour: '2026-12-01', debut: '2026-12-01T11:00', lieu: null, nature: 'NON_ASSIGNEE',
    enClair: 'Personne ne la tient', intervenant: null, autre: null, raison: null },
  { occurrence: 'o-5', jour: '2026-12-02', debut: '2026-12-02T13:30', lieu: null, nature: 'CHEVAUCHEMENT',
    enClair: 'Deux interventions', intervenant: 'inf.tremblay', autre: '2026-12-02T13:00', raison: null },
  { occurrence: 'o-6', jour: '2026-12-03', debut: '2026-12-03T10:00', lieu: null, nature: 'IMPOSSIBLE_A_PLACER',
    enClair: 'Aucune route', intervenant: null, autre: null, raison: 'Hors du territoire' },
  { occurrence: 'o-7', jour: '2026-12-03', debut: '2026-12-03T11:00', lieu: null, nature: 'AUTRE',
    enClair: 'Nature nouvelle', intervenant: null, autre: null, raison: null },
] };

/** US-575 (maquette E09) : les anomalies de l'équipe, en mots, chacune avec « Régler ». */
describe('Anomalies à régler', () => {
  let service: jasmine.SpyObj<ServicePlanification>;
  let fixture: ComponentFixture<AnomaliesARegler>;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePlanification>('ServicePlanification', ['anomalies']);
    TestBed.configureTestingModule({ providers: [{ provide: ServicePlanification, useValue: service }] });
  });

  async function monter(): Promise<HTMLElement> {
    fixture = TestBed.createComponent(AnomaliesARegler);
    fixture.componentRef.setInput('equipe', 'e-1');
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  const texte = (element: Element | null | undefined) => element?.textContent?.replace(/\s+/g, ' ').trim();

  it('pendant la lecture, la carte est occupée; puis chaque anomalie dit sa raison, son moment et « Régler »', async () => {
    let lire!: (releve: VueAnomalies) => void;
    service.anomalies.and.returnValue(new Promise((resolution) => (lire = resolution)));
    const page = await monter();
    expect(page.querySelector('section')?.getAttribute('aria-busy')).toBe('true');
    expect(texte(page.querySelector('.meta'))).toBe('Lecture des anomalies…');

    lire(RELEVE);
    await stabiliser();
    expect(service.anomalies).toHaveBeenCalledWith('e-1');
    expect(page.querySelector('section')?.getAttribute('aria-busy')).toBe('false');
    expect(texte(page.querySelector('.meta'))).toBe('Du 2026-12-01 au 2026-12-07 : 4 anomalie(s).');
    const lignes = [...page.querySelectorAll('li')].map(texte);
    expect(lignes[0]).toBe('Sans intervenant 2026-12-01 à 11:00 Régler l’anomalie du 2026-12-01 à 11:00 : ouvrir l’occurrence');
    expect(lignes[1]).toContain('Chevauchement 2026-12-02 à 13:30 · inf.tremblay');
    expect(lignes[2]).toContain('Impossible à placer 2026-12-03 à 10:00 · Hors du territoire');
    expect(lignes[3]).toContain('Nature nouvelle');

    const reglees: VueAnomalie[] = [];
    fixture.componentInstance.regler.subscribe((anomalie) => reglees.push(anomalie));
    page.querySelectorAll<HTMLButtonElement>('li button')[1].click();
    expect(reglees.map((anomalie) => anomalie.occurrence)).toEqual(['o-5']);
  });

  it('aucune anomalie : la période seule; une lecture en échec le dit, « Réessayer » relit', async () => {
    service.anomalies.and.rejectWith(new Error('refus'));
    const page = await monter();
    await stabiliser();
    expect(texte(page.querySelector('.meta'))).toBe('Les anomalies de planification ne peuvent pas être lues pour le moment.');

    service.anomalies.and.resolveTo({ ...RELEVE, anomalies: [] });
    page.querySelector<HTMLButtonElement>('button')!.click();
    await stabiliser();
    expect(texte(page.querySelector('.meta'))).toBe('Du 2026-12-01 au 2026-12-07 : 0 anomalie(s).');
    expect(page.querySelector('ul')).toBeNull();
    expect(service.anomalies).toHaveBeenCalledTimes(2);
  });
});
