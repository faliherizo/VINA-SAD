import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ApercuDeTransfert,
  CommandeTransfert,
  ElementDeCharge,
  ServiceContinuite,
  Suspension,
  avertissementsDeLApercu,
  periodeEnClair,
  refusDeContinuite,
} from './service-continuite';
import { Conflit } from './service-planification';

/**
 * Continuité des suivis (critères 2.7, 5.5, 5.11 et 5.12) : chaque geste part à son adresse, l'identifiant
 * encodé; un refus se dit en clair; l'aperçu d'un transfert ne retient que les avertissements des éléments
 * qui passent.
 */
describe('Continuité des suivis', () => {
  let service: ServiceContinuite;
  let http: HttpTestingController;

  const transfert: CommandeTransfert = {
    sortant: 'inf.a', entrant: 'inf.b', usager: null, dateDEffet: '2026-11-24', motif: 'm1', precision: null,
    motifDAcceptation: null, jusquAu: null, derogation: false,
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceContinuite);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit les interventions à remplacer, sur une période ou sans', async () => {
    const bornees = service.aRemplacer('inf a', '2026-11-24', '2026-11-30');
    const avec = http.expectOne((r) =>
      r.url === urlApi('/api/planification/intervenants/inf%20a/occurrences-a-remplacer'));
    expect(avec.request.params.get('du')).toBe('2026-11-24');
    expect(avec.request.params.get('au')).toBe('2026-11-30');
    avec.flush([{ indisponible: true }]);
    expect((await bornees)[0].indisponible).toBeTrue();

    const toutes = service.aRemplacer('inf.a', null, null);
    const sans = http.expectOne((r) => r.url === urlApi('/api/planification/intervenants/inf.a/occurrences-a-remplacer'));
    expect(sans.request.params.keys()).toEqual([]);
    sans.flush([]);
    expect(await toutes).toEqual([]);
  });

  it('propose des remplaçants, puis remplace avec le motif', async () => {
    const proposes = service.remplacants('o 1', 'inf.a');
    const lecture = http.expectOne((r) => r.url === urlApi('/api/planification/occurrences/o%201/remplacants'));
    expect(lecture.request.params.get('sortant')).toBe('inf.a');
    lecture.flush([{ intervenant: 'inf.b', proposable: true, conflits: [], memeTerritoire: true }]);
    expect((await proposes)[0].intervenant).toBe('inf.b');

    const commande = { sortant: 'inf.a', entrant: 'inf.b', motif: 'm1', precision: 'Congé',
      toutesLesOccurrencesAVenir: true, motifDAcceptation: null, derogation: true };
    const remplace = service.remplacer('o1', commande);
    const ecriture = http.expectOne(urlApi('/api/planification/occurrences/o1/remplacement'));
    expect(ecriture.request.method).toBe('POST');
    expect(ecriture.request.body).toEqual(commande);
    ecriture.flush({ occurrences: [], avertissementsAcceptes: [] });
    expect((await remplace).occurrences).toEqual([]);
  });

  it('suspend, lit les suspensions et reprend les services', async () => {
    const commande = { motif: 'h', precision: null, du: '2026-11-24', au: null, services: [] };
    const suspendue = service.suspendre('u 1', commande);
    const ecriture = http.expectOne(urlApi('/api/planification/usagers/u%201/suspensions'));
    expect(ecriture.request.method).toBe('POST');
    expect(ecriture.request.body).toEqual(commande);
    ecriture.flush({ identifiant: 's1' });
    expect((await suspendue).identifiant).toBe('s1');

    const lues = service.suspensions('u1');
    const lecture = http.expectOne(urlApi('/api/planification/usagers/u1/suspensions'));
    expect(lecture.request.method).toBe('GET');
    lecture.flush([]);
    expect(await lues).toEqual([]);

    const reprise = service.reprendre('s 1', '2026-11-30', 'Retour à domicile');
    const reprendre = http.expectOne(urlApi('/api/planification/suspensions/s%201/reprise'));
    expect(reprendre.request.body).toEqual({ le: '2026-11-30', note: 'Retour à domicile' });
    reprendre.flush({ identifiant: 's1', enCours: false });
    expect((await reprise).enCours).toBeFalse();
  });

  it('lit les propositions de continuité d’un intervenant, puis rend un transfert temporaire (US-584)', async () => {
    const lues = service.propositions('inf a');
    const lecture = http.expectOne(urlApi('/api/planification/intervenants/inf%20a/propositions-de-continuite'));
    expect(lecture.request.method).toBe('GET');
    lecture.flush([{ absence: 'a-1', voie: 'TRANSFERT_TEMPORAIRE' }]);
    expect((await lues)[0].voie).toBe('TRANSFERT_TEMPORAIRE');

    const commande = { motif: 'm1', precision: null, motifDAcceptation: 'Seule disponible', derogation: true };
    const rendu = service.rendre('t 1', commande);
    const rendre = http.expectOne(urlApi('/api/planification/transferts/t%201/retour'));
    expect(rendre.request.method).toBe('POST');
    expect(rendre.request.body).toEqual(commande);
    rendre.flush({ identifiant: 't2', retourDe: 't 1' });
    expect((await rendu).retourDe).toBe('t 1');
  });

  it('voit l’aperçu avant de transférer, puis lit les transferts', async () => {
    const apercu = service.apercu(transfert);
    const voir = http.expectOne(urlApi('/api/planification/transferts/apercu'));
    expect(voir.request.method).toBe('POST');
    expect(voir.request.body).toEqual(transfert);
    voir.flush({ transferables: 2 });
    expect((await apercu).transferables).toBe(2);

    const execute = service.transferer(transfert);
    const executer = http.expectOne(urlApi('/api/planification/transferts'));
    expect(executer.request.method).toBe('POST');
    executer.flush({ identifiant: 't1' });
    expect((await execute).identifiant).toBe('t1');

    const tous = service.transferts();
    const sansUsager = http.expectOne((r) => r.url === urlApi('/api/planification/transferts') && r.method === 'GET');
    expect(sansUsager.request.params.has('usager')).toBeFalse();
    sansUsager.flush([]);
    await tous;

    const siens = service.transferts('u1');
    const avecUsager = http.expectOne((r) => r.url === urlApi('/api/planification/transferts') && r.method === 'GET');
    expect(avecUsager.request.params.get('usager')).toBe('u1');
    avecUsager.flush([{ identifiant: 't1' }]);
    expect((await siens).length).toBe(1);
  });

  it('dit un refus en clair : le détail du serveur d’abord, sinon selon le statut', () => {
    const refus = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });
    expect(refusDeContinuite(refus(422, { detail: 'Motif obligatoire.' }))).toBe('Motif obligatoire.');
    expect(refusDeContinuite(refus(422, { detail: '  ' }))).toBe('Le serveur a refusé la demande.');
    expect(refusDeContinuite(refus(403))).toBe('Vous n’avez pas la permission de faire ce geste.');
    expect(refusDeContinuite(refus(404))).toContain('introuvable');
    expect(refusDeContinuite(refus(500))).toBe('Le serveur a refusé la demande.');
    expect(refusDeContinuite(new Error('réseau'))).toBe('Le serveur a refusé la demande.');
  });

  it('dit la période d’une suspension, bornée ou jusqu’à la reprise', () => {
    const suspension = { du: '2026-11-24', au: null } as unknown as Suspension;
    expect(periodeEnClair(suspension)).toBe('à compter du 2026-11-24, jusqu\'à la reprise');
    expect(periodeEnClair({ ...suspension, au: '2026-11-30' })).toBe('du 2026-11-24 au 2026-11-30');
  });

  it('ne retient que les avertissements des éléments qui passent', () => {
    const conflit = (intervenant: string): Conflit => ({ intervenant, nature: 'INDISPONIBILITE',
      gravite: 'AVERTISSEMENT', libelle: 'Avertissement', detail: '' });
    const element = (transferable: boolean, intervenant: string) => ({ transferable,
      avertissements: [conflit(intervenant)] }) as unknown as ElementDeCharge;
    const apercu = { elements: [element(true, 'passe'), element(false, 'reste')] } as unknown as ApercuDeTransfert;
    expect(avertissementsDeLApercu(apercu).map((c) => c.intervenant)).toEqual(['passe']);
  });
});
