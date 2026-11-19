import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  FinaliteDeLUsager,
  ServiceConsentements,
  effetEnClair,
  etatEnClair,
  natureEnClair,
  naturesAdmises,
} from './service-consentements';

/**
 * Consentements par finalité (critère 16.18) : les adresses du serveur, et ce que l'écran dit en clair
 * — l'état, la nature d'une déclaration, l'effet sur le traitement encadré — sans s'en remettre à la
 * couleur.
 */
describe('Service des consentements par finalité', () => {
  let service: ServiceConsentements;
  let http: HttpTestingController;

  const finalite: FinaliteDeLUsager = {
    identifiant: 'f1', libelle: 'Recherche', active: true, traitement: 'RECHERCHE',
    traitementEnClair: 'la recherche', consentementExige: true, etat: 'NON_DECLARE', admis: false, historique: [],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceConsentements);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('cherche les usagers au registre, par page, avec le terme s’il y en a un', async () => {
    const tous = service.usagers('  ');
    const sansTerme = http.expectOne((r) => r.url === urlApi('/api/registre-usagers'));
    expect(sansTerme.request.params.has('terme')).toBeFalse();
    sansTerme.flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
    await tous;

    const cherches = service.usagers(' Boucher ', 1);
    const avecTerme = http.expectOne((r) => r.url === urlApi('/api/registre-usagers'));
    expect(avecTerme.request.params.get('terme')).toBe('Boucher');
    expect(avecTerme.request.params.get('page')).toBe('1');
    avecTerme.flush({ elements: [], numeroPage: 1, taillePage: 25, total: 0 });
    await cherches;
  });

  it('lit les finalités, consigne une déclaration et lit les moyens de recueil', async () => {
    const lues = service.finalites('u 1');
    http.expectOne(urlApi('/api/registre-usagers/u%201/consentements-par-finalite')).flush([finalite]);
    expect((await lues)[0].libelle).toBe('Recherche');

    const consignee = service.declarer('u 1', { finalite: 'f1', nature: 'REVOCATION', moyen: 'm1' });
    const requete = http.expectOne(urlApi('/api/registre-usagers/u%201/consentements-par-finalite'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ finalite: 'f1', nature: 'REVOCATION', moyen: 'm1' });
    requete.flush({ identifiant: 'd1', message: 'Déclaration consignée.' });
    await consignee;

    const moyens = service.moyens();
    http.expectOne(urlApi('/api/referentiels/moyen-de-recueil-du-consentement')).flush([{ id: 'm1', libelle: 'Écrit' }]);
    expect((await moyens)[0].libelle).toBe('Écrit');
  });

  it('dit l’état et la nature en clair', () => {
    expect(etatEnClair('ACCORDE')).toBe('Accordé');
    expect(etatEnClair('REFUSE')).toBe('Refusé');
    expect(etatEnClair('REVOQUE')).toBe('Révoqué');
    expect(etatEnClair('NON_DECLARE')).toBe('Rien de consigné');
    expect(natureEnClair('ACCORD')).toBe('Accord');
    expect(natureEnClair('REFUS')).toBe('Refus');
    expect(natureEnClair('REVOCATION')).toBe('Révocation');
  });

  it('ne propose que les déclarations que l’état admet', () => {
    expect(naturesAdmises('ACCORDE')).toEqual(['REVOCATION', 'ACCORD']);
    expect(naturesAdmises('REFUSE')).toEqual(['ACCORD']);
    expect(naturesAdmises('REVOQUE')).toEqual(['ACCORD', 'REFUS']);
    expect(naturesAdmises('NON_DECLARE')).toEqual(['ACCORD', 'REFUS']);
  });

  it('dit l’effet de la finalité sur le traitement qu’elle encadre', () => {
    expect(effetEnClair(finalite)).toBe('Consentement exigé : rien n’agit sans accord. Refusé aujourd’hui.');
    expect(effetEnClair({ ...finalite, consentementExige: false, admis: true }))
      .toBe('Agit tant que l’usager ne s’y oppose pas. Permis aujourd’hui.');
    expect(effetEnClair({ ...finalite, traitement: null })).toContain('Ne gouverne aucun traitement');
  });
});
