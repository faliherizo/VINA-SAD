import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Absence, Horaire, ServiceHoraires } from './service-horaires';
import { MonHoraire } from './mon-horaire';

const MALADIE = { id: 'maladie', code: 'MALADIE', libelle: 'Maladie', active: true };

const ABSENCE: Absence = {
  identifiant: 'a-1', intervenant: 'inf.roy', type: MALADIE, debut: '2026-12-01T00:00', fin: '2026-12-02T00:00',
  periode: '1er décembre', motif: 'Grippe', declareePar: 'inf.roy', annulee: false, motifAnnulation: null,
};
const ANNULEE: Absence = { ...ABSENCE, identifiant: 'a-2', motif: null, annulee: true, motifAnnulation: 'Erreur' };

function horaire(semaine: string, complet = true): Horaire {
  return {
    intervenant: 'inf.roy', fuseau: 'America/Toronto', semaine, heuresPrevues: '35 h', heuresDisponibles: '28 h',
    portDAttache: complet ? { code: 'p-1', libelle: 'CLSC Gaspé', codeTerritoire: 'T-01' } : null,
    jours: [{ date: semaine, libelle: 'Lundi', statut: 'DISPONIBLE', libelleStatut: 'Disponible',
      disponibles: [{ debut: '08:00', fin: '16:00' }], absences: [] }],
    versions: complet ? [
      { identifiant: 'v-2', version: 2, dateEffet: '2026-11-01', auteur: 'chef', consigneA: '2026-10-20',
        statut: 'EN_VIGUEUR', libelleStatut: 'En vigueur',
        quarts: [{ jour: 'MONDAY', libelleJour: 'Lundi',
          plage: { debut: '22:00', fin: '06:00', finLeLendemain: true, pauses: [{ debut: '02:00', fin: '02:30' }] } }],
        secteurs: [{ code: 'T-01', libelle: 'Gaspé', actif: true }, { code: 'T-02', libelle: 'Percé', actif: true }] },
      { identifiant: 'v-1', version: 1, dateEffet: '2026-01-01', auteur: 'chef', consigneA: '2025-12-20',
        statut: 'REMPLACEE', libelleStatut: 'Remplacée', quarts: [], secteurs: [] },
    ] : [],
    exceptions: complet ? [
      { identifiant: 'x-1', date: '2026-12-24', plages: [], motif: 'Veille de Noël', auteur: 'chef', annulee: false,
        motifAnnulation: null },
      { identifiant: 'x-2', date: '2026-12-31', plages: [{ debut: '08:00', fin: '12:00', finLeLendemain: false, pauses: [] }],
        motif: 'Demi-journée', auteur: 'chef', annulee: true, motifAnnulation: 'Changement' },
    ] : [],
    absences: complet ? [ABSENCE, ANNULEE] : [],
  };
}

/** Mon horaire : ma semaine, mes absences, mon horaire type et ses exceptions (critère 5.1, ADR-0033). */
describe('Mon horaire', () => {
  let service: jasmine.SpyObj<ServiceHoraires>;
  let peutDeclarer: boolean;
  let fixture: ComponentFixture<MonHoraire>;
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

  async function monter(): Promise<void> {
    fixture = TestBed.createComponent(MonHoraire);
    fixture.detectChanges();
    await stabiliser();
  }

  beforeEach(() => {
    peutDeclarer = true;
    service = jasmine.createSpyObj<ServiceHoraires>('ServiceHoraires',
      ['monHoraire', 'typesDAbsence', 'declarerMonAbsence', 'annulerUneAbsence']);
    service.monHoraire.and.callFake((semaine) => Promise.resolve(horaire(semaine ?? '2026-11-30')));
    service.typesDAbsence.and.resolveTo([MALADIE]);
    service.declarerMonAbsence.and.resolveTo(ABSENCE);
    service.annulerUneAbsence.and.resolveTo(ANNULEE);
    TestBed.configureTestingModule({
      providers: [
        { provide: ServiceHoraires, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => peutDeclarer } },
      ],
    });
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  it('avant la réponse, dit « Chargement de votre horaire… »; une panne le laisse affiché', async () => {
    service.monHoraire.and.rejectWith(new Error('panne'));
    service.typesDAbsence.and.rejectWith(new Error('panne'));
    await monter();
    expect(textes('p.vide')).toEqual(['Chargement de votre horaire…']);
    expect(page().querySelector('.ts-entete-page__precision')?.textContent).not.toContain('America/Toronto');
  });

  it('montre la semaine, les absences, l’horaire type et ses exceptions', async () => {
    await monter();
    expect(page().querySelector('.ts-entete-page__precision')?.textContent).toContain('(America/Toronto)');
    expect(page().querySelector('#titre-semaine')?.textContent).toBe('Semaine du 2026-11-30');
    expect(page().querySelector('ts-semaine-de-l-intervenant ol')?.getAttribute('aria-label')).toBe('Mes jours de la semaine');
    expect(textes('[aria-label="Mes absences"] .ligne__titre')).toEqual(['Maladie', 'Maladie — Annulée']);
    expect(textes('[aria-label="Mes absences"] .ligne__meta')).toEqual([
      '1er décembre · Grippe', '1er décembre', 'Motif de l\'annulation : Erreur',
    ]);
    expect(textes('[aria-label="Mes absences"] button')).withContext('une absence annulée ne s’annule plus').toEqual(['Annuler']);
    expect(textes('.aide')).toEqual(['Port d\'attache : CLSC Gaspé (territoire T-01)']);
    expect(textes('[aria-label="Versions de mon horaire"] .ligne__titre')).toEqual([
      'Version 2 — En vigueur, à compter du 2026-11-01', 'Version 1 — Remplacée, à compter du 2026-01-01',
    ]);
    expect(textes('[aria-label="Versions de mon horaire"] .detail')).toEqual([
      'Lundi : 22:00 – 06:00 (lendemain), pause 02:00 – 02:30', 'Aucun quart régulier.',
    ]);
    expect(textes('[aria-label="Versions de mon horaire"] .ligne__meta')).toEqual(['Secteurs desservis : Gaspé, Percé']);
    expect(textes('[aria-label="Exceptions à mon horaire"] .ligne__titre')).toEqual(['2026-12-24', '2026-12-31 — Annulée']);
    expect(textes('[aria-label="Exceptions à mon horaire"] .ligne__meta')).toEqual([
      'Jour non travaillé · Veille de Noël', '08:00 – 12:00 · Demi-journée',
    ]);
  });

  it('sans absence, sans version ni exception, chaque liste le dit', async () => {
    service.monHoraire.and.resolveTo(horaire('2026-11-30', false));
    await monter();
    expect(textes('li.vide')).toEqual(['Aucune absence depuis un mois ni à venir.', 'Aucun horaire type n\'a encore été fixé pour vous.']);
    expect(page().querySelector('.aide')).toBeNull();
    expect(page().querySelector('[aria-label="Exceptions à mon horaire"]')).toBeNull();
  });

  it('change de semaine à partir de la semaine affichée', async () => {
    await monter();
    bouton('Semaine suivante').click();
    await stabiliser();
    expect(service.monHoraire).toHaveBeenCalledWith('2026-12-07');
    bouton('Semaine précédente').click();
    await stabiliser();
    expect(service.monHoraire).toHaveBeenCalledWith('2026-11-30');
    service.monHoraire.calls.reset();
    bouton('Cette semaine').click();
    await stabiliser();
    expect(service.monHoraire).toHaveBeenCalledOnceWith(undefined);
  });

  it('sans la permission, ni déclaration ni annulation', async () => {
    peutDeclarer = false;
    await monter();
    expect(bouton('Déclarer une absence')).toBeUndefined();
    expect(page().querySelectorAll('[aria-label="Mes absences"] button').length).toBe(0);
  });

  it('déclare une absence : le formulaire se ferme, l’annonce est faite, la semaine est relue', async () => {
    await monter();
    const ouvrir = bouton('Déclarer une absence');
    expect(ouvrir.getAttribute('aria-expanded')).toBe('false');
    ouvrir.click();
    await stabiliser();
    expect(ouvrir.getAttribute('aria-expanded')).toBe('true');
    expect(textes('#mon-absence-type option')).toEqual(['— Choisissez —', 'Maladie']);
    const du = page().querySelector<HTMLInputElement>('#mon-absence-du')!;
    du.value = '2026-12-01';
    du.dispatchEvent(new Event('input'));
    service.monHoraire.calls.reset();
    page().querySelector<HTMLButtonElement>('ts-formulaire-d-absence button[type="submit"]')!.click();
    await stabiliser();
    expect(service.declarerMonAbsence).toHaveBeenCalledWith(
      jasmine.objectContaining({ debut: '2026-12-01T00:00', fin: '2026-12-02T00:00' }));
    expect(succes).toHaveBeenCalledWith('Absence déclarée.');
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Absence déclarée.');
    expect(service.monHoraire).toHaveBeenCalledWith('2026-11-30');
    expect(page().querySelector('ts-formulaire-d-absence')).toBeNull();
  });

  it('une déclaration refusée garde le formulaire ouvert; « Annuler » le referme', async () => {
    service.declarerMonAbsence.and.rejectWith(new Error('chevauchement'));
    await monter();
    bouton('Déclarer une absence').click();
    await stabiliser();
    const du = page().querySelector<HTMLInputElement>('#mon-absence-du')!;
    du.value = '2026-12-01';
    du.dispatchEvent(new Event('input'));
    page().querySelector<HTMLButtonElement>('ts-formulaire-d-absence button[type="submit"]')!.click();
    await stabiliser();
    expect(service.declarerMonAbsence).toHaveBeenCalled();
    expect(succes).not.toHaveBeenCalled();
    expect(page().querySelector('ts-formulaire-d-absence')).not.toBeNull();
    page().querySelector<HTMLButtonElement>('ts-formulaire-d-absence button[type="button"]')!.click();
    await stabiliser();
    expect(page().querySelector('ts-formulaire-d-absence')).toBeNull();
  });

  it('annule une absence avec son motif, l’annonce et relit la semaine', async () => {
    await monter();
    const annuler = page().querySelector<HTMLButtonElement>('[aria-label="Annuler l’absence Maladie 1er décembre"]')!;
    annuler.click();
    await stabiliser();
    expect(annuler.getAttribute('aria-expanded')).toBe('true');
    const motif = page().querySelector<HTMLInputElement>('#motif-annulation-a-1')!;
    motif.value = 'Rétablie';
    motif.dispatchEvent(new Event('input'));
    bouton('Confirmer l\'annulation').click();
    await stabiliser();
    expect(service.annulerUneAbsence).toHaveBeenCalledWith('a-1', 'Rétablie');
    expect(succes).toHaveBeenCalledWith('Absence Maladie annulée.');
    expect(page().querySelector('#motif-annulation-a-1')).toBeNull();
  });

  it('une annulation refusée garde le formulaire; « Garder l’absence » et un second clic le referment', async () => {
    service.annulerUneAbsence.and.rejectWith(new Error('motif manquant'));
    await monter();
    const annuler = page().querySelector<HTMLButtonElement>('[aria-label="Annuler l’absence Maladie 1er décembre"]')!;
    annuler.click();
    await stabiliser();
    bouton('Confirmer l\'annulation').click();
    await stabiliser();
    expect(succes).not.toHaveBeenCalled();
    expect(page().querySelector('#motif-annulation-a-1')).not.toBeNull();
    bouton('Garder l\'absence').click();
    await stabiliser();
    expect(page().querySelector('#motif-annulation-a-1')).toBeNull();
    annuler.click();
    await stabiliser();
    annuler.click();
    await stabiliser();
    expect(page().querySelector('#motif-annulation-a-1')).toBeNull();
  });
});
