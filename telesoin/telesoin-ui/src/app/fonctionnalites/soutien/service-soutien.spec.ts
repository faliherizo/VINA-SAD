import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { AccesDeSoutien, ServiceSoutien, echeanceEnClair, porteesEnClair } from './service-soutien';

/** Accès de soutien (critère 16.7, ADR-0037) : les adresses des deux côtés, et l'échéance dite en clair. */
describe('Service de l’accès de soutien', () => {
  let service: ServiceSoutien;
  let http: HttpTestingController;

  const acces: AccesDeSoutien = {
    identifiant: 'a/1', etablissement: 'SQ-CN', demandeur: 'soutien.a', motif: 'Diagnostic', referenceDuBillet: 'BIL-1',
    portees: [{ code: 'CONFIGURATION', libelle: 'Paramètres' }, { code: 'JOURNAL', libelle: 'Journal' }],
    heuresDemandees: 4, demandeLe: '2026-11-19T14:00:00Z', situation: 'EN_COURS', situationEnClair: 'En cours',
    debut: '2026-11-19T15:00:00Z', fin: '2026-11-19T17:00:00Z', echeanceLocale: '2026-11-19T12:00:00',
    fuseau: 'America/Toronto', decisions: [],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceSoutien);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit, décide et consulte les actes côté établissement', async () => {
    const liste = service.acces();
    http.expectOne(urlApi('/api/administration/soutien/acces')).flush([acces]);
    expect((await liste).length).toBe(1);

    const enCours = service.enCours();
    const lecture = http.expectOne(urlApi('/api/administration/soutien/acces/en-cours'));
    expect(lecture.request.headers.get('X-Telesoin-Arriere-Plan')).toBeTruthy();
    lecture.flush([]);
    expect(await enCours).toEqual([]);

    const actes = service.actes('a/1');
    http.expectOne(urlApi('/api/administration/soutien/acces/a%2F1/actes')).flush([]);
    expect(await actes).toEqual([]);

    const approuve = service.approuver('a/1', 2);
    const approbation = http.expectOne(urlApi('/api/administration/soutien/acces/a%2F1/approbation'));
    expect(approbation.request.body).toEqual({ heures: 2 });
    approbation.flush(acces);
    await approuve;

    const refuse = service.refuser('a/1', 'Non');
    const refus = http.expectOne(urlApi('/api/administration/soutien/acces/a%2F1/refus'));
    expect(refus.request.body).toEqual({ motif: 'Non' });
    refus.flush(acces);
    await refuse;

    const revoque = service.revoquer('a/1', 'Fin');
    const revocation = http.expectOne(urlApi('/api/administration/soutien/acces/a%2F1/revocation'));
    expect(revocation.request.body).toEqual({ motif: 'Fin' });
    revocation.flush(acces);
    await revoque;
  });

  it('demande et lit sous un accès côté exploitation', async () => {
    const demandes = service.demandes();
    http.expectOne(urlApi('/api/exploitation/soutien')).flush([acces]);
    expect((await demandes)[0]?.etablissement).toBe('SQ-CN');

    const demande = { motif: 'M', referenceDuBillet: 'B', portees: ['JOURNAL'] as const, heures: 2 };
    const envoyee = service.demander('SQ-CN', demande);
    const envoi = http.expectOne(urlApi('/api/exploitation/etablissements/SQ-CN/soutien'));
    expect(envoi.request.body).toEqual(demande);
    envoi.flush(acces);
    await envoyee;

    const configuration = service.configuration('SQ-CN', 'a/1');
    http.expectOne(urlApi('/api/exploitation/etablissements/SQ-CN/soutien/a%2F1/configuration'))
      .flush([{ module: 'plateforme', valeurs: { fuseauHoraire: 'America/Toronto' } }]);
    expect((await configuration)[0]?.module).toBe('plateforme');

    const journal = service.journal('SQ-CN', 'a/1');
    const lecture = http.expectOne((requete) =>
      requete.url === urlApi('/api/exploitation/etablissements/SQ-CN/soutien/a%2F1/journal'));
    expect(lecture.request.params.get('page')).toBe('0');
    lecture.flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
    expect((await journal).total).toBe(0);
  });

  it('dit l’échéance à l’heure de l’établissement, et rien avant l’approbation', () => {
    expect(echeanceEnClair(acces)).toBe('19 novembre 2026, 12 h 00 (heure de l’établissement, America/Toronto)');
    expect(echeanceEnClair({ ...acces, echeanceLocale: null })).toContain('Aucune échéance');
    expect(porteesEnClair(acces)).toBe('Paramètres · Journal');
  });
});
