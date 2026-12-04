import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ANNULEE, RENCONTRE, VISITE } from './agenda-d-essai.spec';
import { OccurrenceChoisie } from './occurrence-choisie';
import { DeplacementConsigne, Occurrence, ServicePlanification } from './service-planification';

/** US-575 (maquette E09 ⑥) : le panneau de l'occurrence choisie, ses gestes dans le flux, ses conflits. */
describe('Occurrence choisie', () => {
  let service: jasmine.SpyObj<ServicePlanification>;
  let fixture: ComponentFixture<OccurrenceChoisie>;
  let modifiees: string[];
  let annonces: string[];
  let fermetures: number;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePlanification>('ServicePlanification', ['assigner', 'deplacer', 'annuler', 'deplacements']);
    service.deplacements.and.resolveTo([]);
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: ServicePlanification, useValue: service }],
    });
  });

  async function monter(occurrence: Occurrence, planifie = true): Promise<HTMLElement> {
    fixture = TestBed.createComponent(OccurrenceChoisie);
    fixture.componentRef.setInput('occurrence', occurrence);
    fixture.componentRef.setInput('membres', ['inf.tremblay', 'ts.cote']);
    fixture.componentRef.setInput('planifie', planifie);
    modifiees = [];
    annonces = [];
    fermetures = 0;
    fixture.componentInstance.modifiee.subscribe((message) => modifiees.push(message));
    fixture.componentInstance.annonce.subscribe((message) => annonces.push(message));
    fixture.componentInstance.fermer.subscribe(() => fermetures++);
    fixture.detectChanges();
    await stabiliser();
    return page();
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const texte = (element: Element | null | undefined) => (element as HTMLElement | null | undefined)?.innerText?.replace(/\s+/g, ' ').trim();
  const bouton = (nom: string) => [...page().querySelectorAll<HTMLButtonElement>('button')]
    .filter((candidat) => texte(candidat) === nom).at(-1)!;
  const champ = <T extends HTMLElement>(id: string) => page().querySelector<T>(`#${id}`)!;

  async function saisir(id: string, valeur: string): Promise<void> {
    const element = champ<HTMLInputElement>(id);
    element.value = valeur;
    element.dispatchEvent(new Event('input'));
    await stabiliser();
  }

  async function cliquer(nom: string): Promise<void> {
    bouton(nom).click();
    await stabiliser();
  }

  async function soumettre(): Promise<void> {
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
  }

  function conflit(statut: number, derogeable = false): HttpErrorResponse {
    return new HttpErrorResponse({ status: statut, error: { derogeable, conflits: [
      { intervenant: 'ts.cote', nature: 'HORS_QUART', gravite: 'AVERTISSEMENT', libelle: 'Hors de sa disponibilité', detail: '8 h à 16 h' },
    ] } });
  }

  it('dit l’occurrence en propriétés nommées, consignes et avertissements acceptés compris; le focus va au titre', async () => {
    await monter(VISITE);

    const titre = page().querySelector<HTMLElement>('h2')!;
    expect(texte(titre)).toBe('Occurrence choisie : Soins de plaie');
    fixture.componentInstance.focaliser();
    expect(document.activeElement).toBe(titre);
    const proprietes = [...page().querySelectorAll('dl > div')].map(texte);
    expect(proprietes[0]).toBe('Usager Tremblay, Louise');
    expect(proprietes[1]).toContain('2026, de 08:30 à 09:15 (45 min)');
    expect(proprietes.slice(2)).toEqual([
      'Mode et priorité Visite à domicile · priorité Haute', 'Lieu 12, rue des Érables, Gaspé', 'Équipe SAD Gaspé-Nord',
      'Participants inf.tremblay', 'Compétences requises Soins de plaies', 'Série Chaque semaine', 'État Prévue',
    ]);
    expect(texte(page())).toContain('Visite à deux');
    expect(texte(page())).toContain('inf.tremblay assigné malgré : Hors quart — motif : Remplacement');
    expect(page().querySelector('a[href="/agenda/occurrences/o-1/service-rendu"]')).not.toBeNull();
    expect(texte(page().querySelector('a[href="/usagers/u-1"]'))).toBe('Ouvrir le dossier de l’usager');

    bouton('Fermer').click();
    expect(fermetures).toBe(1);
    expect(bouton('Fermer').getAttribute('aria-label')).toBe('Fermer l’occurrence et revenir à l’agenda');
  });

  it('sans usager ni compétence, et annulée : pas de dossier à ouvrir, aucun geste de planification', async () => {
    await monter({ ...RENCONTRE, participants: [] });
    expect(texte(page().querySelector('dd'))).toBe('Sans usager (rencontre ou coordination)');
    expect(texte(page())).toContain('Participants À assigner');
    expect(texte(page())).toContain('Compétences requises Aucune');
    expect(page().querySelector('a[href^="/usagers"]')).toBeNull();

    await monter(ANNULEE);
    expect(texte(page())).toContain('État Annulée : Usagère hospitalisée');
    expect(bouton('Assigner')).toBeUndefined();

    await monter(VISITE, false);
    expect(bouton('Déplacer')).toBeUndefined();
    expect(page().querySelector('a[href="/agenda/occurrences/o-1/service-rendu"]')).not.toBeNull();
  });

  it('assigner : au moins un intervenant; avertissement à motiver, puis accepté; le formulaire s’ouvre et se referme', async () => {
    await monter(VISITE);
    await cliquer('Assigner');
    expect(bouton('Assigner').getAttribute('aria-expanded')).toBeNull();
    expect(page().querySelector('[aria-expanded="true"]')?.textContent?.trim()).toBe('Assigner');
    expect(document.activeElement?.getAttribute('name')).toBe('assigne-inf.tremblay');

    await soumettre();
    expect(texte(page().querySelector('[role="alert"]'))).toBe('Choisissez au moins un intervenant.');
    expect(service.assigner).not.toHaveBeenCalled();

    page().querySelector<HTMLInputElement>('input[name="assigne-ts.cote"]')!.click();
    page().querySelector<HTMLInputElement>('input[name="assigne-inf.tremblay"]')!.click();
    page().querySelector<HTMLInputElement>('input[name="assigne-inf.tremblay"]')!.click();
    service.assigner.and.rejectWith(conflit(409));
    await soumettre();
    expect(service.assigner).toHaveBeenCalledWith('o-1', ['ts.cote'], false, null, false);
    expect(texte(page().querySelector('[role="alert"]'))).toBe(
      'Avertissements : acceptez-les en donnant un motif. ts.cote — Hors de sa disponibilité (8 h à 16 h)');
    expect(annonces).toEqual(['Des avertissements attendent un motif.']);
    expect(bouton('Accepter et assigner')).toBeDefined();

    await saisir('motif-acceptation', ' Remplacement ');
    service.assigner.and.resolveTo({ occurrences: [], avertissementsAcceptes: [] });
    await soumettre();
    expect(service.assigner).toHaveBeenCalledWith('o-1', ['ts.cote'], false, 'Remplacement', false);
    expect(modifiees).toEqual(['Intervenants assignés : ts.cote.']);
    expect(page().querySelector('form')).toBeNull();

    await cliquer('Assigner');
    page().querySelector<HTMLButtonElement>('[aria-expanded="true"]')!.click();
    await stabiliser();
    expect(page().querySelector('form')).toBeNull();
  });

  it('assigner : un blocage se dit sans champ de motif; un autre refus est laissé à l’intercepteur', async () => {
    await monter(VISITE);
    await cliquer('Assigner');
    page().querySelector<HTMLInputElement>('input[name="assigne-ts.cote"]')!.click();
    service.assigner.and.rejectWith(conflit(422));
    await soumettre();
    expect(texte(page().querySelector('[role="alert"]'))).toContain('Assignation bloquée par la règle de l’établissement :');
    expect(champ('motif-acceptation')).toBeNull();
    expect(annonces).toEqual(['Assignation bloquée.']);

    service.assigner.and.rejectWith(new HttpErrorResponse({ status: 403 }));
    await soumettre();
    expect(modifiees).toEqual([]);
  });

  it('une autre occurrence choisie referme le geste ouvert et oublie ses conflits; relue, la même les garde', async () => {
    await monter(VISITE);
    await cliquer('Assigner');
    page().querySelector<HTMLInputElement>('input[name="assigne-ts.cote"]')!.click();
    service.assigner.and.rejectWith(conflit(409));
    await soumettre();
    expect(page().querySelector('[role="alert"]')).not.toBeNull();

    fixture.componentRef.setInput('occurrence', { ...VISITE });
    await stabiliser();
    expect(page().querySelector('form')).not.toBeNull();
    expect(page().querySelector('[role="alert"]')).not.toBeNull();

    fixture.componentRef.setInput('occurrence', RENCONTRE);
    await stabiliser();
    expect(page().querySelector('form')).toBeNull();
    expect(page().querySelector('[role="alert"]')).toBeNull();
    await cliquer('Assigner');
    expect(page().querySelector('form')).not.toBeNull();
    expect(page().querySelector('[role="alert"]')).toBeNull();
  });

  it('déplacer : nouveau début prérempli, conflit à motiver; annuler : motif exigé, puis annoncé', async () => {
    await monter(VISITE);
    await cliquer('Déplacer');
    expect(champ<HTMLInputElement>('nouveau-debut').value).toBe('2026-12-01T08:30');
    expect(document.activeElement).toBe(champ('nouveau-debut'));
    service.deplacer.and.rejectWith(conflit(409));
    await soumettre();
    expect(texte(page().querySelector('[role="alert"]'))).toContain('ts.cote — Hors de sa disponibilité');
    await saisir('motif-deplacement', 'Usagère absente le matin');
    service.deplacer.and.resolveTo(VISITE);
    await soumettre();
    expect(service.deplacer).toHaveBeenCalledWith('o-1', '2026-12-01T08:30', 'Usagère absente le matin', false);
    expect(modifiees).toEqual(['Occurrence déplacée.']);

    await cliquer('Déplacer');
    service.deplacer.and.rejectWith(conflit(422));
    await soumettre();
    expect(champ('motif-deplacement')).toBeNull();

    await cliquer('Annuler');
    expect(document.activeElement).toBe(champ('motif-annulation'));
    await saisir('motif-annulation', 'Usagère hospitalisée');
    service.annuler.and.resolveTo(ANNULEE);
    await soumettre();
    expect(service.annuler).toHaveBeenCalledWith('o-1', 'Usagère hospitalisée');
    expect(modifiees).toEqual(['Occurrence déplacée.', 'Occurrence annulée.']);
  });

  it('US-585 : un blocage dérogeable offre « Déroger et assigner »; sans motif, l’erreur dit quoi corriger; motivée, '
    + 'la dérogation part par le geste exprès', async () => {
    await monter(VISITE);
    await cliquer('Assigner');
    page().querySelector<HTMLInputElement>('input[name="assigne-ts.cote"]')!.click();
    service.assigner.and.rejectWith(conflit(422, true));
    await soumettre();
    expect(annonces).toEqual(['Assignation bloquée; vous pouvez y déroger en donnant un motif.']);
    expect(champ('motif-acceptation')).toBeNull();
    expect(champ('motif-derogation').getAttribute('aria-describedby')).toBe('aide-derogation-assignation');
    expect(texte(champ('aide-derogation-assignation'))).toContain('consignée sur l’assignation et au journal');

    service.assigner.calls.reset();
    await cliquer('Déroger et assigner');
    expect(service.assigner).not.toHaveBeenCalled();
    expect(texte(page().querySelectorAll('[role="alert"]')[1])).toBe('Donnez le motif de la dérogation avant de déroger.');

    await saisir('motif-derogation', ' Seule infirmière de garde ');
    service.assigner.and.resolveTo({ occurrences: [], avertissementsAcceptes: [] });
    await cliquer('Déroger et assigner');
    expect(service.assigner).toHaveBeenCalledWith('o-1', ['ts.cote'], false, 'Seule infirmière de garde', true);
    expect(modifiees).toEqual(['Intervenants assignés par dérogation : ts.cote.']);
    expect(page().querySelector('form')).toBeNull();
  });

  it('US-585 : un blocage non dérogeable ne montre ni motif ni dérogation', async () => {
    await monter(VISITE);
    await cliquer('Assigner');
    page().querySelector<HTMLInputElement>('input[name="assigne-ts.cote"]')!.click();
    service.assigner.and.rejectWith(conflit(422, false));
    await soumettre();
    expect(champ('motif-derogation')).toBeNull();
    expect([...page().querySelectorAll('button')].some((b) => texte(b) === 'Déroger et assigner')).toBeFalse();
  });

  it('US-585 : un déplacement bloqué se lève par « Déroger et déplacer », motif exigé', async () => {
    await monter(VISITE);
    await cliquer('Déplacer');
    service.deplacer.and.rejectWith(conflit(422, true));
    await soumettre();
    expect(champ('motif-deplacement')).toBeNull();
    await cliquer('Déroger et déplacer');
    expect(texte(page().querySelectorAll('[role="alert"]')[1])).toBe('Donnez le motif de la dérogation avant de déroger.');
    await saisir('motif-derogation-deplacement', 'Visite urgente');
    service.deplacer.and.resolveTo(VISITE);
    await cliquer('Déroger et déplacer');
    expect(service.deplacer).toHaveBeenCalledWith('o-1', '2026-12-01T08:30', 'Visite urgente', true);
    expect(modifiees).toEqual(['Occurrence déplacée par dérogation.']);
  });
  describe('déplacements consignés (ADR-0184)', () => {
    const DEPLACEE: Occurrence = { ...VISITE, statut: 'DEPLACEE', libelleStatut: 'Déplacée' };
    const PAR_DEROGATION: DeplacementConsigne = {
      quitte: '2026-11-24 09:00–09:45', nouvelle: '2026-11-24 18:00–18:45', par: 'coord.gagnon',
      le: '2026-11-23 08:15', motif: 'Rendez-vous médical de l’usagère déplacé', derogation: true,
      conflits: [{ intervenant: 'inf.tremblay', nature: 'COMPETENCE_MANQUANTE', gravite: 'BLOCAGE',
        libelle: 'Bloquant — Compétence manquante', detail: 'Soins de plaies' }],
    };

    it('une occurrence déplacée montre qui l’a déplacée, quand, d’où vers où, le motif et les conflits levés', async () => {
      service.deplacements.and.resolveTo([PAR_DEROGATION]);
      await monter(DEPLACEE);

      expect(service.deplacements).toHaveBeenCalledOnceWith(DEPLACEE.identifiant);
      const section = page().querySelector('section[aria-labelledby="titre-deplacements"]');
      expect(texte(section?.querySelector('h3'))).toBe('Déplacements');
      expect(texte(section)).toContain('Le 2026-11-23 08:15, coord.gagnon l’a déplacée du 2026-11-24 09:00–09:45 au 2026-11-24 18:00–18:45.');
      expect(texte(section)).toContain('Motif : Rendez-vous médical de l’usagère déplacé');
      expect(texte(section)).toContain('Par dérogation : un conflit bloquant a été levé.');
      expect(texte(section)).toContain('Conflits acceptés');
      expect(texte(section)).toContain('Soins de plaies');
    });

    it('sans motif ni conflit, seul le déplacement se dit', async () => {
      service.deplacements.and.resolveTo([{ ...PAR_DEROGATION, motif: null, derogation: false, conflits: [] }]);
      await monter(DEPLACEE);

      const section = page().querySelector('section[aria-labelledby="titre-deplacements"]');
      expect(texte(section)).not.toContain('Motif');
      expect(texte(section)).not.toContain('Par dérogation');
      expect(texte(section)).not.toContain('Conflits acceptés');
    });

    it('une occurrence jamais déplacée ne les demande pas; une lecture refusée laisse le panneau sans section', async () => {
      await monter(VISITE);
      expect(service.deplacements).not.toHaveBeenCalled();
      expect(page().querySelector('#titre-deplacements')).toBeNull();

      service.deplacements.and.rejectWith(new HttpErrorResponse({ status: 404 }));
      await monter(DEPLACEE);
      expect(page().querySelector('#titre-deplacements')).toBeNull();
    });

    it('les déplacements d’une occurrence quittée entre-temps ne s’affichent pas sur la suivante', async () => {
      let livrer!: (lus: DeplacementConsigne[]) => void;
      service.deplacements.and.returnValue(new Promise((suite) => (livrer = suite)));
      await monter(DEPLACEE);
      fixture.componentRef.setInput('occurrence', { ...DEPLACEE, identifiant: 'autre' });
      service.deplacements.and.resolveTo([]);
      await stabiliser();
      livrer([PAR_DEROGATION]);
      await stabiliser();

      expect(page().querySelector('#titre-deplacements')).toBeNull();
    });
  });
});
