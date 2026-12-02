import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Notifications } from '../../noyau/notifications';
import { Absence, ExceptionDHoraire, Horaire, IntervenantGere, ServiceHoraires, VersionDHoraire } from './service-horaires';
import { Horaires } from './horaires';

const MALADIE = { id: 'maladie', code: 'MALADIE', libelle: 'Maladie', active: true };

const INTERVENANTS: IntervenantGere[] = [
  { identifiant: 'inf.roy', equipes: ['SAD Nord', 'SAD Sud'],
    portDAttache: { code: 'p-1', libelle: 'CLSC Gaspé', codeTerritoire: 'T-01' } },
  { identifiant: 'inf.gagnon', equipes: [], portDAttache: null },
];

const SECTEURS = [
  { code: 'T-01', libelle: 'Gaspé', pointsDeService: 2, actif: true },
  { code: 'T-02', libelle: 'Percé', pointsDeService: 1, actif: true },
];

const EN_VIGUEUR: VersionDHoraire = {
  identifiant: 'v-2', version: 2, dateEffet: '2026-11-01', auteur: 'chef.cote', consigneA: '2026-10-20',
  statut: 'EN_VIGUEUR', libelleStatut: 'En vigueur',
  quarts: [
    { jour: 'MONDAY', libelleJour: 'Lundi',
      plage: { debut: '08:00', fin: '16:00', finLeLendemain: false, pauses: [{ debut: '12:00', fin: '12:30' }] } },
    { jour: 'FRIDAY', libelleJour: 'Vendredi', plage: { debut: '22:00', fin: '06:00', finLeLendemain: true, pauses: [] } },
  ],
  secteurs: [{ code: 'T-01', libelle: 'Gaspé', actif: true }],
};
const REMPLACEE: VersionDHoraire = { ...EN_VIGUEUR, identifiant: 'v-1', version: 1, statut: 'REMPLACEE',
  libelleStatut: 'Remplacée', dateEffet: '2026-01-01', quarts: [], secteurs: [] };

const EXCEPTION: ExceptionDHoraire = { identifiant: 'x-1', date: '2026-12-24', plages: [], motif: 'Veille de Noël',
  auteur: 'chef.cote', annulee: false, motifAnnulation: null };
const EXCEPTION_ANNULEE: ExceptionDHoraire = { identifiant: 'x-2', date: '2026-12-31',
  plages: [{ debut: '08:00', fin: '12:00', finLeLendemain: false, pauses: [] }], motif: 'Demi-journée', auteur: 'chef.cote',
  annulee: true, motifAnnulation: 'Changement' };
const ABSENCE: Absence = { identifiant: 'a-1', intervenant: 'inf.roy', type: MALADIE, debut: '2026-12-01T00:00',
  fin: '2026-12-02T00:00', periode: '1er décembre', motif: 'Grippe', declareePar: 'chef.cote', annulee: false,
  motifAnnulation: null };
const ABSENCE_ANNULEE: Absence = { ...ABSENCE, identifiant: 'a-2', motif: null, annulee: true, motifAnnulation: 'Erreur' };

function horaire(intervenant: string, semaine: string, complet = true): Horaire {
  return {
    intervenant, portDAttache: null, fuseau: 'America/Toronto', semaine, heuresPrevues: '35 h', heuresDisponibles: '28 h',
    jours: [{ date: semaine, libelle: 'Lundi', statut: 'DISPONIBLE', libelleStatut: 'Disponible',
      disponibles: [{ debut: '08:00', fin: '16:00' }], absences: [] }],
    versions: complet ? [EN_VIGUEUR, REMPLACEE] : [],
    exceptions: complet ? [EXCEPTION, EXCEPTION_ANNULEE] : [],
    absences: complet ? [ABSENCE, ABSENCE_ANNULEE] : [],
  };
}

/** Gestion des horaires : version de l'horaire type, exceptions, absences, semaine (critère 5.1, ADR-0033). */
describe('Gestion des horaires', () => {
  let service: jasmine.SpyObj<ServiceHoraires>;
  let fixture: ComponentFixture<Horaires>;
  let succes: jasmine.Spy;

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

  async function saisir(selecteur: string, valeur: string): Promise<void> {
    const champ = page().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stabiliser();
  }

  async function cliquer(element: HTMLElement): Promise<void> {
    element.click();
    await stabiliser();
  }

  async function monter(intervenant?: string): Promise<void> {
    fixture = TestBed.createComponent(Horaires);
    fixture.detectChanges();
    await stabiliser();
    if (intervenant !== undefined) {
      await saisir('#intervenant-gere', intervenant);
    }
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceHoraires>('ServiceHoraires', [
      'intervenants', 'typesDAbsence', 'secteurs', 'horaire', 'fixerLHoraire', 'prevoirUneException', 'declarer',
      'annulerUneException', 'annulerUneAbsence',
    ]);
    service.intervenants.and.resolveTo(INTERVENANTS);
    service.typesDAbsence.and.resolveTo([MALADIE]);
    service.secteurs.and.resolveTo(SECTEURS);
    service.horaire.and.callFake((intervenant, semaine) => Promise.resolve(horaire(intervenant, semaine ?? '2026-11-30')));
    service.fixerLHoraire.and.resolveTo(EN_VIGUEUR);
    service.prevoirUneException.and.resolveTo(EXCEPTION);
    service.declarer.and.resolveTo(ABSENCE);
    service.annulerUneException.and.resolveTo(EXCEPTION_ANNULEE);
    service.annulerUneAbsence.and.resolveTo(ABSENCE_ANNULEE);
    TestBed.configureTestingModule({ providers: [{ provide: ServiceHoraires, useValue: service }] });
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  it('sans intervenant choisi, invite à en choisir un parmi ceux des équipes gérées', async () => {
    await monter();
    expect(textes('#intervenant-gere option')).toEqual(['— Choisissez un intervenant —', 'inf.roy', 'inf.gagnon']);
    expect(textes('p.vide')).toEqual(['Choisissez un intervenant pour gérer son horaire.']);
    expect(page().querySelector('#titre-semaine-geree')).toBeNull();
  });

  it('un intervenant choisi : ses équipes, son port d’attache, sa semaine, ses versions, exceptions et absences', async () => {
    await monter('inf.roy');
    expect(service.horaire).toHaveBeenCalledWith('inf.roy', undefined);
    expect(textes('.aide')).toEqual(['Équipes : SAD Nord, SAD Sud · port d\'attache : CLSC Gaspé (territoire T-01)']);
    expect(page().querySelector('#titre-semaine-geree')?.textContent).toBe('Semaine du 2026-11-30');
    expect(textes('.totaux')).toEqual(['Heures prévues : 35 h · heures disponibles : 28 h']);
    expect(page().querySelector('ts-semaine-de-l-intervenant ol')?.getAttribute('aria-label')).toBe('Semaine de inf.roy');
    expect(textes('[aria-label="Versions de l\'horaire"] .ligne__titre')).toEqual([
      'Version 2 — En vigueur, à compter du 2026-11-01', 'Version 1 — Remplacée, à compter du 2026-01-01',
    ]);
    expect(textes('[aria-label="Versions de l\'horaire"] .detail')).toEqual([
      'Lundi : 08:00 – 16:00, pause 12:00 – 12:30', 'Vendredi : 22:00 – 06:00 (lendemain)', 'Aucun quart régulier.',
    ]);
    expect(textes('[aria-label="Versions de l\'horaire"] .ligne__meta')).toEqual([
      'Secteurs : Gaspé · inscrite par chef.cote', 'Secteurs : aucun · inscrite par chef.cote',
    ]);
    expect(textes('[aria-label="Exceptions"] .ligne__titre')).toEqual(['Exception du 2026-12-24', 'Exception du 2026-12-31 — Annulée']);
    expect(textes('[aria-label="Exceptions"] .ligne__meta')).toEqual([
      'Jour non travaillé · Veille de Noël', '08:00 – 12:00 · Demi-journée', 'Motif de l\'annulation : Changement',
    ]);
    expect(textes('[aria-label="Exceptions"] button')).withContext('l’annulée ne s’annule plus').toEqual(['Annuler']);
    expect(textes('[aria-label="Absences"] .ligne__titre')).toEqual(['Maladie', 'Maladie — Annulée']);
    expect(textes('[aria-label="Absences"] .ligne__meta')).toEqual([
      '1er décembre · déclarée par chef.cote · Grippe', '1er décembre · déclarée par chef.cote',
      'Motif de l\'annulation : Erreur',
    ]);
  });

  it('sans équipe ni port d’attache, le dit; sans version, exception ni absence, chaque liste le dit', async () => {
    service.horaire.and.callFake((intervenant) => Promise.resolve(horaire(intervenant, '2026-11-30', false)));
    await monter('inf.gagnon');
    expect(textes('.aide')).toEqual(['Équipes : aucune · port d\'attache : aucun']);
    expect(textes('li.vide')).toEqual([
      'Aucun horaire type n\'est fixé.', 'Aucune exception depuis un mois ni à venir.',
      'Aucune absence depuis un mois ni à venir.',
    ]);
  });

  it('change de semaine à partir de la semaine affichée; revenir à « Choisissez » efface l’horaire', async () => {
    await monter('inf.roy');
    await cliquer(bouton('Semaine suivante'));
    expect(service.horaire).toHaveBeenCalledWith('inf.roy', '2026-12-07');
    await cliquer(bouton('Semaine précédente'));
    expect(service.horaire).toHaveBeenCalledWith('inf.roy', '2026-11-30');
    service.horaire.calls.reset();
    await cliquer(bouton('Cette semaine'));
    expect(service.horaire).toHaveBeenCalledOnceWith('inf.roy', undefined);
    await saisir('#intervenant-gere', '');
    expect(page().querySelector('#titre-semaine-geree')).toBeNull();
    expect(textes('p.vide')).toEqual(['Choisissez un intervenant pour gérer son horaire.']);
  });

  it('un horaire illisible n’affiche rien de l’intervenant; des listes illisibles laissent la liste vide', async () => {
    service.horaire.and.rejectWith(new Error('panne'));
    await monter('inf.roy');
    expect(page().querySelector('#titre-semaine-geree')).toBeNull();

    service.intervenants.and.rejectWith(new Error('panne'));
    await monter();
    expect(textes('#intervenant-gere option')).toEqual(['— Choisissez un intervenant —']);
  });

  it('une nouvelle version part de la version en vigueur : quarts, pause et secteurs repris, modifiables', async () => {
    await monter('inf.roy');
    const ouvrir = bouton('Nouvelle version de l\'horaire');
    await cliquer(ouvrir);
    expect(ouvrir.getAttribute('aria-expanded')).toBe('true');
    expect(textes('form legend')).toEqual(['Quart 1', 'Quart 2', 'Secteurs desservis']);
    expect(textes('#quart-jour-0 option')).toEqual(['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche']);
    expect(page().querySelector<HTMLInputElement>('#quart-pause-debut-0')!.value).toBe('12:00');
    expect(page().querySelector<HTMLInputElement>('#quart-pause-debut-1')!.value).toBe('');
    expect(page().querySelector<HTMLInputElement>('input[name="secteur-T-01"]')!.checked).toBeTrue();
    expect(page().querySelector<HTMLInputElement>('input[name="secteur-T-02"]')!.checked).toBeFalse();

    await cliquer(bouton('Retirer le quart 2'));
    await cliquer(bouton('Ajouter un quart'));
    expect(textes('form legend')).toEqual(['Quart 1', 'Quart 2', 'Secteurs desservis']);
    await saisir('#quart-jour-1', 'TUESDAY');
    await cliquer(page().querySelector<HTMLInputElement>('input[name="secteur-T-01"]')!);
    await cliquer(page().querySelector<HTMLInputElement>('input[name="secteur-T-02"]')!);
    await saisir('#date-effet', '2027-01-04');
    await cliquer(bouton('Enregistrer la version'));

    expect(service.fixerLHoraire).toHaveBeenCalledWith('inf.roy', {
      dateEffet: '2027-01-04',
      quarts: [
        { jour: 'MONDAY', debut: '08:00', fin: '16:00', pauses: [{ debut: '12:00', fin: '12:30' }] },
        { jour: 'TUESDAY', debut: '08:00', fin: '16:00', pauses: [] },
      ],
      secteurs: ['T-02'],
    });
    expect(succes).toHaveBeenCalledWith('Nouvelle version de l’horaire de inf.roy enregistrée.');
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Nouvelle version de l’horaire de inf.roy enregistrée.');
    expect(page().querySelector('#date-effet')).toBeNull();
  });

  it('sans version en vigueur ni territoire actif, le formulaire part vide et le dit; un second clic le referme', async () => {
    service.horaire.and.callFake((intervenant) => Promise.resolve(horaire(intervenant, '2026-11-30', false)));
    service.secteurs.and.resolveTo([]);
    await monter('inf.gagnon');
    const ouvrir = bouton('Nouvelle version de l\'horaire');
    await cliquer(ouvrir);
    expect(textes('form legend')).toEqual(['Secteurs desservis']);
    expect(textes('form .aide')).toEqual(['Aucun territoire actif.']);
    await cliquer(ouvrir);
    expect(page().querySelector('#date-effet')).toBeNull();
    await cliquer(ouvrir);
    await cliquer(bouton('Annuler'));
    expect(page().querySelector('#date-effet')).toBeNull();
  });

  it('une version refusée laisse le formulaire ouvert, sans annonce', async () => {
    service.fixerLHoraire.and.rejectWith(new Error('rétroactive'));
    await monter('inf.roy');
    await cliquer(bouton('Nouvelle version de l\'horaire'));
    await cliquer(bouton('Enregistrer la version'));
    expect(service.fixerLHoraire).toHaveBeenCalled();
    expect(succes).not.toHaveBeenCalled();
    expect(page().querySelector('#date-effet')).not.toBeNull();
  });

  it('prévoit une exception : jour non travaillé, ou heures précises', async () => {
    await monter('inf.roy');
    await cliquer(bouton('Prévoir une exception'));
    expect(page().querySelector('#exception-debut')).toBeNull();
    await saisir('#exception-date', '2026-12-24');
    await saisir('#exception-motif', 'Veille de Noël');
    await cliquer(bouton('Enregistrer l\'exception'));
    expect(service.prevoirUneException).toHaveBeenCalledWith('inf.roy', '2026-12-24', [], 'Veille de Noël');
    expect(succes).toHaveBeenCalledWith('Exception du 2026-12-24 enregistrée.');

    await cliquer(bouton('Prévoir une exception'));
    await cliquer(page().querySelector<HTMLInputElement>('input[name="nonTravaille"]')!);
    await saisir('#exception-debut', '08:00');
    await saisir('#exception-fin', '12:00');
    await cliquer(bouton('Enregistrer l\'exception'));
    expect(service.prevoirUneException).toHaveBeenCalledWith('inf.roy', '2026-12-24', [{ debut: '08:00', fin: '12:00' }],
      'Veille de Noël');
    await cliquer(bouton('Prévoir une exception'));
    await cliquer(bouton('Annuler'));
    expect(page().querySelector('#exception-date')).toBeNull();
  });

  it('déclare une absence pour l’intervenant; « Annuler » du formulaire le referme', async () => {
    await monter('inf.roy');
    await cliquer(bouton('Déclarer une absence'));
    expect(textes('#absence-geree-type option')).toEqual(['— Choisissez —', 'Maladie']);
    await saisir('#absence-geree-type', 'maladie');
    await saisir('#absence-geree-du', '2026-12-01');
    await cliquer(page().querySelector<HTMLButtonElement>('ts-formulaire-d-absence button[type="submit"]')!);
    expect(service.declarer).toHaveBeenCalledWith('inf.roy',
      { type: 'maladie', debut: '2026-12-01T00:00', fin: '2026-12-02T00:00', motif: null });
    expect(succes).toHaveBeenCalledWith('Absence déclarée.');
    expect(page().querySelector('ts-formulaire-d-absence')).toBeNull();

    await cliquer(bouton('Déclarer une absence'));
    await cliquer(page().querySelector<HTMLButtonElement>('ts-formulaire-d-absence button[type="button"]')!);
    expect(page().querySelector('ts-formulaire-d-absence')).toBeNull();
  });

  it('annule une exception avec son motif; « Garder l’exception » et un second clic referment', async () => {
    await monter('inf.roy');
    const annuler = page().querySelector<HTMLButtonElement>('[aria-label="Annuler l’exception du 2026-12-24"]')!;
    await cliquer(annuler);
    expect(annuler.getAttribute('aria-expanded')).toBe('true');
    await cliquer(bouton('Garder l\'exception'));
    expect(page().querySelector('#motif-exception-x-1')).toBeNull();
    await cliquer(annuler);
    await cliquer(annuler);
    expect(page().querySelector('#motif-exception-x-1')).toBeNull();
    await cliquer(annuler);
    await saisir('#motif-exception-x-1', 'Remplacée par un congé');
    await cliquer(bouton('Confirmer l\'annulation'));
    expect(service.annulerUneException).toHaveBeenCalledWith('x-1', 'Remplacée par un congé');
    expect(succes).toHaveBeenCalledWith('Exception annulée.');
    expect(page().querySelector('#motif-exception-x-1')).toBeNull();
  });

  it('annule une absence avec son motif; « Garder l’absence » referme; ouvrir l’une ferme l’autre', async () => {
    await monter('inf.roy');
    const exception = page().querySelector<HTMLButtonElement>('[aria-label="Annuler l’exception du 2026-12-24"]')!;
    const absence = page().querySelector<HTMLButtonElement>('[aria-label="Annuler l’absence Maladie 1er décembre"]')!;
    await cliquer(exception);
    await cliquer(absence);
    expect(exception.getAttribute('aria-expanded')).toBe('false');
    expect(absence.getAttribute('aria-expanded')).toBe('true');
    await cliquer(bouton('Garder l\'absence'));
    expect(page().querySelector('#motif-absence-a-1')).toBeNull();
    await cliquer(absence);
    await saisir('#motif-absence-a-1', 'Rétablie');
    await cliquer(bouton('Confirmer l\'annulation'));
    expect(service.annulerUneAbsence).toHaveBeenCalledWith('a-1', 'Rétablie');
    expect(succes).toHaveBeenCalledWith('Absence Maladie annulée.');
  });
});
