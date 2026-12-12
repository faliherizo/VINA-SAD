import { ComponentFixture, TestBed } from '@angular/core/testing';

import { EQUIPE } from './agenda-d-essai.spec';
import { PlanificationDUneIntervention } from './planification-d-une-intervention';
import { ServicePlanification } from './service-planification';

const CHOIX = (id: string, libelle: string) => ({ id, code: id.toUpperCase(), libelle, active: true }) as never;

/** US-575 (maquette E09 ⑦) : planifier une intervention — trois groupes, dans le flux, lieu proposé, récurrence. */
describe('Planification d’une intervention', () => {
  let service: jasmine.SpyObj<ServicePlanification>;
  let fixture: ComponentFixture<PlanificationDUneIntervention>;
  let planifiees: string[];
  let fermetures: number;

  beforeEach(async () => {
    service = jasmine.createSpyObj<ServicePlanification>('ServicePlanification',
      ['planifier', 'suggererDesUsagers', 'lieuParDefaut']);
    TestBed.configureTestingModule({ providers: [{ provide: ServicePlanification, useValue: service }] });
    fixture = TestBed.createComponent(PlanificationDUneIntervention);
    fixture.componentRef.setInput('equipes', [EQUIPE]);
    fixture.componentRef.setInput('modes', [CHOIX('m-1', 'Visite à domicile')]);
    fixture.componentRef.setInput('services', [CHOIX('s-1', 'Soins infirmiers')]);
    fixture.componentRef.setInput('priorites', [CHOIX('p-1', 'Urgente')]);
    fixture.componentRef.setInput('competences', [CHOIX('c-1', 'Permis de conduire')]);
    planifiees = [];
    fermetures = 0;
    fixture.componentInstance.planifiee.subscribe((message) => planifiees.push(message));
    fixture.componentInstance.fermer.subscribe(() => fermetures++);
    fixture.autoDetectChanges();
    await stabiliser();
  });

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
    }
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const champ = <T extends HTMLElement>(id: string) => page().querySelector<T>(`#${id}`)!;

  async function saisir(id: string, valeur: string, evenement = 'input'): Promise<void> {
    const element = champ<HTMLInputElement>(id);
    element.value = valeur;
    element.dispatchEvent(new Event(evenement));
    await stabiliser();
  }

  async function choisir(id: string, valeur: string): Promise<void> {
    const liste = champ<HTMLSelectElement>(id);
    liste.value = [...liste.options].find((option) => option.value.endsWith(valeur))!.value;
    liste.dispatchEvent(new Event('change'));
    await stabiliser();
  }

  /** La combobox attend 250 ms que la frappe s'arrête avant de chercher. */
  async function laisserPasserLaPauseDeFrappe(): Promise<void> {
    await new Promise((fin) => setTimeout(fin, 300));
    await stabiliser();
  }

  /** US-635 : l'usager se choisit dans les suggestions, dès trois caractères. */
  async function choisirLUsager(saisie: string): Promise<void> {
    await saisir('plan-usager', saisie);
    await laisserPasserLaPauseDeFrappe();
    champ('plan-usager-suggestion-0').click();
    await stabiliser();
  }

  async function cocher(nom: string): Promise<void> {
    page().querySelector<HTMLInputElement>(`input[name="${nom}"]`)!.click();
    await stabiliser();
  }

  it('trois groupes nommés, Quoi, Pour qui et où, Quand; le focus au premier champ', () => {
    const legendes = [...page().querySelectorAll('legend')].map((legende) => legende.textContent?.trim());
    expect(legendes).toEqual(['Quoi', 'Compétences requises', 'Pour qui et où', 'Quand', 'Récurrence']);
    expect(document.activeElement).toBe(champ('plan-equipe'));
    expect(page().querySelector('form')?.getAttribute('aria-label')).toBe('Planifier une intervention');
  });

  it('mode, service et priorité s’ouvrent sur « Choisissez » : rien d’affiché qui ne soit retenu', () => {
    for (const id of ['plan-mode', 'plan-service', 'plan-priorite']) {
      const liste = champ<HTMLSelectElement>(id);
      expect(liste.value).withContext(id).toBe('');
      expect(liste.selectedOptions[0].textContent?.trim()).withContext(id).toBe('— Choisissez —');
    }
  });

  it('planifie une série hebdomadaire, compétence requise, lieu proposé d’après le milieu de vie', async () => {
    service.suggererDesUsagers.and.resolveTo([{ valeur: 'u-1', libelle: 'Tremblay, Louise', details: '1948-03-12' }]);
    service.lieuParDefaut.and.resolveTo({ usager: 'u-1', jour: '2026-12-01', milieu: 'RPA des Pins',
      adresse: '300, boulevard de Gaspé', depuis: '2026-01-15' });
    service.planifier.and.resolveTo({ identifiant: 'i-1', recurrence: '', regleRfc5545: null, occurrences: [] });

    await choisir('plan-equipe', 'e-1');
    await choisir('plan-mode', 'm-1');
    await choisir('plan-service', 's-1');
    await choisir('plan-priorite', 'p-1');
    await cocher('requise-C-1');
    await cocher('requise-C-1');
    await cocher('requise-C-1');
    await saisir('plan-usager', 'Tr');
    await laisserPasserLaPauseDeFrappe();
    expect(service.suggererDesUsagers).not.toHaveBeenCalled();
    expect(champ('plan-usager-etat').textContent).toContain('au moins 3 caractères');
    await saisir('plan-jour', '2026-12-01');
    await choisirLUsager('Tre');
    expect(service.suggererDesUsagers).toHaveBeenCalledWith('Tre');
    expect(champ<HTMLInputElement>('plan-usager').value).withContext('le nom se lit, non l’identifiant').toBe('Tremblay, Louise');
    expect(service.lieuParDefaut).toHaveBeenCalledWith('u-1', '2026-12-01');
    expect(champ<HTMLInputElement>('plan-lieu').value).toBe('300, boulevard de Gaspé');
    expect(champ('plan-lieu').getAttribute('aria-describedby')).toBe('aide-plan-lieu');
    expect(champ('aide-plan-lieu').textContent).toContain('RPA des Pins');

    await choisir('plan-frequence', 'HEBDOMADAIRE');
    await saisir('plan-intervalle', '2');
    await saisir('plan-nombre', '4');
    await cocher('jour-TUESDAY');
    expect([...page().querySelectorAll('legend')].map((legende) => legende.textContent?.trim())).toContain('Jours de la semaine');
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();

    expect(service.planifier).toHaveBeenCalledWith(jasmine.objectContaining({
      equipe: 'e-1', usager: 'u-1', mode: 'm-1', service: 's-1', priorite: 'p-1', lieu: '300, boulevard de Gaspé',
      dureeMinutes: 45, premierJour: '2026-12-01', competences: ['c-1'],
      recurrence: { frequence: 'HEBDOMADAIRE', intervalle: 2, jours: ['TUESDAY'], jusquAu: null, nombre: 4 },
    }));
    expect(planifiees).toEqual(['Intervention planifiée.']);
  });

  it('sans usager : rencontre sans lieu proposé; jusqu’à une date; un lieu saisi à la main reste', async () => {
    service.planifier.and.resolveTo({ identifiant: 'i-1', recurrence: '', regleRfc5545: null, occurrences: [] });
    service.lieuParDefaut.and.resolveTo({ usager: 'u-1', jour: '2026-12-01', adresse: null });
    service.suggererDesUsagers.and.resolveTo([{ valeur: 'u-1', libelle: 'Tremblay, Louise' }]);
    await saisir('plan-lieu', 'CLSC de Gaspé');
    await choisirLUsager('Tre');
    expect(service.lieuParDefaut).toHaveBeenCalledWith('u-1', undefined);
    expect(champ<HTMLInputElement>('plan-lieu').value).toBe('CLSC de Gaspé');
    expect(champ('aide-plan-lieu')).toBeNull();

    await choisir('plan-frequence', 'QUOTIDIENNE');
    await saisir('plan-jusqu-au', '2026-12-10');
    expect(page().querySelector('input[name="jour-MONDAY"]')).toBeNull();
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
    expect(service.planifier.calls.mostRecent().args[0].recurrence)
      .toEqual({ frequence: 'QUOTIDIENNE', intervalle: 1, jours: [], jusquAu: '2026-12-10', nombre: null });

    await choisir('plan-frequence', '');
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
    expect(service.planifier.calls.mostRecent().args[0].recurrence).toBeNull();
  });

  it('les refus : recherche, lieu proposé et planification laissés à l’intercepteur, saisie conservée; Fermer', async () => {
    service.suggererDesUsagers.and.rejectWith(new Error('refus'));
    await saisir('plan-usager', 'Tre');
    await laisserPasserLaPauseDeFrappe();
    expect(page().querySelectorAll('#plan-usager-suggestions [role="option"]').length).toBe(0);
    expect(champ('plan-usager-etat').textContent).toContain('La recherche n’a pas abouti');

    service.suggererDesUsagers.and.resolveTo([{ valeur: 'u-1', libelle: 'Tremblay, Louise' }]);
    service.lieuParDefaut.and.rejectWith(new Error('refus'));
    await choisirLUsager('Trem');
    expect(champ<HTMLInputElement>('plan-lieu').value).toBe('');
    // Une saisie reprise après le choix ne désigne plus personne : l'usager retenu s'efface.
    await saisir('plan-usager', 'Tremblay, Lou');
    await saisir('plan-usager', 'Tremblay, Lo');
    expect(service.lieuParDefaut).toHaveBeenCalledTimes(1);

    await saisir('plan-lieu', 'En ligne');
    service.planifier.and.rejectWith(new Error('refus'));
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
    expect(planifiees).toEqual([]);
    expect(service.planifier.calls.mostRecent().args[0].usager).toBeNull();
    expect(champ<HTMLInputElement>('plan-lieu').value).toBe('En ligne');

    [...page().querySelectorAll<HTMLButtonElement>('button')].find((bouton) => bouton.textContent?.trim() === 'Fermer')!.click();
    expect(fermetures).toBe(1);
  });
});
