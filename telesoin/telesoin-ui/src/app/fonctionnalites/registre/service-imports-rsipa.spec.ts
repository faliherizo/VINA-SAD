import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FormatRsipa, RapportRsipa, ServiceImportsRsipa, enBase64 } from './service-imports-rsipa';

/** Addenda 1, Q13 (ADR-0177) : format, essai à blanc et versement d'un fichier du RSIPA. */
describe('Service de l’import du RSIPA', () => {
  let service: ServiceImportsRsipa;
  let http: HttpTestingController;
  const FICHIER = { nom: 'export.csv', contenu: 'Tk0=' };
  const RAPPORT = { nomDuFichier: 'export.csv' } as RapportRsipa;
  const FORMAT = { versions: [] } as unknown as FormatRsipa;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceImportsRsipa);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit le format et en décrit une version : colonnes vides et blancs retirés', async () => {
    const lu = service.format();
    http.expectOne(urlApi('/api/registre-usagers/rsipa/format')).flush(FORMAT);
    expect(await lu).toBe(FORMAT);

    const decrit = service.decrire({ encodage: 'UTF_8', separateur: 'VIRGULE', dates: 'AAAA_MM_JJ',
      systemeSource: ' RSIPA ', colonnes: { NAM: ' NAM ', NOM: '  ', SOMMAIRE_OEMC: undefined, PROFIL_ISO_SMAF: 'P' },
      motif: ' Export réel ' });
    const requete = http.expectOne(urlApi('/api/registre-usagers/rsipa/format'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ encodage: 'UTF_8', separateur: 'VIRGULE', dates: 'AAAA_MM_JJ',
      systemeSource: 'RSIPA', colonnes: { NAM: 'NAM', PROFIL_ISO_SMAF: 'P' }, motif: 'Export réel' });
    requete.flush(FORMAT);
    expect(await decrit).toBe(FORMAT);
  });

  it('essaie puis verse le même fichier, avec les seules décisions prises', async () => {
    const essai = service.essayer(FICHIER);
    const requeteDEssai = http.expectOne(urlApi('/api/registre-usagers/rsipa/essais'));
    expect(requeteDEssai.request.body).toEqual(FICHIER);
    requeteDEssai.flush(RAPPORT);
    expect(await essai).toBe(RAPPORT);

    const versement = service.verser(FICHIER, new Map([[3, 'u-marc'], [4, '']]));
    const requete = http.expectOne(urlApi('/api/registre-usagers/rsipa/versements'));
    expect(requete.request.body).toEqual({ ...FICHIER, decisions: [{ ligne: 3, usager: 'u-marc' }] });
    requete.flush(RAPPORT);
    expect(await versement).toBe(RAPPORT);
  });

  it('rend les octets du fichier en base64, tels quels', async () => {
    const octets = new Uint8Array([0xe9, 0x3b, 0x41]);
    expect(await enBase64(new File([octets], 'a.csv'))).toBe(btoa(String.fromCharCode(0xe9, 0x3b, 0x41)));
  });
});
