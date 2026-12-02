import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { SemaineDEquipe, ServiceHoraires } from '../horaires/service-horaires';
import { ServiceInterfaces } from '../interfaces/service-interfaces';
import { AbsencesEtContinuite, absencesParIntervenant } from './absences-et-continuite';

const EQUIPES = [{ identifiant: 'e-1', libelle: 'SAD Gaspé-Nord' }, { identifiant: 'e-2', libelle: 'SAD Gaspé-Sud' }];

function semaine(equipe: string, absences: boolean): SemaineDEquipe {
  const membre = (intervenant: string, type: string | null) => ({
    intervenant, statut: type ? 'ABSENT' as const : 'DISPONIBLE' as const, libelleStatut: type ? 'Absent' : 'Disponible',
    disponibles: [], absences: type ? [{ type, debut: '08:00', fin: '16:00' }] : [],
  });
  return {
    equipe: EQUIPES.find((une) => une.identifiant === equipe)!, fuseau: 'America/Toronto', du: '2026-11-30', au: '2026-12-06',
    jours: [
      { date: '2026-11-30', libelle: 'lundi', disponibles: 1,
        membres: [membre('inf.tremblay', absences ? 'Maladie' : null), membre('inf.roy', null)] },
      { date: '2026-12-01', libelle: 'mardi', disponibles: 0,
        membres: [membre('inf.tremblay', absences ? 'Maladie' : null), membre('inf.roy', absences ? 'Formation' : null)] },
    ],
  };
}

/** US-576 (maquette E10 ⑦) : les absences de la semaine et les gestes de continuité, chacun selon l'offre. */
describe('Absences et continuité', () => {
  let offerts: Set<string>;
  let horaires: jasmine.SpyObj<ServiceHoraires>;
  let interfaces: jasmine.SpyObj<ServiceInterfaces>;

  beforeEach(() => {
    offerts = new Set(['/disponibilites-de-l-equipe', '/continuite', '/changements-de-situation']);
    horaires = jasmine.createSpyObj<ServiceHoraires>('ServiceHoraires', ['equipes', 'semaineDEquipe']);
    horaires.equipes.and.resolveTo(EQUIPES);
    horaires.semaineDEquipe.and.callFake((equipe) => Promise.resolve(semaine(equipe, equipe === 'e-1')));
    interfaces = jasmine.createSpyObj<ServiceInterfaces>('ServiceInterfaces', ['changements']);
    interfaces.changements.and.resolveTo([{}, {}] as never);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceHoraires, useValue: horaires },
        { provide: ServiceInterfaces, useValue: interfaces },
        { provide: NavigationOfferte, useValue: { estOffert: (chemin: string) => offerts.has(chemin) } },
      ],
    });
  });

  async function monter(): Promise<ComponentFixture<AbsencesEtContinuite>> {
    const fixture = TestBed.createComponent(AbsencesEtContinuite);
    fixture.detectChanges();
    await stabiliser(fixture);
    return fixture;
  }

  async function stabiliser(fixture: ComponentFixture<AbsencesEtContinuite>): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  function page(fixture: ComponentFixture<AbsencesEtContinuite>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function textes(fixture: ComponentFixture<AbsencesEtContinuite>, selecteur: string): string[] {
    return [...page(fixture).querySelectorAll(selecteur)].map((element) => element.textContent!.replace(/\s+/g, ' ').trim());
  }

  it('les absences de la semaine, par intervenant, chacun avec « Remplacer … »; puis les gestes et le nombre à décider', async () => {
    const fixture = await monter();

    expect(page(fixture).querySelector('h2')?.textContent).toBe('Absences et continuité');
    expect(horaires.semaineDEquipe).toHaveBeenCalledWith('e-1');
    expect(page(fixture).querySelector('h3')?.textContent).toBe('Absences de la semaine du 2026-11-30 au 2026-12-06');
    expect(textes(fixture, '.liste > li > p')).toEqual(['inf.tremblay', 'inf.roy']);
    expect(textes(fixture, '.liste ul li')).toEqual([
      'lundi : absence (Maladie), 08:00 – 16:00', 'mardi : absence (Maladie), 08:00 – 16:00',
      'mardi : absence (Formation), 08:00 – 16:00',
    ]);
    expect(textes(fixture, '.liste a')).toEqual(['Remplacer inf.tremblay', 'Remplacer inf.roy']);
    // US-584 : « Remplacer » ouvre la continuité sur l'intervenant, avec la voie que propose le seuil de son absence.
    expect([...page(fixture).querySelectorAll('.liste a')].map((lien) => lien.getAttribute('href')))
      .toEqual(['/continuite?intervenant=inf.tremblay', '/continuite?intervenant=inf.roy']);
    expect(textes(fixture, '.gestes a')).toEqual([
      'Transférer une charge', 'Suspendre des services', 'Changements de situation à décider : 2',
    ]);
    expect(interfaces.changements).toHaveBeenCalledWith(true);
  });

  it('changer d’équipe relit sa semaine; sans absence, le dit', async () => {
    const fixture = await monter();
    const choix = page(fixture).querySelector<HTMLSelectElement>('#absences-equipe')!;
    expect(page(fixture).querySelector('label[for="absences-equipe"]')?.textContent).toBe('Équipe');
    choix.value = 'e-2';
    choix.dispatchEvent(new Event('change'));
    await stabiliser(fixture);
    expect(horaires.semaineDEquipe).toHaveBeenCalledWith('e-2');
    expect(textes(fixture, '.liste > li')).toEqual(['Aucune absence dans l’équipe cette semaine.']);
  });

  it('pendant la lecture, « Chargement… » et aria-busy', async () => {
    let resoudre: (equipes: typeof EQUIPES) => void = () => undefined;
    horaires.equipes.and.returnValue(new Promise((suite) => (resoudre = suite)));
    const fixture = TestBed.createComponent(AbsencesEtContinuite);
    fixture.detectChanges();
    expect(page(fixture).querySelector('.etat')?.textContent).toBe('Chargement…');
    expect(page(fixture).querySelector('.ts-carte__corps')?.getAttribute('aria-busy')).toBe('true');
    resoudre(EQUIPES);
    await stabiliser(fixture);
    expect(page(fixture).querySelector('.ts-carte__corps')?.getAttribute('aria-busy')).toBe('false');
  });

  it('une seule équipe : pas de liste de choix; aucune équipe : le dit', async () => {
    horaires.equipes.and.resolveTo([EQUIPES[0]]);
    let fixture = await monter();
    expect(page(fixture).querySelector('#absences-equipe')).toBeNull();
    expect(textes(fixture, '.liste > li > p')).toEqual(['inf.tremblay', 'inf.roy']);

    horaires.equipes.and.resolveTo([]);
    fixture = await monter();
    expect(textes(fixture, '.etat')).toEqual(['Aucune équipe à suivre.']);
  });

  it('équipes illisibles : le dit, et « Réessayer » relit les équipes', async () => {
    horaires.equipes.and.rejectWith(new Error('panne'));
    const fixture = await monter();
    expect(page(fixture).querySelector('[role="alert"]')?.textContent).toBe('Les absences de l’équipe n’ont pas pu être lues.');
    horaires.equipes.and.resolveTo(EQUIPES);
    page(fixture).querySelector<HTMLButtonElement>('.ts-bouton')!.click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('[role="alert"]')).toBeNull();
    expect(textes(fixture, '.liste > li > p')).toEqual(['inf.tremblay', 'inf.roy']);
  });

  it('semaine illisible : « Réessayer » relit la semaine seule', async () => {
    horaires.semaineDEquipe.and.rejectWith(new Error('panne'));
    const fixture = await monter();
    expect(page(fixture).querySelector('[role="alert"]')).not.toBeNull();
    horaires.semaineDEquipe.and.callFake((equipe) => Promise.resolve(semaine(equipe, true)));
    page(fixture).querySelector<HTMLButtonElement>('.ts-bouton')!.click();
    await stabiliser(fixture);
    expect(horaires.equipes).toHaveBeenCalledTimes(1);
    expect(textes(fixture, '.liste a')).toEqual(['Remplacer inf.tremblay', 'Remplacer inf.roy']);
  });

  it('nombre de changements illisible : le lien reste, sans nombre', async () => {
    interfaces.changements.and.rejectWith(new Error('panne'));
    const fixture = await monter();
    expect(textes(fixture, '.gestes a').at(-1)).toBe('Changements de situation à décider');
  });

  it('chaque partie suit l’offre de son écran', async () => {
    offerts = new Set(['/changements-de-situation']);
    let fixture = await monter();
    expect(horaires.equipes).not.toHaveBeenCalled();
    expect(page(fixture).querySelector('h3')).toBeNull();
    expect(textes(fixture, '.gestes a')).toEqual(['Changements de situation à décider : 2']);

    offerts = new Set(['/disponibilites-de-l-equipe']);
    interfaces.changements.calls.reset();
    fixture = await monter();
    expect(interfaces.changements).not.toHaveBeenCalled();
    expect(page(fixture).querySelector('.gestes')).toBeNull();
    expect(textes(fixture, '.liste a')).withContext('sans continuité, aucun « Remplacer »').toEqual([]);
  });

  it('regroupe les absences par intervenant, dans l’ordre des jours', () => {
    expect(absencesParIntervenant(semaine('e-1', false))).toEqual([]);
    expect(absencesParIntervenant(semaine('e-1', true)).map((absent) => [absent.intervenant, absent.jours.length]))
      .toEqual([['inf.tremblay', 2], ['inf.roy', 1]]);
  });
});
