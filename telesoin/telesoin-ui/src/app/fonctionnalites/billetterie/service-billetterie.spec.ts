import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { echeanceEnClair, libelleDeLaCategorie, libelleDeLaPriorite } from './libelles-billetterie';
import { CategorieDeDemande, ServiceBilletterie } from './service-billetterie';

/** Billetterie du soutien (ADR-0105) : chaque appel vise son adresse, avec sa méthode et son corps. */
describe('Service de la billetterie du soutien', () => {
  let service: ServiceBilletterie;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceBilletterie);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function attendre(methode: string, adresse: string, corps?: unknown, reponse: object = {}): void {
    const requete = http.expectOne((r) => r.url === urlApi(adresse) && r.method === methode);
    if (corps !== undefined) {
      expect(requete.request.body).toEqual(corps);
    }
    requete.flush(reponse);
  }

  it('appelle les adresses de l’établissement', async () => {
    const saisie = { categorie: 'ANOMALIE' as const, objet: 'o', description: 'd', graviteDeclaree: 'P3' as const };
    const appels: Promise<unknown>[] = [
      service.mesDemandes(),
      service.demande('d1d1d1d1-0000'),
      service.ouvrir(saisie),
      service.commenter('d1', 'Merci.'),
      service.rouvrir('d1', 'Revenu.'),
      service.fermer('d1'),
    ];
    attendre('GET', '/api/soutien/demandes', undefined, []);
    attendre('GET', '/api/soutien/demandes/d1d1d1d1-0000');
    attendre('POST', '/api/soutien/demandes', saisie);
    attendre('POST', '/api/soutien/demandes/d1/commentaires', { texte: 'Merci.' });
    attendre('POST', '/api/soutien/demandes/d1/reouverture', { texte: 'Revenu.' });
    attendre('POST', '/api/soutien/demandes/d1/fermeture', {});
    await Promise.all(appels);
  });

  it('appelle les adresses du soutien de la plateforme', async () => {
    const appels: Promise<unknown>[] = [
      service.file(),
      service.demandeAuSoutien('d2d2d2d2-0000'),
      service.qualifier('d2', 'P1'),
      service.prendreEnCharge('d2'),
      service.commenterAuSoutien('d2', 'Note.', true),
      service.resoudre('d2', 'Fait.'),
      service.fermerAuSoutien('d2'),
    ];
    attendre('GET', '/api/exploitation/billetterie', undefined, []);
    attendre('GET', '/api/exploitation/billetterie/d2d2d2d2-0000');
    attendre('POST', '/api/exploitation/billetterie/d2/qualification', { priorite: 'P1' });
    attendre('POST', '/api/exploitation/billetterie/d2/prise-en-charge', {});
    attendre('POST', '/api/exploitation/billetterie/d2/commentaires', { texte: 'Note.', interne: true });
    attendre('POST', '/api/exploitation/billetterie/d2/resolution', { texte: 'Fait.' });
    attendre('POST', '/api/exploitation/billetterie/d2/fermeture', {});
    await Promise.all(appels);
  });

  it('lit le rapport d’un mois', async () => {
    const rapport = service.rapport('2026-11');
    http.expectOne((r) => r.url === urlApi('/api/exploitation/billetterie/rapport') && r.params.get('mois') === '2026-11')
      .flush({ mois: '2026-11' });
    expect((await rapport).mois).toBe('2026-11');
  });

  it('dit catégories, priorités et échéances en clair', () => {
    expect(libelleDeLaCategorie('SECURITE')).toBe('Sécurité ou confidentialité');
    expect(libelleDeLaCategorie('INCONNUE' as CategorieDeDemande)).toBe('INCONNUE');
    expect(libelleDeLaPriorite('P2')).toBe('P2');
    expect(libelleDeLaPriorite(null)).toBe('Non qualifiée');
    expect(echeanceEnClair({ respect: 'SANS_CIBLE' })).toBe('délai non fixé');
    expect(echeanceEnClair({ respect: 'DEPASSEE', limite: '2026-11-24T16:00:00Z' })).toMatch(/^échéance .+ — échéance dépassée$/);
  });
});
