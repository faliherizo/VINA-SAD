import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  FicheDuDictionnaire,
  ServiceDictionnaireDesInterventions,
  dureeOuRien,
  etatDeLaFiche,
  texteOuRien,
} from './service-dictionnaire-des-interventions';

/**
 * Dictionnaire des interventions et des services (critère 11.4) : chaque geste part à l'adresse de sa
 * valeur, une saisie vide part comme « aucune », et l'état d'une fiche se lit en clair.
 */
describe('Dictionnaire des interventions et des services', () => {
  let service: ServiceDictionnaireDesInterventions;
  let http: HttpTestingController;
  const fiche: FicheDuDictionnaire = {
    type: 'service-offert', valeur: 'v1', code: 'SOINS', libelle: 'Soins infirmiers', active: true, codeExterne: null,
    definition: null, unite: null, dureeNormeeMinutes: null, valideDu: null, valideAu: null, correspondances: [],
  };
  const adresse = urlApi('/api/dictionnaire-des-interventions/service-offert/v1');

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceDictionnaireDesInterventions);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulte, lit les options et donne l’adresse du CSV', async () => {
    const fiches = service.consulter();
    http.expectOne(urlApi('/api/dictionnaire-des-interventions')).flush([fiche]);
    expect((await fiches).length).toBe(1);

    const unites = service.options('unite-de-mesure');
    http.expectOne(urlApi('/api/referentiels/unite-de-mesure')).flush([{ id: 'u', code: 'HEURE', libelle: 'Heure' }]);
    expect((await unites)[0].code).toBe('HEURE');
    expect(service.adresseCsv()).toBe(urlApi('/api/dictionnaire-des-interventions/csv'));
  });

  it('définit, ajoute et ferme une correspondance, chacun à son adresse', async () => {
    const definie = service.definir(fiche, { definition: 'D', unite: null, dureeNormeeMinutes: 45, valideDu: null,
      valideAu: null });
    const definition = http.expectOne(adresse);
    expect(definition.request.method).toBe('PUT');
    expect(definition.request.body.dureeNormeeMinutes).toBe(45);
    definition.flush(null);
    await definie;

    const ajoutee = service.ajouterUneCorrespondance(fiche, { nomenclature: 'n', code: 'C', libelle: null,
      valideDu: null, valideAu: null });
    const ajout = http.expectOne(`${adresse}/correspondances`);
    expect(ajout.request.method).toBe('POST');
    ajout.flush(null);
    await ajoutee;

    const fermee = service.fermerUneCorrespondance(fiche, 'c1', ' ');
    const fermeture = http.expectOne(`${adresse}/correspondances/c1/fermeture`);
    expect(fermeture.request.body).toEqual({ le: null });
    fermeture.flush(null);
    await fermee;

    const retiree = service.retirerUneCorrespondance(fiche, 'c 2');
    const retrait = http.expectOne(`${adresse}/correspondances/c%202/retrait`);
    expect(retrait.request.method).toBe('POST');
    retrait.flush(null);
    await retiree;
  });

  it('dit en clair l’état d’une fiche et normalise les saisies', () => {
    expect(etatDeLaFiche(fiche)).toBe('À documenter');
    const documentee: FicheDuDictionnaire = { ...fiche, definition: 'D', correspondances: [
      { identifiant: 'c1', nomenclature: { identifiant: 'n', code: 'I_CLSC', libelle: 'I-CLSC' }, code: 'A',
        libelle: null, valideDu: '2026-01-01', valideAu: null, enVigueur: true, retiree: false },
      { identifiant: 'c2', nomenclature: { identifiant: 'n', code: 'I_CLSC', libelle: 'I-CLSC' }, code: 'B',
        libelle: null, valideDu: '2025-01-01', valideAu: '2026-01-01', enVigueur: false, retiree: false }] };
    expect(etatDeLaFiche(documentee)).toBe('Documentée · 1 correspondance(s) en vigueur');
    expect(texteOuRien('  ')).toBeNull();
    expect(texteOuRien(undefined)).toBeNull();
    expect(texteOuRien(' a ')).toBe('a');
    expect(dureeOuRien('')).toBeNull();
    expect(dureeOuRien(null)).toBeNull();
    expect(dureeOuRien(undefined)).toBeNull();
    expect(dureeOuRien('45')).toBe(45);
    expect(dureeOuRien(30)).toBe(30);
    expect(dureeOuRien('4.5')).toBeNull();
  });
});
