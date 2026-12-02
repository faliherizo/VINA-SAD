import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChargeDeTravail, Heures, ServiceCharges } from './service-charges';
import { ChargeDeTravailEcran } from './charge-de-travail';

function heures(minutesPlanifiees: number, minutesRealisees: number, taux: number, activites: number): Heures {
  return { minutesPlanifiees, minutesRealisees, ecartMinutes: minutesRealisees - minutesPlanifiees, tauxDeRealisation: taux,
    activites, directesPlanifiees: Math.round(minutesPlanifiees / 2), directesRealisees: Math.round(minutesRealisees / 2) };
}

function charge(du: string, au: string, complet = true): ChargeDeTravail {
  return {
    du, au, equipe: complet ? 'e-1' : null, territoire: null, mode: null,
    equipes: [{ id: 'e-1', libelle: 'SAD Gaspé-Nord' }, { id: 'e-2', libelle: 'SAD Gaspé-Sud' }],
    territoires: [{ id: 'T-01', libelle: 'Gaspé' }],
    modes: [{ id: 'domicile', libelle: 'Visite à domicile' }],
    deLEquipe: heures(600, 480, 80, 10),
    nonAssignees: heures(0, 0, -1, 0),
    intervenants: complet ? [
      { intervenant: 'inf.roy', membre: true, heures: heures(300, 315, 105, 6) },
      { intervenant: 'inf.remplacante', membre: false, heures: heures(120, 45, 37, 2) },
    ] : [],
    parMode: complet ? [{ mode: { id: 'domicile', libelle: 'Visite à domicile' }, heures: heures(600, 480, 80, 10) }] : [],
  };
}

/** Charge de travail d'une équipe : planifié contre réalisé, par intervenant et par type d'activité (critère 5.9). */
describe('Charge de travail', () => {
  let service: jasmine.SpyObj<ServiceCharges>;
  let fixture: ComponentFixture<ChargeDeTravailEcran>;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...page().querySelectorAll(selecteur)].map((element) => element.textContent!.replace(/\s+/g, ' ').trim());

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  async function saisir(selecteur: string, valeur: string): Promise<void> {
    const champ = page().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stabiliser();
  }

  async function monter(): Promise<void> {
    fixture = TestBed.createComponent(ChargeDeTravailEcran);
    fixture.detectChanges();
    await stabiliser();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceCharges>('ServiceCharges', ['travail']);
    service.travail.and.callFake((filtres) => Promise.resolve(charge(filtres.du ?? '2026-11-01', filtres.au ?? '2026-11-30')));
    TestBed.configureTestingModule({ providers: [{ provide: ServiceCharges, useValue: service }] });
  });

  it('à l’ouverture, lit la période par défaut, en reprend l’équipe et les dates, et l’annonce', async () => {
    await monter();
    expect(service.travail).toHaveBeenCalledWith(
      { equipe: undefined, du: undefined, au: undefined, territoire: undefined, mode: undefined });
    expect(page().querySelector<HTMLSelectElement>('#travail-equipe')!.value).toBe('e-1');
    expect(page().querySelector<HTMLInputElement>('#travail-du')!.value).toBe('2026-11-01');
    expect(page().querySelector<HTMLInputElement>('#travail-au')!.value).toBe('2026-11-30');
    expect(textes('#travail-territoire option')).toEqual(['Tous les territoires', 'Gaspé']);
    expect(textes('#travail-mode option')).toEqual(['Tous les types', 'Visite à domicile']);
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Charge de travail du 2026-11-01 au 2026-11-30 affichée.');
    expect(textes('.totaux')).toEqual([
      'Du 2026-11-01 au 2026-11-30 — équipe : 10 h planifiées, 8 h réalisées (80 %), 10 activité(s); directes avec '
      + 'l\'usager : 5 h planifiées, 4 h réalisées. Activités sans intervenant assigné : 0 min planifiées, 0 min réalisées '
      + '(—), 0 activité(s); directes avec l\'usager : 0 min planifiées, 0 min réalisées.',
    ]);
  });

  it('montre chaque intervenant — hors équipe signalé — et chaque type d’activité', async () => {
    await monter();
    const lignes = [...page().querySelectorAll('tbody tr')].map((tr) =>
      [...tr.children].map((cellule) => cellule.textContent!.replace(/\s+/g, ' ').trim()));
    expect(lignes).toEqual([
      ['inf.roy', '5 h', '5 h 15', '15 min', '105 %', '2 h 30', '2 h 38', '6'],
      ['inf.remplacante (hors équipe)', '2 h', '45 min', '−1 h 15', '37 %', '1 h', '23 min', '2'],
    ]);
    expect(textes('[aria-label="Heures par type d\'activité"] .ligne__titre')).toEqual(['Visite à domicile']);
    expect(textes('[aria-label="Heures par type d\'activité"] .detail')[0]).toContain('10 h planifiées, 8 h réalisées (80 %)');
  });

  it('sans intervenant ni activité, le dit; « Afficher » envoie les filtres choisis', async () => {
    service.travail.and.resolveTo(charge('2026-10-01', '2026-10-31', false));
    await monter();
    expect(textes('tbody td')).toEqual(['Aucun intervenant dans cette équipe.']);
    expect(textes('li.vide')).toEqual(['Aucune activité sur cette période.']);
    expect(page().querySelector<HTMLSelectElement>('#travail-equipe')!.value).withContext('aucune équipe retenue').toBe('');

    await saisir('#travail-equipe', 'e-2');
    await saisir('#travail-du', '2026-10-01');
    await saisir('#travail-au', '2026-10-15');
    await saisir('#travail-territoire', 'T-01');
    await saisir('#travail-mode', 'domicile');
    page().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await stabiliser();
    expect(service.travail).toHaveBeenCalledWith(
      { equipe: 'e-2', du: '2026-10-01', au: '2026-10-15', territoire: 'T-01', mode: 'domicile' });
  });

  it('un refus du serveur est dit en clair, puis effacé à la lecture suivante', async () => {
    service.travail.and.rejectWith(new HttpErrorResponse({ status: 422,
      error: { detail: 'La période ne peut dépasser 92 jours.' } }));
    await monter();
    expect(page().querySelector('[role="alert"]')?.textContent).toBe('La période ne peut dépasser 92 jours.');
    expect(page().querySelector('#titre-intervenants')).toBeNull();

    service.travail.and.rejectWith(new HttpErrorResponse({ status: 403 }));
    page().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await stabiliser();
    expect(page().querySelector('[role="alert"]')?.textContent).toBe('Vous n’avez pas la permission de faire ce geste.');

    service.travail.and.resolveTo(charge('2026-11-01', '2026-11-30'));
    page().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await stabiliser();
    expect(page().querySelector('[role="alert"]')).toBeNull();
  });
});
