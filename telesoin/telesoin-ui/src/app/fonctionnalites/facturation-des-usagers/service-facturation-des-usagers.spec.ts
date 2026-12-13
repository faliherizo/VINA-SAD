import { HttpHeaders, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { MOIS_CLOS, RELEVE_CLOS, TABLEAU } from './donnees-de-test';
import { ServiceFacturationDesUsagers, enregistrer, moisPrecedent, nomDuFichier } from './service-facturation-des-usagers';

const EXPLOITATION = urlApi('/api/exploitation/facturation-des-usagers');
const ETABLISSEMENT = urlApi('/api/facturation-des-usagers/releves');

/** Les adresses de la facturation des usagers (US-630) : deux familles, deux publics. */
describe('ServiceFacturationDesUsagers', () => {
  let service: ServiceFacturationDesUsagers;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceFacturationDesUsagers);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit le tableau de bord, la grille, le relevé et l’historique de l’exploitation', async () => {
    const tableau = service.tableauDeBord('2027-03');
    http.expectOne(`${EXPLOITATION}/tableau-de-bord?mois=2027-03`).flush(TABLEAU);
    expect(await tableau).toEqual(TABLEAU);

    const grille = service.grille('SQ-CN');
    http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/grille`).flush({ etablissement: 'SQ-CN', versions: [] });
    expect((await grille).etablissement).toBe('SQ-CN');

    const releve = service.releveDeLExploitation('SQ-CN', '2027-03');
    http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/releves/2027-03`).flush(RELEVE_CLOS);
    expect((await releve).etat).toBe('CLOS');

    const historique = service.historiqueDeLExploitation('SQ-CN');
    http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/releves`).flush([MOIS_CLOS]);
    expect(await historique).toEqual([MOIS_CLOS]);
  });

  it('écrit la grille, clôt le mois et émet un avoir', async () => {
    const saisie = { modele: 'USAGERS' as const, seuilDAlerte: 80, prix: [] };
    const definie = service.definirLaGrille('SQ-CN', saisie);
    const put = http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/grille`);
    expect(put.request.method).toBe('PUT');
    expect(put.request.body).toEqual(saisie);
    put.flush({ etablissement: 'SQ-CN', versions: [] });
    await definie;

    const close = service.clore('SQ-CN', '2027-03');
    const cloture = http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/releves/2027-03/cloture`);
    expect(cloture.request.method).toBe('POST');
    cloture.flush(RELEVE_CLOS);
    await close;

    const emis = service.emettreUnAvoir('SQ-CN', '2027-03', '2.50', 'Usager hospitalisé');
    const avoir = http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/releves/2027-03/avoirs`);
    expect(avoir.request.body).toEqual({ montant: '2.50', motif: 'Usager hospitalisé' });
    avoir.flush(RELEVE_CLOS);
    await emis;
  });

  it('lit les relevés, le détail paginé et l’historique de l’établissement', async () => {
    const releve = service.releve('2027-03');
    http.expectOne(`${ETABLISSEMENT}/2027-03`).flush(RELEVE_CLOS);
    expect((await releve).montantNet).toBe('52.50');

    const lignes = service.lignes('2027-03', 2, 10);
    http.expectOne(`${ETABLISSEMENT}/2027-03/lignes?page=2&taille=10`)
      .flush({ elements: [], numeroPage: 2, taillePage: 10, total: 0 });
    expect((await lignes).numeroPage).toBe(2);

    const historique = service.historique();
    http.expectOne(ETABLISSEMENT).flush([MOIS_CLOS]);
    expect((await historique).length).toBe(1);
  });

  it('télécharge un export sous le nom que le serveur propose, ou un nom générique', async () => {
    const exploitation = service.exporterPourLExploitation('SQ-CN', '2027-03', 'CSV');
    http.expectOne(`${EXPLOITATION}/etablissements/SQ-CN/releves/2027-03/export?format=CSV`).flush(new Blob(['a']), {
      headers: new HttpHeaders({ 'Content-Disposition': 'attachment; filename="releve-SQ-CN-2027-03.csv"' }),
    });
    expect((await exploitation).nom).toBe('releve-SQ-CN-2027-03.csv');

    const etablissement = service.exporter('2027-03', 'PDF');
    http.expectOne(`${ETABLISSEMENT}/2027-03/export?format=PDF`).flush(new Blob(['b']));
    const fichier = await etablissement;
    expect(fichier.nom).toBe('releve.pdf');
    expect(fichier.contenu.size).toBe(1);
  });

  it('nomme, date et enregistre', () => {
    expect(nomDuFichier(null, 'JSON')).toBe('releve.json');
    expect(nomDuFichier('attachment', 'CSV')).toBe('releve.csv');
    expect(nomDuFichier('attachment; filename="x.pdf"', 'PDF')).toBe('x.pdf');
    expect(moisPrecedent(new Date(2027, 0, 15))).toBe('2026-12');
    expect(moisPrecedent(new Date(2027, 9, 1))).toBe('2027-09');

    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    const revoquer = spyOn(URL, 'revokeObjectURL').and.callThrough();
    enregistrer({ contenu: new Blob(['x']), nom: 'releve.csv' });
    expect(clic).toHaveBeenCalled();
    expect(revoquer).toHaveBeenCalled();
  });
});
