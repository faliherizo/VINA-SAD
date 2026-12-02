import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { JoursVises, PropositionsDeContinuite } from './propositions-de-continuite';
import { PropositionDeContinuite, ServiceContinuite } from './service-continuite';

const affiche = (id: string, libelle: string) => ({ id, code: id.toUpperCase(), libelle });

const LONGUE: PropositionDeContinuite = {
  absence: 'a-1', intervenant: 'inf.tremblay', type: affiche('vacances', 'Vacances'), du: '2026-12-01',
  au: '2026-12-11', jours: 11, seuil: 5, voie: 'TRANSFERT_TEMPORAIRE', reaffecterDu: '2026-12-02',
  reaffecterAu: '2026-12-02', transfererDu: '2026-12-03', transfererAu: '2026-12-11',
};
const A_VENIR: PropositionDeContinuite = { ...LONGUE, absence: 'a-3', reaffecterDu: null, reaffecterAu: null };
const COURTE: PropositionDeContinuite = {
  ...LONGUE, absence: 'a-2', type: affiche('maladie', 'Maladie'), du: '2026-12-15', au: '2026-12-16', jours: 2,
  voie: 'REAFFECTATION_A_L_OCCURRENCE', reaffecterDu: '2026-12-15', reaffecterAu: '2026-12-16', transfererDu: null,
  transfererAu: null,
};

@Component({
  imports: [PropositionsDeContinuite],
  template: `<ts-propositions-de-continuite [intervenant]="intervenant()" (preparerLeTransfert)="transferts.push($event)"
                                            (reaffecter)="reaffectations.push($event)" />`,
})
class Hote {
  readonly intervenant = signal('inf.tremblay');
  readonly transferts: JoursVises[] = [];
  readonly reaffectations: JoursVises[] = [];
}

/** Propositions de continuité selon le seuil du type d'absence (US-584, critères 2.7, 5.5, 5.12). */
describe('Propositions de continuité', () => {
  let service: jasmine.SpyObj<ServiceContinuite>;
  let fixture: ComponentFixture<Hote>;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...page().querySelectorAll(selecteur)].map((element) => element.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (texte: string): HTMLButtonElement =>
    [...page().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === texte)!;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  async function monter(): Promise<void> {
    fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
    await stabiliser();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceContinuite>('ServiceContinuite', ['propositions']);
    service.propositions.and.resolveTo([LONGUE, A_VENIR, COURTE]);
    TestBed.configureTestingModule({ providers: [{ provide: ServiceContinuite, useValue: service }] });
  });

  it('dit chaque absence, sa durée, le seuil de son type et la voie proposée', async () => {
    await monter();
    expect(service.propositions).toHaveBeenCalledWith('inf.tremblay');
    expect(textes('.ligne__titre')).toEqual([
      'Vacances du 2026-12-01 au 2026-12-11 : 11 jour(s), seuil du type 5 jour(s)',
      'Vacances du 2026-12-01 au 2026-12-11 : 11 jour(s), seuil du type 5 jour(s)',
      'Maladie du 2026-12-15 au 2026-12-16 : 2 jour(s), seuil du type 5 jour(s)',
    ]);
    expect(textes('.ligne__principal .detail')).toEqual([
      'Au-delà du seuil : transfert temporaire de la charge proposé du 2026-12-03 au 2026-12-11. '
        + 'Aujourd’hui reste traité intervention par intervention.',
      'Au-delà du seuil : transfert temporaire de la charge proposé du 2026-12-03 au 2026-12-11.',
      'Jusqu’au seuil : réaffectation intervention par intervention proposée.',
    ]);
    expect(textes('section > p.detail')).toEqual([
      'Une proposition ne fait rien : vous confirmez le transfert ou chaque remplacement.',
    ]);
    expect(page().querySelector('section')!.getAttribute('aria-busy')).toBe('false');
  });

  it('émet les jours du transfert ou de la réaffectation choisis, sans rien faire', async () => {
    await monter();
    bouton('Préparer le transfert temporaire de inf.tremblay du 2026-12-03 au 2026-12-11').click();
    bouton('Lister les interventions de inf.tremblay du 2026-12-15 au 2026-12-16').click();
    bouton('Lister les interventions de inf.tremblay du 2026-12-02 au 2026-12-02').click();
    const hote = fixture.componentInstance;
    expect(hote.transferts).toEqual([{ intervenant: 'inf.tremblay', du: '2026-12-03', au: '2026-12-11' }]);
    expect(hote.reaffectations).toEqual([
      { intervenant: 'inf.tremblay', du: '2026-12-15', au: '2026-12-16' },
      { intervenant: 'inf.tremblay', du: '2026-12-02', au: '2026-12-02' },
    ]);
  });

  it('sans absence, le dit, sans note de confirmation', async () => {
    service.propositions.and.resolveTo([]);
    await monter();
    expect(textes('li')).toEqual(['Aucune absence en cours ou à venir d’ici trois mois.']);
    expect(textes('section > p.detail')).toEqual([]);
  });

  it('une lecture en échec le dit, et « Réessayer » relit', async () => {
    service.propositions.and.rejectWith(new Error('panne'));
    await monter();
    expect(textes('[role="alert"]')).toEqual(['Les absences n’ont pas pu être lues.']);
    service.propositions.and.resolveTo([COURTE]);
    bouton('Réessayer').click();
    await stabiliser();
    expect(textes('.ligne__titre')).toHaveSize(1);
  });

  it('relit quand l’intervenant change, et dit la lecture en cours', async () => {
    await monter();
    let terminer: (valeur: PropositionDeContinuite[]) => void = () => undefined;
    service.propositions.and.returnValue(new Promise((suite) => { terminer = suite; }));
    fixture.componentInstance.intervenant.set('inf.roy');
    fixture.detectChanges();
    await new Promise((suite) => setTimeout(suite));
    fixture.detectChanges();
    expect(textes('h3')).toEqual(['Absences de inf.roy et continuité proposée']);
    expect(textes('p.detail')).toEqual(['Lecture des absences…']);
    terminer([]);
    await stabiliser();
    expect(service.propositions).toHaveBeenCalledWith('inf.roy');
  });
});
