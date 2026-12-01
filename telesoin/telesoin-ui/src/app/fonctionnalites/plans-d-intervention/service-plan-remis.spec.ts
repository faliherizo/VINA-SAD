import { HttpClient, HttpErrorResponse, HttpRequest, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { throwError } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { RefusDuServeur } from '../../noyau/refus-du-serveur';
import { RemiseImpossible, ServicePlanRemis } from './service-plan-remis';

const USAGER = '11111111-1111-4111-8111-111111111111';
const PLAN = '22222222-2222-4222-8222-222222222222';
const ADRESSE = urlApi(`/api/plans-d-intervention/usagers/${USAGER}/${PLAN}/remise`);

const remise = (version: string, langue: string) => (requete: HttpRequest<unknown>) =>
  requete.url === ADRESSE && requete.params.get('version') === version && requete.params.get('langue') === langue;

/**
 * Le plan remis à l'usager (addenda 1, Q19; ADR-0179) : le PDF arrive sous le nom que le serveur lui donne, dans la
 * version et la langue demandées; chaque échec se dit en clair.
 */
describe('ServicePlanRemis', () => {
  let service: ServicePlanRemis;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServicePlanRemis);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('demande la version et la langue, et reçoit le PDF sous son nom', async () => {
    const enCours = service.remettre(USAGER, PLAN, 2, 'en');
    const requete = http.expectOne(remise('2', 'en'));
    expect(requete.request.method).toBe('GET');
    expect(requete.request.responseType).toBe('blob');
    const contenu = new Blob(['%PDF-']);
    requete.flush(contenu, { headers: { 'Content-Disposition': 'attachment; filename="plan-d-intervention-v2.pdf"' } });

    const remis = await enCours;
    expect(remis).toEqual({ nom: 'plan-d-intervention-v2.pdf', contenu });
  });

  it('sans nom fourni, nomme le fichier par sa version', async () => {
    const enCours = service.remettre(USAGER, PLAN, 3, 'fr');
    http.expectOne(remise('3', 'fr')).flush(new Blob(['%PDF-']));
    expect((await enCours).nom).toBe('plan-d-intervention-v3.pdf');
  });

  it('dit chaque refus connu, et quoi faire', async () => {
    const attendus: [number, RegExp][] = [[0, /injoignable/], [403, /permission de lire ce plan/],
      [404, /introuvable pour cet usager/]];
    for (const [status, message] of attendus) {
      const enCours = service.remettre(USAGER, PLAN, 1, 'fr');
      http.expectOne(remise('1', 'fr')).flush(new Blob(), { status, statusText: 'Refus' });
      await expectAsync(enCours).toBeRejectedWithError(RemiseImpossible, message);
    }
  });

  it('un refus rédigé par le serveur, reçu en Blob, est repris et déclaré avec sa langue (ADR-0121)', async () => {
    const detail = 'Le plan ne se remet pas en « de » : choisissez l\'une des langues offertes.';
    const enCours = service.remettre(USAGER, PLAN, 1, 'fr');
    http.expectOne(remise('1', 'fr')).flush(new Blob([JSON.stringify({ detail, langue: 'fr' })]),
      { status: 422, statusText: 'Refusé' });
    await expectAsync(enCours).toBeRejectedWithError(RemiseImpossible, detail);
    expect(TestBed.inject(RefusDuServeur).langueDe(detail)).toBe('fr');
  });

  it('sans détail lisible, une phrase générale', async () => {
    for (const corps of [new Blob(['pas du JSON']), new Blob([JSON.stringify({ detail: ' ' })])]) {
      const enCours = service.remettre(USAGER, PLAN, 1, 'fr');
      http.expectOne(remise('1', 'fr')).flush(corps, { status: 500, statusText: 'Panne' });
      await expectAsync(enCours).toBeRejectedWithError(RemiseImpossible, /n'a pas pu être produit/);
    }
  });

  it('un corps de refus qui n’est pas un Blob, ou une panne autre qu’une réponse, se disent aussi en clair', async () => {
    const lire = spyOn(TestBed.inject(HttpClient), 'get');
    for (const panne of [new HttpErrorResponse({ status: 500, error: 'texte' }), new Error('autre')]) {
      lire.and.returnValue(throwError(() => panne));
      await expectAsync(service.remettre(USAGER, PLAN, 1, 'fr'))
        .toBeRejectedWithError(RemiseImpossible, /n'a pas pu être produit/);
    }
  });

  it('enregistre le PDF sous son nom, puis libère l’adresse temporaire', () => {
    const creer = spyOn(URL, 'createObjectURL').and.returnValue('blob:plan');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');
    const contenu = new Blob(['%PDF-']);

    service.enregistrer({ nom: 'plan-d-intervention-v2.pdf', contenu });

    expect(creer).toHaveBeenCalledWith(contenu);
    const lien = cliquer.calls.mostRecent().object as HTMLAnchorElement;
    expect(lien.download).toBe('plan-d-intervention-v2.pdf');
    expect(revoquer).toHaveBeenCalledWith('blob:plan');
  });
});
