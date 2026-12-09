import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Agenda } from './agenda';
import { EQUIPE, RENCONTRE, VISITE, jourDEquipe, semaine } from './agenda-d-essai.spec';
import { Agenda as VueAgenda, ServicePlanification } from './service-planification';

const CHOIX = (id: string, actif = true) => ({ id, code: id, libelle: id, active: actif });

/**
 * US-575 (maquette E09; ADR-0181, note 8) : l'agenda et la planification — barre d'affichage, grille, panneau de
 * l'occurrence choisie dans le flux, formulaire de planification, anomalies à régler, occurrence dans l'adresse.
 */
describe('Agenda et planification', () => {
  let service: jasmine.SpyObj<ServicePlanification>;
  let notifications: jasmine.SpyObj<Notifications>;
  let permissions: Set<string>;
  let harnais: RouterTestingHarness;

  beforeEach(() => {
    permissions = new Set(['planification.equipe.consulter', 'planification.interventions.planifier',
      'planification.competences.gerer']);
    service = jasmine.createSpyObj<ServicePlanification>('ServicePlanification', [
      'agenda', 'agendaDeLEquipe', 'equipes', 'referentiel', 'occurrence', 'anomalies', 'assigner', 'deplacer',
      'annuler', 'planifier', 'competences', 'rechercherDesUsagers', 'lieuParDefaut', 'echeances',
    ]);
    service.echeances.and.resolveTo({ aujourdHui: '2026-12-01', horizon: 60, echeances: [] });
    service.agenda.and.resolveTo(semaine());
    service.agendaDeLEquipe.and.resolveTo(jourDEquipe());
    service.equipes.and.resolveTo([EQUIPE, { identifiant: 'e-2', libelle: 'Nuit', membres: ['inf.roy'] }]);
    service.referentiel.and.callFake((type) => Promise.resolve([CHOIX(type), CHOIX(`${type}-inactif`, false)] as never));
    service.occurrence.and.resolveTo(RENCONTRE);
    service.anomalies.and.resolveTo({ du: '2026-12-01', au: '2026-12-07', anomalies: [
      { occurrence: 'o-2', jour: '2026-12-01', debut: '2026-12-01T11:00', lieu: null, nature: 'NON_ASSIGNEE',
        enClair: 'Personne', intervenant: null, autre: null, raison: null },
    ] });
    service.competences.and.resolveTo({ intervenant: 'ts.cote', competences: [] });
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        provideRouter([{ path: 'agenda', component: Agenda }]),
        { provide: ServicePlanification, useValue: service },
        { provide: Notifications, useValue: notifications },
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) } },
      ],
    });
  });

  async function ouvrir(adresse = '/agenda'): Promise<HTMLElement> {
    harnais = await RouterTestingHarness.create();
    await harnais.navigateByUrl(adresse, Agenda);
    await stabiliser();
    return harnais.routeNativeElement!;
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 5; tour++) {
      await harnais.fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      harnais.detectChanges();
    }
  }

  const page = () => harnais.routeNativeElement!;
  const texte = (element: Element | null | undefined) => (element as HTMLElement | null | undefined)?.innerText?.replace(/\s+/g, ' ').trim();
  const bouton = (nom: string) => [...page().querySelectorAll<HTMLButtonElement>('button')].find((un) => texte(un) === nom)!;
  const adresse = () => TestBed.inject(Router).url;

  async function cliquer(element: HTMLElement): Promise<void> {
    element.click();
    await stabiliser();
  }

  async function choisir(id: string, valeur: string): Promise<void> {
    const liste = page().querySelector<HTMLSelectElement>(`#${id}`)!;
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
    await stabiliser();
  }

  it('ouvre sur sa semaine : titre, bascule Jour/Semaine, résumé, grille par jour', async () => {
    await ouvrir();
    expect(texte(page().querySelector('h1'))).toBe('Agenda');
    expect(service.agenda).toHaveBeenCalledWith('SEMAINE', undefined, undefined);
    expect(texte(page().querySelector('#titre-agenda'))).toBe('Mon agenda');
    expect(bouton('Semaine').getAttribute('aria-pressed')).toBe('true');
    expect(bouton('Jour').getAttribute('aria-pressed')).toBe('false');
    expect(texte(page().querySelector('.totaux'))).toBe(
      '1 intervention(s) · 0 à assigner · Du 2026-11-30 au 2026-12-06 · heures du fuseau America/Toronto');
    expect(page().querySelectorAll('ts-grille-de-l-agenda h3').length).toBe(7);
    expect(page().querySelector('ts-occurrence-choisie')).toBeNull();

    await cliquer(bouton('Jour'));
    expect(service.agenda).toHaveBeenCalledWith('JOUR', undefined, undefined);
    await cliquer(bouton('Suivant'));
    expect(service.agenda).toHaveBeenCalledWith('JOUR', '2026-12-01', undefined);
    await cliquer(bouton('Précédent'));
    expect(service.agenda).toHaveBeenCalledWith('JOUR', '2026-11-29', undefined);
    await cliquer(bouton('Aujourd\'hui'));
    expect(service.agenda.calls.mostRecent().args).toEqual(['JOUR', undefined, undefined]);
  });

  it('l’intervenante : son agenda seulement, sans planifier; une lecture en échec laisse « Choisissez qui afficher »', async () => {
    permissions.clear();
    service.agenda.and.rejectWith(new Error('refus'));
    await ouvrir();
    expect(page().querySelector('#agenda-portee')).toBeNull();
    expect(bouton('Planifier une intervention')).toBeUndefined();
    expect(service.equipes).not.toHaveBeenCalled();
    expect(texte(page().querySelector('.vide'))).toBe('Choisissez qui afficher.');
    await cliquer(bouton('Précédent'));
    expect(service.agenda.calls.mostRecent().args).toEqual(['SEMAINE', undefined, undefined]);
  });

  it('pendant la lecture, l’agenda dit qu’il charge; seule la dernière lecture demandée s’affiche', async () => {
    let premiere!: (agenda: VueAgenda) => void;
    service.agenda.and.returnValues(new Promise((resolution) => (premiere = resolution)), Promise.resolve(semaine()));
    await ouvrir();
    expect(texte(page().querySelector('.vide'))).toBe('Chargement de l’agenda…');
    expect(page().querySelector('.vide')?.getAttribute('aria-busy')).toBe('true');
    await cliquer(bouton('Jour'));
    premiere({ ...semaine(), portee: 'Périmée' });
    await stabiliser();
    expect(texte(page().querySelector('#titre-agenda'))).toBe('Mon agenda');
  });

  it('agenda d’une équipe : colonnes par intervenant, anomalies à régler; d’un intervenant : ses compétences', async () => {
    await ouvrir();
    await choisir('agenda-portee', 'equipe');
    expect(texte(page().querySelector('.vide'))).toBe('Choisissez qui afficher.');
    expect(page().querySelector('ts-anomalies-a-regler')).toBeNull();
    await choisir('agenda-equipe', 'e-1');
    expect(service.agendaDeLEquipe).toHaveBeenCalledWith('e-1', 'SEMAINE', undefined);
    expect([...page().querySelectorAll('ts-grille-de-l-agenda h3')].map((titre) => texte(titre)?.split(' ')[0]))
      .toEqual(['À', 'inf.tremblay', 'ts.cote']);
    expect(texte(page().querySelector('.totaux'))).toContain('3 intervention(s) · 1 à assigner');
    expect(service.anomalies).toHaveBeenCalledWith('e-1');
    expect(page().querySelector('ts-echeances-des-competences')).withContext('US-582 : le relevé des échéances')
      .not.toBeNull();
    await choisir('agenda-equipe', '');
    expect(texte(page().querySelector('.vide'))).toBe('Choisissez qui afficher.');
    expect(page().querySelector('ts-anomalies-a-regler')).toBeNull();
    await choisir('agenda-equipe', 'e-1');

    await choisir('agenda-portee', 'intervenant');
    expect([...page().querySelectorAll<HTMLOptionElement>('#agenda-intervenant option')].map((option) => option.value))
      .toEqual(['', 'inf.roy', 'inf.tremblay', 'ts.cote']);
    await choisir('agenda-intervenant', 'ts.cote');
    expect(service.agenda).toHaveBeenCalledWith('SEMAINE', undefined, 'ts.cote');
    expect(service.competences).toHaveBeenCalledWith('ts.cote');
    expect(texte(page().querySelector('ts-competences-de-l-intervenant h2'))).toBe('Compétences reconnues à ts.cote');

    await choisir('agenda-portee', 'moi');
    expect(service.agenda.calls.mostRecent().args).toEqual(['SEMAINE', undefined, undefined]);
  });

  it('choisir un bloc ouvre le panneau, l’inscrit dans l’adresse et y place le focus; Fermer rend le focus au bloc', async () => {
    await ouvrir();
    const bloc = page().querySelector<HTMLButtonElement>('[data-occurrence="o-1"]')!;
    await cliquer(bloc);
    expect(texte(page().querySelector('ts-occurrence-choisie h2'))).toBe('Occurrence choisie : Soins de plaie');
    expect(document.activeElement).toBe(page().querySelector('ts-occurrence-choisie h2'));
    expect(adresse()).toBe('/agenda?occurrence=o-1');
    expect(bloc.getAttribute('aria-current')).toBe('true');
    expect(page().querySelector('.espace')?.classList).toContain('espace--avec-panneau');

    await cliquer(page().querySelector<HTMLButtonElement>('ts-occurrence-choisie .entete button')!);
    expect(page().querySelector('ts-occurrence-choisie')).toBeNull();
    expect(adresse()).toBe('/agenda');
    expect(document.activeElement).toBe(page().querySelector('[data-occurrence="o-1"]'));
  });

  it('fermer une occurrence absente de la grille rend le focus au titre de l’agenda', async () => {
    service.agenda.and.resolveTo({ ...semaine(), jours: [] });
    service.agendaDeLEquipe.and.resolveTo(jourDEquipe([]));
    await ouvrir();
    await harnais.navigateByUrl('/agenda?occurrence=o-2');
    await stabiliser();
    expect(page().querySelector('[data-occurrence="o-2"]')).toBeNull();
    await cliquer(page().querySelector<HTMLButtonElement>('ts-occurrence-choisie .entete button')!);
    expect(document.activeElement).toBe(page().querySelector('#titre-agenda'));
  });

  it('l’adresse ?occurrence= ouvre la journée de son équipe, le panneau et le focus (Q-E01-2)', async () => {
    await ouvrir('/agenda?occurrence=o-2');
    expect(service.occurrence).toHaveBeenCalledWith('o-2');
    expect(service.agenda).not.toHaveBeenCalled();
    expect(service.agendaDeLEquipe).toHaveBeenCalledWith('e-1', 'JOUR', '2026-12-01');
    expect(page().querySelector<HTMLSelectElement>('#agenda-portee')!.value).toBe('equipe');
    expect(bouton('Jour').getAttribute('aria-pressed')).toBe('true');
    expect(texte(page().querySelector('ts-occurrence-choisie h2'))).toBe('Occurrence choisie : PSI');
    expect(document.activeElement).toBe(page().querySelector('ts-occurrence-choisie h2'));
    expect(page().querySelector('[data-occurrence="o-2"]')?.getAttribute('aria-current')).toBe('true');
    expect(texte(page().querySelector('[role="status"]'))).toBe('Occurrence ouverte : PSI, le 2026-12-01 à 11:00.');

    await harnais.navigateByUrl('/agenda');
    await stabiliser();
    expect(page().querySelector('ts-occurrence-choisie')).toBeNull();
  });

  it('sans vue d’équipe, l’occurrence de l’adresse s’ouvre dans sa propre journée', async () => {
    permissions.clear();
    await ouvrir('/agenda?occurrence=o-2');
    expect(service.agenda).toHaveBeenCalledWith('JOUR', '2026-12-01', undefined);
    expect(service.agendaDeLEquipe).not.toHaveBeenCalled();
  });

  it('une occurrence introuvable le dit en alerte, retire le paramètre et montre son agenda', async () => {
    service.occurrence.and.rejectWith(new Error('404'));
    await ouvrir('/agenda?occurrence=inconnue');
    expect(texte(page().querySelector('[role="alert"]'))).toBe('L’occurrence demandée est introuvable, ou hors de votre portée.');
    expect(adresse()).toBe('/agenda');
    expect(service.agenda).toHaveBeenCalledWith('SEMAINE', undefined, undefined);

    await cliquer(page().querySelector<HTMLButtonElement>('[data-occurrence="o-1"]')!);
    expect(page().querySelector('[role="alert"]')).toBeNull();
  });

  it('« Régler » une anomalie de l’équipe ouvre son occurrence; un geste réussi relit agenda, occurrence et anomalies', async () => {
    await ouvrir();
    await choisir('agenda-portee', 'equipe');
    await choisir('agenda-equipe', 'e-1');
    await cliquer(page().querySelector<HTMLButtonElement>('ts-anomalies-a-regler li button')!);
    expect(service.occurrence).toHaveBeenCalledWith('o-2');
    expect(adresse()).toBe('/agenda?occurrence=o-2');
    expect(document.activeElement).toBe(page().querySelector('ts-occurrence-choisie h2'));

    service.annuler.and.resolveTo(RENCONTRE);
    service.occurrence.and.resolveTo({ ...RENCONTRE, statut: 'ANNULEE', libelleStatut: 'Annulée', motifAnnulation: 'Reportée' });
    await cliquer(bouton('Annuler'));
    const motif = page().querySelector<HTMLInputElement>('#motif-annulation')!;
    motif.value = 'Reportée';
    motif.dispatchEvent(new Event('input'));
    page().querySelector<HTMLFormElement>('ts-occurrence-choisie form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith('Occurrence annulée.');
    expect(texte(page().querySelector('[role="status"]'))).toBe('Occurrence annulée.');
    expect(service.anomalies).toHaveBeenCalledTimes(2);
    expect(texte(page().querySelector('ts-occurrence-choisie'))).toContain('État Annulée : Reportée');
    expect(document.activeElement).toBe(page().querySelector('ts-occurrence-choisie h2'));

    service.occurrence.and.rejectWith(new Error('refus'));
    service.assigner.and.resolveTo({ occurrences: [], avertissementsAcceptes: [] });
    harnais.fixture.debugElement.query((element) => element.name === 'ts-occurrence-choisie')
      .componentInstance.modifiee.emit('Intervenants assignés : ts.cote.');
    await stabiliser();
    expect(texte(page().querySelector('ts-occurrence-choisie'))).toContain('État Annulée : Reportée');
  });

  it('un conflit annoncé par le panneau passe à la région d’annonce', async () => {
    await ouvrir();
    await cliquer(page().querySelector<HTMLButtonElement>('[data-occurrence="o-1"]')!);
    harnais.fixture.debugElement.query((element) => element.name === 'ts-occurrence-choisie')
      .componentInstance.annonce.emit('Assignation bloquée.');
    await stabiliser();
    expect(texte(page().querySelector('[role="status"]'))).toBe('Assignation bloquée.');
  });

  it('« Planifier une intervention » insère le formulaire dans le flux; planifiée, l’agenda se relit et le focus revient', async () => {
    await ouvrir();
    const planifier = bouton('Planifier une intervention');
    expect(planifier.getAttribute('aria-expanded')).toBe('false');
    await cliquer(planifier);
    expect(planifier.getAttribute('aria-expanded')).toBe('true');
    expect(page().querySelector('ts-planification-d-une-intervention')).not.toBeNull();
    expect([...page().querySelectorAll<HTMLOptionElement>('#plan-mode option')].map((option) => option.value))
      .toEqual(['', 'mode-d-intervention']);

    await cliquer(planifier);
    expect(page().querySelector('ts-planification-d-une-intervention')).toBeNull();
    expect(document.activeElement).toBe(planifier);

    await cliquer(planifier);
    const lectures = service.agenda.calls.count();
    harnais.fixture.debugElement.query((element) => element.name === 'ts-planification-d-une-intervention')
      .componentInstance.planifiee.emit('Intervention planifiée.');
    await stabiliser();
    expect(page().querySelector('ts-planification-d-une-intervention')).toBeNull();
    expect(notifications.succes).toHaveBeenCalledWith('Intervention planifiée.');
    expect(service.agenda.calls.count()).toBe(lectures + 1);
    expect(document.activeElement).toBe(bouton('Planifier une intervention'));
  });

  it('les listes de choix en échec laissent l’agenda d’équipe sans équipes', async () => {
    service.equipes.and.rejectWith(new Error('refus'));
    await ouvrir();
    await choisir('agenda-portee', 'equipe');
    expect(page().querySelectorAll('#agenda-equipe option').length).toBe(1);
    expect(VISITE.identifiant).toBe('o-1');
  });
});
