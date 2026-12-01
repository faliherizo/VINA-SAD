import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ServiceSignatures, VueRegle, regleEnClair } from './service-signatures';

/** Adresses de la signature des documents cliniques (critère 4.8, ADR-0041). */
describe('ServiceSignatures', () => {
  let service: ServiceSignatures;
  let serveur: HttpTestingController;
  const document = urlApi('/api/signatures/usagers/u%201/documents/version-de-plan/p-v1');

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceSignatures);
    serveur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => serveur.verify());

  it('lit l’état d’un document, adresse échappée', async () => {
    const lu = service.document('u 1', 'version-de-plan', 'p-v1');
    serveur.expectOne(document).flush({ etat: 'NON_SIGNE' });
    expect((await lu).etat).toBe('NON_SIGNE');
  });

  it('signe, cosigne, approuve et refuse à l’adresse de chaque acte', async () => {
    for (const [action, suite] of [['SIGNER', 'signature'], ['COSIGNER', 'cosignature'],
      ['APPROUVER', 'approbation']] as const) {
      const fait = service.agir('u 1', 'version-de-plan', 'p-v1', action);
      const requete = serveur.expectOne(`${document}/${suite}`);
      expect(requete.request.method).toBe('POST');
      requete.flush({ etat: 'SIGNE' });
      await fait;
    }
    const refus = service.refuser('u 1', 'version-de-plan', 'p-v1', 'COSIGNATURE', 'Imprécis');
    const requete = serveur.expectOne(`${document}/refus`);
    expect(requete.request.body).toEqual({ etape: 'COSIGNATURE', motif: 'Imprécis' });
    requete.flush({ etat: 'REFUSE' });
    expect((await refus).etat).toBe('REFUSE');
  });

  it('vérifie la signature d’un document par une simple lecture (ADR-0093)', async () => {
    const verifiee = service.verifier('u 1', 'version-de-plan', 'p-v1');
    const requete = serveur.expectOne(`${document}/verification`);
    expect(requete.request.method).toBe('GET');
    requete.flush({ contenuIntegre: true, sceaux: [] });
    expect((await verifiee).contenuIntegre).toBeTrue();
  });

  it('lit la file, lit et publie les règles', async () => {
    const file = service.aTraiter();
    serveur.expectOne(urlApi('/api/signatures/a-traiter')).flush([]);
    expect(await file).toEqual([]);
    const regles = service.regles();
    serveur.expectOne(urlApi('/api/signatures/regles')).flush({ types: [] });
    await regles;
    const publiee = service.publier({ type: 'fiche-de-formulaire', enVigueurLe: '2026-11-19', signatureRequise: true,
      roleCosignataire: null, roleApprobateur: 'PILOTAGE', motif: 'm' });
    const requete = serveur.expectOne(urlApi('/api/signatures/regles'));
    expect(requete.request.method).toBe('POST');
    requete.flush({ types: [] });
    await publiee;
  });

  it('dit la règle en une phrase', () => {
    const regle: VueRegle = {
      version: 2, enVigueurLe: '2026-11-19', signatureRequise: true, cosignataire: { code: 'S', libelle: 'Supervision' },
      approbateur: { code: 'P', libelle: 'Pilotage' }, publication: null,
    };
    expect(regleEnClair(null)).toContain('Aucune règle');
    expect(regleEnClair(regle)).toBe('Signature de l’auteur requise, puis cosignature par le rôle « Supervision », '
      + 'puis approbation par le rôle « Pilotage » (règle version 2).');
    expect(regleEnClair({ ...regle, signatureRequise: false, cosignataire: null, approbateur: null }))
      .toBe('Signature facultative (règle version 2).');
  });

  it('dit un circuit à N étapes, groupe et nombre de signatures compris (ADR-0173)', () => {
    const circuit: VueRegle = {
      version: 1, enVigueurLe: '2026-12-01', signatureRequise: true, cosignataire: null, approbateur: null,
      publication: null, declinaison: 'psi', etapes: [
        { rang: 1, nature: 'COSIGNATURE', groupe: { nature: 'ROLE', code: 'S', libelle: 'Supervision clinique' },
          signaturesRequises: 2 },
        { rang: 2, nature: 'APPROBATION', groupe: { nature: 'EQUIPE', code: 'e', libelle: 'Équipe de soins' },
          signaturesRequises: 1 },
      ],
    };
    expect(regleEnClair(circuit)).toBe('Signature de l’auteur requise, puis circuit : 1. Cosignature — Supervision '
      + 'clinique ×2; 2. Approbation — Équipe de soins ×1 (règle version 1).');
    expect(regleEnClair({ ...circuit, etapes: [] })).toBe('Signature de l’auteur requise (règle version 1).');
  });

  it('publie un circuit décliné par type de plan', async () => {
    const publiee = service.publier({ type: 'version-de-plan', declinaison: 'psi', enVigueurLe: '2026-12-01',
      signatureRequise: true, etapes: [{ nature: 'COSIGNATURE', groupe: 'ROLE', code: 'S', signaturesRequises: 2 }],
      motif: 'm' });
    const requete = serveur.expectOne(urlApi('/api/signatures/regles'));
    expect(requete.request.body.etapes[0].signaturesRequises).toBe(2);
    expect(requete.request.body.declinaison).toBe('psi');
    requete.flush({ types: [] });
    await publiee;
  });
});
