import { ComponentFixture, TestBed } from '@angular/core/testing';

import { SemaineDEquipe, ServiceHoraires } from './service-horaires';
import { DisponibilitesDeLEquipe } from './disponibilites-de-l-equipe';

const EQUIPES = [{ identifiant: 'e-1', libelle: 'SAD Gaspé-Nord' }, { identifiant: 'e-2', libelle: 'SAD Gaspé-Sud' }];

function semaine(du: string, avecMembres = true): SemaineDEquipe {
  return {
    equipe: EQUIPES[0], fuseau: 'America/Toronto', du, au: '2026-12-06',
    jours: [{
      date: du, libelle: 'lundi', disponibles: 1,
      membres: avecMembres ? [
        { intervenant: 'inf.roy', statut: 'DISPONIBLE', libelleStatut: 'Disponible',
          disponibles: [{ debut: '08:00', fin: '16:00' }], absences: [] },
        { intervenant: 'inf.tremblay', statut: 'ABSENT', libelleStatut: 'Absent',
          disponibles: [], absences: [{ type: 'Maladie', debut: '00:00', fin: '24:00' }] },
      ] : [],
    }],
  };
}

/** Disponibilités de l'équipe : la semaine, jour par jour, membre par membre (critère 5.1, ADR-0033). */
describe('Disponibilités de l’équipe', () => {
  let service: jasmine.SpyObj<ServiceHoraires>;
  let fixture: ComponentFixture<DisponibilitesDeLEquipe>;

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

  async function choisir(equipe: string): Promise<void> {
    const choix = page().querySelector<HTMLSelectElement>('#equipe-semaine')!;
    choix.value = equipe;
    choix.dispatchEvent(new Event('change'));
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement {
    return [...page().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === texte)!;
  }

  async function monter(): Promise<void> {
    fixture = TestBed.createComponent(DisponibilitesDeLEquipe);
    fixture.detectChanges();
    await stabiliser();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceHoraires>('ServiceHoraires', ['equipes', 'semaineDEquipe']);
    service.equipes.and.resolveTo(EQUIPES);
    service.semaineDEquipe.and.callFake((_equipe, lundi) => Promise.resolve(semaine(lundi ?? '2026-11-30')));
    TestBed.configureTestingModule({ providers: [{ provide: ServiceHoraires, useValue: service }] });
  });

  it('sans équipe choisie, invite à en choisir une, sans boutons de semaine', async () => {
    await monter();
    expect(textes('#equipe-semaine option')).toEqual(['— Choisissez une équipe —', 'SAD Gaspé-Nord', 'SAD Gaspé-Sud']);
    expect(textes('.vide')).toEqual(['Choisissez une équipe pour voir sa semaine.']);
    expect(page().querySelectorAll('.barre button').length).toBe(0);
  });

  it('une équipe choisie montre sa semaine : chaque membre, son statut, ses heures et ses absences', async () => {
    await monter();
    await choisir('e-1');
    expect(service.semaineDEquipe).toHaveBeenCalledWith('e-1', undefined);
    expect(textes('.totaux')).toEqual(['Du 2026-11-30 au 2026-12-06 · heures du fuseau America/Toronto']);
    expect(page().querySelector('ol.jours')?.getAttribute('aria-label')).toBe('Jours de la semaine de SAD Gaspé-Nord');
    expect(textes('.jour__titre')).toEqual(['lundi — 1 disponible(s) sur 2']);
    expect(page().querySelector('ul.membres')?.getAttribute('aria-label')).toBe('Membres, lundi');
    expect(textes('.membres .ligne__titre')).toEqual(['inf.roy', 'inf.tremblay']);
    expect(textes('.membres .statut')).toEqual(['Disponible', 'Absent']);
    expect(textes('.membres .detail')).toEqual([
      'Heures disponibles : 08:00 – 16:00', 'Heures disponibles : aucune', 'Absence (Maladie) : 00:00 – 24:00',
    ]);
  });

  it('change de semaine à partir du lundi affiché; « Cette semaine » revient à la semaine courante', async () => {
    await monter();
    await choisir('e-1');
    bouton('Semaine suivante').click();
    await stabiliser();
    expect(service.semaineDEquipe).toHaveBeenCalledWith('e-1', '2026-12-07');
    bouton('Semaine précédente').click();
    await stabiliser();
    expect(service.semaineDEquipe).toHaveBeenCalledWith('e-1', '2026-11-30');
    service.semaineDEquipe.calls.reset();
    bouton('Cette semaine').click();
    await stabiliser();
    expect(service.semaineDEquipe).toHaveBeenCalledOnceWith('e-1', undefined);
  });

  it('une équipe sans membre le dit', async () => {
    service.semaineDEquipe.and.resolveTo(semaine('2026-11-30', false));
    await monter();
    await choisir('e-1');
    expect(textes('.membres .vide')).toEqual(['Cette équipe n\'a aucun membre.']);
  });

  it('revenir à « Choisissez » ou une semaine illisible efface la semaine', async () => {
    await monter();
    await choisir('e-1');
    await choisir('');
    expect(textes('.vide')).toEqual(['Choisissez une équipe pour voir sa semaine.']);
    service.semaineDEquipe.and.rejectWith(new Error('panne'));
    await choisir('e-2');
    expect(page().querySelector('ol.jours')).toBeNull();
    expect(textes('.vide')).toEqual(['Choisissez une équipe pour voir sa semaine.']);
  });

  it('des équipes illisibles laissent la liste vide', async () => {
    service.equipes.and.rejectWith(new Error('panne'));
    await monter();
    expect(textes('#equipe-semaine option')).toEqual(['— Choisissez une équipe —']);
  });
});
