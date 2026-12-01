import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { instantOuNul, SaisieDAdministration, SaisieDeSuivi, ServiceMedicationEnSad } from './service-medication-en-sad';

/** Addenda 1, Q40 (ADR-0176) : le service de la médication en SAD envoie ce que le serveur attend, et rien d'autre. */
describe('Service de la médication en SAD', () => {
  let http: HttpTestingController;
  let service: ServiceMedicationEnSad;
  const ADRESSE = urlApi('/api/usagers/u%201/sante/suivi-de-la-medication');

  const ADMINISTRATION: SaisieDAdministration = {
    medicament: 'm-1', issue: 'DONNEE', prevueA: '', administreeA: '2026-12-01T08:00', dose: ' 1 comprimé ', voie: 'v-1',
    motif: 'ignoré', realise: '', corrige: '', motifDeCorrection: '',
  };
  const SUIVI: SaisieDeSuivi = {
    medicament: '', observeeA: '2026-12-01T08:30', adhesion: 'a-1', effetsSecondaires: '', reaction: 'Urticaire',
    intervention: 'Médecin avisé', verserLAllergie: false, substance: 'Metoprolol', categorie: 'c-1', criticite: 'k-1',
    ouvrirUneSuite: false, libelleDeLaSuite: 'Réévaluer', echeance: '2026-12-02T09:00', corrige: '', motifDeCorrection: '',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceMedicationEnSad);
  });

  afterEach(() => http.verify());

  it('lit la médication de l’usager', async () => {
    const lecture = service.lire('u 1');
    http.expectOne(ADRESSE).flush({ usager: 'u 1' });
    expect((await lecture).usager).toBe('u 1');
  });

  it('consigne une prise donnée : l’heure en instant, sans motif; une prise non donnée : le motif, sans heure', async () => {
    const donnee = service.administrer('u 1', ADMINISTRATION);
    const requete = http.expectOne(`${ADRESSE}/administrations`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({
      medicament: 'm-1', issue: 'DONNEE', prevueA: null, administreeA: new Date('2026-12-01T08:00').toISOString(),
      dose: '1 comprimé', voie: 'v-1', motif: null, realise: null, correction: null,
    }));
    requete.flush({ usager: 'u 1' });
    await donnee;

    const nonDonnee = service.administrer('u 1', { ...ADMINISTRATION, issue: 'NON_DONNEE', corrige: 'x-1',
      motifDeCorrection: ' Erreur ' });
    const seconde = http.expectOne(`${ADRESSE}/administrations`);
    expect(seconde.request.body).toEqual(jasmine.objectContaining({
      administreeA: null, motif: 'ignoré', correction: { corrige: 'x-1', motif: 'Erreur' },
    }));
    seconde.flush({ usager: 'u 1' });
    await nonDonnee;
  });

  it('consigne un suivi : les suites ne partent que cochées', async () => {
    const sansSuite = service.suivre('u 1', SUIVI);
    const premiere = http.expectOne(`${ADRESSE}/observations`);
    expect(premiere.request.body).toEqual(jasmine.objectContaining({
      medicament: null, adhesion: 'a-1', effetsSecondaires: null, reaction: 'Urticaire', allergie: null, suite: null,
      correction: null,
    }));
    premiere.flush({ usager: 'u 1' });
    await sansSuite;

    const avecSuites = service.suivre('u 1', { ...SUIVI, verserLAllergie: true, ouvrirUneSuite: true });
    const seconde = http.expectOne(`${ADRESSE}/observations`);
    expect(seconde.request.body).toEqual(jasmine.objectContaining({
      allergie: { substance: 'Metoprolol', categorie: 'c-1', criticite: 'k-1' },
      suite: { libelle: 'Réévaluer', echeance: new Date('2026-12-02T09:00').toISOString() },
    }));
    seconde.flush({ usager: 'u 1' });
    await avecSuites;
  });

  it('lit les catégories et criticités d’allergie de l’établissement', async () => {
    const lecture = service.referentiel('criticite-d-allergie');
    http.expectOne(urlApi('/api/referentiels/criticite-d-allergie')).flush([{ id: 'k-1' }]);
    expect((await lecture).length).toBe(1);
  });

  it('une heure vide reste nulle', () => {
    expect(instantOuNul('')).toBeNull();
    expect(instantOuNul(null)).toBeNull();
  });
});
