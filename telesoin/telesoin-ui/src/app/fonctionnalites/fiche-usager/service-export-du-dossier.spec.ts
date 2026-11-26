import { HttpErrorResponse, HttpHeaders, HttpRequest, HttpResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { RefusDuServeur } from '../../noyau/refus-du-serveur';
import {
  ENTETE_EMPREINTE,
  ExportImpossible,
  FORMATS_D_EXPORT,
  ServiceExportDuDossier,
  messageDeLErreur,
  nomDuFichier,
} from './service-export-du-dossier';

const USAGER = '11111111-1111-4111-8111-111111111111';
const ADRESSE = urlApi(`/api/registre-usagers/${USAGER}/dossier/export`);
const EMPREINTE = 'ab'.repeat(32);

/** La requête d'export du dossier, au format attendu. */
const exportAuFormat = (format: string) => (requete: HttpRequest<unknown>) =>
  requete.url === ADRESSE && requete.params.get('format') === format;

/**
 * Export complet du dossier (critère 3.8, ADR-0054) : l'archive arrive sous son nom et avec son empreinte;
 * chaque échec se dit en clair, avec ce qu'il faut faire.
 */
describe('ServiceExportDuDossier', () => {
  let service: ServiceExportDuDossier;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceExportDuDossier);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reçoit l’archive en Blob, sous le nom donné par le serveur et avec son empreinte', async () => {
    const enCours = service.exporter(USAGER);
    const requete = http.expectOne(exportAuFormat('ARCHIVE'));
    expect(requete.request.method).toBe('GET');
    expect(requete.request.responseType).toBe('blob');
    const contenu = new Blob(['PK']);
    requete.flush(contenu, {
      headers: {
        'Content-Disposition': `attachment; filename="dossier-${USAGER}-2026-11-20.zip"`,
        [ENTETE_EMPREINTE]: EMPREINTE,
      },
    });

    const archive = await enCours;
    expect(archive.nom).toBe(`dossier-${USAGER}-2026-11-20.zip`);
    expect(archive.empreinte).toBe(EMPREINTE);
    expect(archive.contenu).toBe(contenu);
  });

  it('sans nom ni empreinte fournis, un nom par défaut et une empreinte absente', async () => {
    const enCours = service.exporter(USAGER);
    http.expectOne(exportAuFormat('ARCHIVE')).flush(new Blob(['PK']));
    const archive = await enCours;
    expect(archive.nom).toBe('dossier-de-l-usager.zip');
    expect(archive.empreinte).toBeNull();
    expect(nomDuFichier(new HttpResponse<Blob>({ headers: new HttpHeaders({ 'Content-Disposition': 'inline' }) })))
      .toBe('dossier-de-l-usager.zip');
  });

  it('demande le Bundle FHIR R4 au format choisi; sans nom fourni, un nom par défaut en .fhir.json', async () => {
    const enCours = service.exporter(USAGER, 'FHIR_R4');
    const requete = http.expectOne(exportAuFormat('FHIR_R4'));
    expect(requete.request.responseType).toBe('blob');
    requete.flush(new Blob(['{}']), { headers: { [ENTETE_EMPREINTE]: EMPREINTE } });

    const fichier = await enCours;
    expect(fichier.nom).toBe('dossier-de-l-usager.fhir.json');
    expect(fichier.empreinte).toBe(EMPREINTE);
  });

  it('propose l’archive d’abord, puis FHIR R4', () => {
    expect(FORMATS_D_EXPORT().map((format) => format.code)).toEqual(['ARCHIVE', 'FHIR_R4']);
    expect(FORMATS_D_EXPORT()[1].libelle).toContain('FHIR R4');
  });

  it('un refus devient une erreur d’export, dite en clair', async () => {
    const enCours = service.exporter(USAGER);
    http.expectOne(exportAuFormat('ARCHIVE')).flush(new Blob(), { status: 403, statusText: 'Interdit' });
    await expectAsync(enCours).toBeRejectedWithError(ExportImpossible, /permission d'exporter ce dossier/);
  });

  it('un refus reçu en Blob est déclaré avec sa langue, pour être annoncé dans la phrase qui le cite (ADR-0121)', async () => {
    const enCours = service.exporter(USAGER);
    http.expectOne(exportAuFormat('ARCHIVE')).flush(
      new Blob([JSON.stringify({ detail: 'Le dossier est archivé.', langue: 'fr' })]),
      { status: 422, statusText: 'Refusé' },
    );
    await expectAsync(enCours).toBeRejectedWithError(ExportImpossible, 'Le dossier est archivé.');
    expect(TestBed.inject(RefusDuServeur).langueDe('Le dossier est archivé.')).toBe('fr');
  });

  it('enregistre l’archive sous son nom, puis libère l’adresse temporaire', () => {
    const creer = spyOn(URL, 'createObjectURL').and.returnValue('blob:dossier');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');
    const contenu = new Blob(['PK']);

    service.enregistrer({ nom: 'dossier.zip', empreinte: EMPREINTE, contenu });

    expect(creer).toHaveBeenCalledWith(contenu);
    const lien = cliquer.calls.mostRecent().object as HTMLAnchorElement;
    expect(lien.download).toBe('dossier.zip');
    expect(lien.href).toBe('blob:dossier');
    expect(revoquer).toHaveBeenCalledWith('blob:dossier');
  });

  describe('messageDeLErreur', () => {
    const erreur = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

    it('dit chaque refus connu, et quoi faire', async () => {
      expect(await messageDeLErreur(erreur(0))).toContain('injoignable');
      expect(await messageDeLErreur(erreur(403))).toContain("l'administration de votre établissement");
      expect(await messageDeLErreur(erreur(404))).toBe('Cet usager est introuvable dans votre établissement.');
    });

    it('reprend le détail rédigé par le serveur, reçu en Blob', async () => {
      const probleme = new Blob([JSON.stringify({ detail: 'Une règle métier est refusée.' })]);
      expect(await messageDeLErreur(erreur(422, probleme))).toBe('Une règle métier est refusée.');
    });

    it('sans détail lisible, une phrase générale', async () => {
      const generale = /L'export du dossier a échoué/;
      expect(await messageDeLErreur(erreur(500, new Blob(['pas du JSON'])))).toMatch(generale);
      expect(await messageDeLErreur(erreur(500, new Blob([JSON.stringify({ detail: ' ' })])))).toMatch(generale);
      expect(await messageDeLErreur(erreur(500, new Blob([JSON.stringify({ titre: 'x' })])))).toMatch(generale);
      expect(await messageDeLErreur(erreur(500, 'texte'))).toMatch(generale);
      expect(await messageDeLErreur(new Error('autre'))).toMatch(generale);
    });
  });
});
