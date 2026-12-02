import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { NotificationPoussee, NotificationsPoussees } from '../../partage/notifications-poussees';
import { CompteursTaches, ServiceTaches } from '../taches/service-taches';
import { AFFECTATION, CHANGEMENT, CORRECTION } from './composer-les-avis.spec';
import { SourcesDAvis } from './offre-des-messages';
import { ServiceDesAvis } from './service-des-avis';

const TOUTES: SourcesDAvis = { affectations: true, notifications: true, changements: true, corrections: true, taches: true, portail: true };
const AUCUNE: SourcesDAvis = { affectations: false, notifications: false, changements: false, corrections: false, taches: false, portail: false };

/** US-580 (maquette E16 ⑤) : les avis réunis, lus aux adresses existantes, chacune selon sa source offerte. */
describe('Service des avis réunis', () => {
  let http: HttpTestingController;
  let service: ServiceDesAvis;
  let compteurs: ReturnType<typeof signal<CompteursTaches | null>>;
  let visibles: ReturnType<typeof signal<readonly NotificationPoussee[]>>;
  let rafraichirLesCompteurs: jasmine.Spy;

  async function attendre(): Promise<void> {
    for (let tour = 0; tour < 10; tour++) await Promise.resolve();
  }

  beforeEach(() => {
    compteurs = signal<CompteursTaches | null>(null);
    visibles = signal<readonly NotificationPoussee[]>([]);
    rafraichirLesCompteurs = jasmine.createSpy('rafraichirLesCompteurs').and.callFake(async () => {
      compteurs.set({ ouvertes: 3, enRetard: 1, faitesTrenteJours: 0 });
    });
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ServiceTaches, useValue: { compteurs: compteurs.asReadonly(), rafraichirLesCompteurs } },
        { provide: NotificationsPoussees, useValue: { visibles: visibles.asReadonly() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceDesAvis);
  });

  afterEach(() => http.verify());

  it('lit chaque source offerte sans annonce, et compose les avis avec les notifications de la coquille', async () => {
    visibles.set([{ identifiant: 'n-1', sujet: 'ROUTE', titre: 'Tournée changée', corps: 'Voir l’agenda', lien: '/agenda',
      le: '2026-12-01T09:00:00' }]);
    const lecture = service.relire(TOUTES);
    expect(service.enLecture()).toBeTrue();
    await attendre();

    const affectations = http.expectOne(urlApi('/api/planification/mes-avis-d-affectation'));
    expect(affectations.request.context.get(SANS_ANNONCE)).toBeTrue();
    affectations.flush([AFFECTATION]);
    const changements = http.expectOne((requete) => requete.url === urlApi('/api/interfaces/changements-de-situation'));
    expect(changements.request.params.get('aDecider')).toBe('true');
    changements.flush([CHANGEMENT]);
    http.expectOne(urlApi('/api/services-rendus/corrections')).flush([CORRECTION]);
    http.expectOne(urlApi('/api/portail-partenaire')).flush({ avis: [{ nature: 'ECHEANCE', libelle: 'Échéance proche',
      actionRequise: false, le: '2026-11-20T10:00:00', reference: 'm-2' }] });
    await lecture;

    expect(service.enLecture()).toBeFalse();
    expect(service.enPanne()).toEqual([]);
    expect(rafraichirLesCompteurs).toHaveBeenCalled();
    expect(service.avis().map((un) => un.nature)).toEqual(['changement', 'affectation', 'correction', 'taches', 'notification', 'portail']);
    expect(service.aTraiter()).toBe(4);
  });

  it('n’interroge aucune source non offerte; ignore les notifications et les tâches qui ne le sont pas', async () => {
    visibles.set([{ identifiant: 'n-1', sujet: 'ROUTE', titre: 'T', corps: 'C', lien: '/agenda', le: '2026-12-01T09:00:00' }]);
    compteurs.set({ ouvertes: 3, enRetard: 2, faitesTrenteJours: 0 });
    await service.relire(AUCUNE);
    expect(rafraichirLesCompteurs).not.toHaveBeenCalled();
    expect(service.avis()).toEqual([]);
  });

  it('nomme les sources en panne et garde les autres', async () => {
    const lecture = service.relire({ ...AUCUNE, affectations: true, corrections: true, portail: true });
    await attendre();
    http.expectOne(urlApi('/api/planification/mes-avis-d-affectation')).flush([AFFECTATION]);
    http.expectOne(urlApi('/api/services-rendus/corrections')).flush('refus', { status: 403, statusText: 'Forbidden' });
    http.expectOne(urlApi('/api/portail-partenaire')).flush('panne', { status: 503, statusText: 'Unavailable' });
    await lecture;
    expect(service.enPanne()).toEqual(['corrections', 'portail']);
    expect(service.avis().map((un) => un.nature)).toEqual(['affectation']);
  });

  it('prend connaissance d’un avis d’affectation : il ne demande plus rien', async () => {
    const lecture = service.relire({ ...AUCUNE, affectations: true });
    await attendre();
    http.expectOne(urlApi('/api/planification/mes-avis-d-affectation')).flush([AFFECTATION, { ...AFFECTATION, identifiant: 'a-2' }]);
    await lecture;
    expect(service.aTraiter()).toBe(2);

    const prise = service.prendreConnaissance('a-1');
    const requete = http.expectOne(urlApi('/api/planification/mes-avis-d-affectation/a-1/prise-de-connaissance'));
    expect(requete.request.method).toBe('POST');
    requete.flush({ ...AFFECTATION, prisEnConnaissance: true });
    await prise;
    expect(service.avis().map((un) => un.identifiant)).toEqual(['affectation:a-2']);
  });
});
