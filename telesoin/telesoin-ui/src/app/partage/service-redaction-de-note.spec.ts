import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import { ServiceRedactionDeNote } from './service-redaction-de-note';

/** Adresses de la rédaction progressive (ADR-0057) : ce que l'écran demande, et ce qu'il fait d'un refus. */
describe('Service de rédaction des notes', () => {
  const BROUILLONS = urlApi('/api/interventions/usagers/u%201/brouillons');
  let service: ServiceRedactionDeNote;
  let http: HttpTestingController;
  let notifications: Notifications;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), ServiceRedactionDeNote],
    });
    service = TestBed.inject(ServiceRedactionDeNote);
    http = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => http.verify());

  it('lit mes brouillons; un refus rend une liste vide', async () => {
    const lus = service.brouillons('u 1');
    http.expectOne(BROUILLONS).flush([{ identifiant: 'b-1' }]);
    expect((await lus).length).toBe(1);

    const refuses = service.brouillons('u 1');
    http.expectOne(BROUILLONS).flush(null, { status: 403, statusText: 'Refus' });
    expect(await refuses).toEqual([]);
  });

  it('demande les gabarits avec le contexte déclaré, sans paramètre s’il n’y en a pas', async () => {
    const avec = service.gabaritsProposes('u 1', 'DOMICILE');
    const requete = http.expectOne((r) => r.url === urlApi('/api/interventions/usagers/u%201/gabarits'));
    expect(requete.request.params.get('contexte')).toBe('DOMICILE');
    requete.flush([]);
    await avec;

    const sans = service.gabaritsProposes('u 1', '');
    const nue = http.expectOne((r) => r.url === urlApi('/api/interventions/usagers/u%201/gabarits'));
    expect(nue.request.params.has('contexte')).toBeFalse();
    nue.flush(null, { status: 500, statusText: 'Panne' });
    expect(await sans).toEqual([]);
  });

  it('ne garde que les services offerts actifs (critère 3.6)', async () => {
    const services = service.services();
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush([
      { id: '1', code: 'SOINS', libelle: 'Soins infirmiers', active: true },
      { id: '2', code: 'FERME', libelle: 'Fermé', active: false },
    ]);
    expect((await services).map((valeur) => valeur.code)).toEqual(['SOINS']);
  });

  it('ne garde que les contextes actifs', async () => {
    const contextes = service.contextes();
    http.expectOne(urlApi('/api/referentiels/contexte-d-intervention')).flush([
      { id: '1', code: 'A', libelle: 'A', active: true },
      { id: '2', code: 'B', libelle: 'B', active: false },
    ]);
    expect((await contextes).map((valeur) => valeur.code)).toEqual(['A']);
  });

  it('ouvre, reprend et enregistre un brouillon; un refus rend null', async () => {
    const ouvert = service.ouvrir('u 1', 'VISITE', '');
    const ouverture = http.expectOne(BROUILLONS);
    expect(ouverture.request.body).toEqual({ gabarit: 'VISITE', contexte: null });
    ouverture.flush({ identifiant: 'b-1' });
    expect((await ouvert)?.identifiant).toBe('b-1');

    const repris = service.reprendre('u 1', 'b/1');
    http.expectOne(`${BROUILLONS}/b%2F1`).flush(null, { status: 404, statusText: 'Introuvable' });
    expect(await repris).toBeNull();

    const enregistre = service.enregistrer('u 1', 'b-1', { type: null, texte: 'x', dureeMinutes: null, service: null });
    const ecriture = http.expectOne(`${BROUILLONS}/b-1`);
    expect(ecriture.request.method).toBe('PUT');
    ecriture.flush({ identifiant: 'b-1' });
    expect(await enregistre).not.toBeNull();
  });

  it('supprime; inscrit en le confirmant; un refus rend faux sans rien confirmer', async () => {
    const succes = spyOn(notifications, 'succes');

    const supprime = service.supprimer('u 1', 'b-1');
    http.expectOne(`${BROUILLONS}/b-1`).flush(null, { status: 204, statusText: 'Supprimé' });
    expect(await supprime).toBeTrue();

    const refusee = service.inscrire('u 1', 'b-1');
    http.expectOne(`${BROUILLONS}/b-1/inscription`).flush(null, { status: 422, statusText: 'Refus' });
    expect(await refusee).toBeFalse();
    expect(succes).not.toHaveBeenCalled();

    const inscrite = service.inscrire('u 1', 'b-1');
    http.expectOne(`${BROUILLONS}/b-1/inscription`).flush({ identifiant: 'n-1' });
    expect(await inscrite).toBeTrue();
    expect(succes).toHaveBeenCalledWith('Note inscrite au dossier.');
  });
});
