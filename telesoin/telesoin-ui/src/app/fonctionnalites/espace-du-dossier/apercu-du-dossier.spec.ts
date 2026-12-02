import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { ApercuDuDossier } from './apercu-du-dossier';
import { ServiceEspaceDuDossier } from './service-espace-du-dossier';

const TOUTES = [
  'planification.agenda.consulter', 'dossier-sante.plans.consulter', 'prise-en-charge.taches.consulter',
  'usager.chronologie.consulter',
];

const INTERVENTION = {
  identifiant: 'o-1', debut: '2026-12-02T14:30:00Z', service: { libelle: 'Soins de plaie' }, mode: { libelle: 'À domicile' },
};
const PLAN = { identifiant: 'p-1', type: 'PTI', titre: 'soins de plaie', versionEnVigueur: 2 };
const TACHE = { identifiant: 't-1', libelle: 'Réévaluer le risque de chute', echeance: '2026-12-06', enRetard: true };
const NOTE = {
  identifiant: 'n-1', effetA: '2026-12-01T15:00:00Z', rubriqueLibelle: 'Note d’évolution', titre: 'Visite',
  auteur: 'inf.tremblay', detail: 'Plaie en voie de cicatrisation.',
};

/** US-569 (maquette E05 ⑤) : l'Aperçu — quatre cartes, chacune sous sa permission, chacune menant au détail. */
describe('Aperçu du dossier', () => {
  let permissions: Set<string>;
  let service: jasmine.SpyObj<ServiceEspaceDuDossier>;

  beforeEach(() => {
    permissions = new Set(TOUTES);
    service = jasmine.createSpyObj<ServiceEspaceDuDossier>('ServiceEspaceDuDossier', [
      'prochainesInterventions', 'plansEnVigueur', 'tachesOuvertes', 'dernieresNotes',
    ]);
    service.prochainesInterventions.and.resolveTo([INTERVENTION, { ...INTERVENTION, identifiant: 'o-2' },
      { ...INTERVENTION, identifiant: 'o-3' }, { ...INTERVENTION, identifiant: 'o-4' }] as never);
    service.plansEnVigueur.and.resolveTo([PLAN] as never);
    service.tachesOuvertes.and.resolveTo([TACHE, { ...TACHE, identifiant: 't-2', enRetard: false }] as never);
    service.dernieresNotes.and.resolveTo([NOTE, { ...NOTE, identifiant: 'n-2', auteur: null, detail: null }] as never);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceEspaceDuDossier, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) } },
        { provide: Horloge, useValue: { maintenant: () => new Date('2026-12-01T12:00:00Z') } },
      ],
    });
  });

  async function monter(): Promise<ComponentFixture<ApercuDuDossier>> {
    const fixture = TestBed.createComponent(ApercuDuDossier);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<ApercuDuDossier>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function titres(fixture: ComponentFixture<ApercuDuDossier>): string[] {
    return [...page(fixture).querySelectorAll('h2')].map((titre) => titre.textContent?.trim() ?? '');
  }

  function carte(fixture: ComponentFixture<ApercuDuDossier>, titre: string): HTMLElement {
    return [...page(fixture).querySelectorAll<HTMLElement>('section')].find((une) =>
      une.querySelector('h2')?.textContent?.includes(titre))!;
  }

  it('montre les quatre cartes, trois éléments au plus, chacune avec son lien vers le détail', async () => {
    const fixture = await monter();

    expect(titres(fixture)).toEqual([
      'Aperçu', 'Prochaines interventions', 'Plans en vigueur', 'Tâches ouvertes (2)', 'Dernières notes',
    ]);
    expect(service.prochainesInterventions).toHaveBeenCalledWith('u-1', new Date('2026-12-01T12:00:00Z'));
    const interventions = carte(fixture, 'Prochaines interventions');
    expect(interventions.querySelectorAll('li').length).toBe(3);
    expect(interventions.textContent).toContain('Soins de plaie · À domicile');
    expect(interventions.querySelector('a')?.getAttribute('href')).toBe('/agenda');

    const plans = carte(fixture, 'Plans en vigueur');
    expect(plans.textContent).toContain('PTI — soins de plaie · version 2 en vigueur');
    expect(plans.querySelector('a')?.getAttribute('href')).toBe('/usagers/u-1/plans');

    const taches = carte(fixture, 'Tâches ouvertes');
    expect(taches.textContent).toContain('Réévaluer le risque de chute');
    expect(taches.querySelectorAll('.ts-badge').length).withContext('« En retard » écrit, une fois').toBe(1);
    expect(taches.querySelector('a')?.getAttribute('href')).toBe('/taches');

    const notes = carte(fixture, 'Dernières notes');
    expect(notes.textContent).toContain('Note d’évolution · Visite');
    expect(notes.textContent).toContain('par inf.tremblay');
    expect(notes.textContent).toContain('Plaie en voie de cicatrisation.');
    expect(notes.querySelector('a')?.getAttribute('href')).toBe('/usagers/u-1/chronologie');
    expect(page(fixture).textContent).not.toContain('Aucun résumé');
  });

  it('dit le vide de chaque carte', async () => {
    service.prochainesInterventions.and.resolveTo([]);
    service.plansEnVigueur.and.resolveTo([]);
    service.tachesOuvertes.and.resolveTo([]);
    service.dernieresNotes.and.resolveTo([]);
    const fixture = await monter();

    const texte = page(fixture).textContent ?? '';
    expect(texte).toContain('Aucune intervention de cet usager à votre agenda dans les sept prochains jours.');
    expect(texte).toContain("Aucun plan n'a de version en vigueur.");
    expect(texte).toContain('Aucune tâche ouverte pour cet usager.');
    expect(texte).toContain('Rien n’est encore inscrit au dossier.');
    expect(titres(fixture)).toContain('Tâches ouvertes (0)');
  });

  it('une carte illisible dit pourquoi, à sa place, sans éteindre les autres', async () => {
    service.tachesOuvertes.and.rejectWith(new Error('panne'));
    service.plansEnVigueur.and.rejectWith(new Error('panne'));
    const fixture = await monter();

    expect(carte(fixture, 'Tâches ouvertes').textContent).toContain('Les tâches ne peuvent pas être lues pour le moment.');
    expect(titres(fixture)).toContain('Tâches ouvertes');
    expect(carte(fixture, 'Plans en vigueur').textContent).toContain('Les plans ne peuvent pas être lus pour le moment.');
    expect(carte(fixture, 'Dernières notes').querySelectorAll('li').length).toBe(2);
  });

  it('pendant la lecture, chaque carte est en squelette et occupée', async () => {
    service.dernieresNotes.and.returnValue(new Promise(() => undefined));
    service.prochainesInterventions.and.returnValue(new Promise(() => undefined));
    const fixture = TestBed.createComponent(ApercuDuDossier);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();

    const notes = carte(fixture, 'Dernières notes');
    expect(notes.querySelector('.ts-squelette')).not.toBeNull();
    expect(notes.querySelector('[aria-busy="true"]')).not.toBeNull();
    expect(notes.textContent).toContain('Chargement…');
    fixture.destroy();
  });

  it('une carte refusée d’avance n’est ni demandée ni rendue; aucune carte : le dire', async () => {
    permissions = new Set(['prise-en-charge.taches.consulter']);
    let fixture = await monter();
    expect(titres(fixture)).toEqual(['Aperçu', 'Tâches ouvertes (2)']);
    expect(service.plansEnVigueur).not.toHaveBeenCalled();
    expect(service.dernieresNotes).not.toHaveBeenCalled();
    expect(service.prochainesInterventions).not.toHaveBeenCalled();
    fixture.destroy();

    permissions.clear();
    fixture = await monter();
    expect(page(fixture).textContent).toContain("Aucun résumé n'est offert à votre rôle pour ce dossier.");
  });
});
