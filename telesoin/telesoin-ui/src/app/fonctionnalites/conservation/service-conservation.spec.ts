import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  CategorieDeConservation,
  ServiceConservation,
  VueRegle,
  bilanEnClair,
  effetDeLaRegle,
  tailleEnClair,
} from './service-conservation';

/**
 * Conservation, gel et épuration (critère 16.19, ADR-0036) : les adresses du serveur, et ce que
 * l'écran dit en clair de chaque règle et de chaque bilan.
 */
describe('Service de la conservation', () => {
  let service: ServiceConservation;
  let http: HttpTestingController;

  const regle: VueRegle = {
    identifiant: 'r1', version: 2, dureeMois: 24, permanente: false, dureeEnClair: '24 mois',
    pointDeDepart: 'FIN_DU_DERNIER_EPISODE', pointDeDepartEnClair: 'La fin du dernier épisode',
    enVigueurLe: '2026-11-01', referenceDApprobation: 'Règle 4.2', consigneePar: 'admin', consigneeA: '2026-11-01T12:00:00Z',
  };
  const dossier: CategorieDeConservation = {
    identifiant: 'c1', libelle: 'Dossier de l’usager', active: true, objet: 'DOSSIER_DE_L_USAGER',
    objetEnClair: 'Dossier de l’usager', pointsDeDepartAdmis: ['INSCRIPTION'], enVigueur: regle, versions: [regle],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceConservation);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit le calendrier et consigne une version', async () => {
    const lu = service.calendrier();
    http.expectOne(urlApi('/api/conservation/calendrier')).flush({ categories: [], pointsDeDepart: [], fuseau: 'America/Toronto', aujourdhui: '2026-11-19' });
    expect((await lu).fuseau).toBe('America/Toronto');

    const corps = { categorie: 'c1', dureeMois: 24, permanente: false, pointDeDepart: 'INSCRIPTION', enVigueurLe: '2026-11-19', referenceDApprobation: 'R' };
    const consignee = service.consignerUneRegle(corps);
    const requete = http.expectOne(urlApi('/api/conservation/calendrier'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual(corps);
    requete.flush({ identifiant: 'r2', message: 'ok' });
    await consignee;
  });

  it('lit, pose et lève les gels', async () => {
    const lus = service.gels();
    http.expectOne(urlApi('/api/conservation/gels')).flush([]);
    expect(await lus).toEqual([]);

    const pose = service.poserUnGel({ usager: 'u1', categorie: null, motif: 'm', autorite: 'a' });
    const requete = http.expectOne(urlApi('/api/conservation/gels'));
    expect(requete.request.method).toBe('POST');
    requete.flush({ identifiant: 'g1' });
    await pose;

    const levee = service.leverUnGel('g 1', { motif: 'm', autorite: 'a' });
    const lever = http.expectOne(urlApi('/api/conservation/gels/g%201/levee'));
    expect(lever.request.body).toEqual({ motif: 'm', autorite: 'a' });
    lever.flush({ identifiant: 'g1' });
    await levee;
  });

  it('propose, lit, approuve et refuse les épurations', async () => {
    const vue = { identifiant: 'e1', proposeePar: 'ordonnanceur', proposeeA: '', situation: 'EN_ATTENTE', situationEnClair: 'En attente', elements: [], decision: null, rapport: null };

    const liste = service.epurations();
    http.expectOne(urlApi('/api/conservation/epurations')).flush([]);
    await liste;

    const proposee = service.proposer();
    const proposition = http.expectOne(urlApi('/api/conservation/epurations'));
    expect(proposition.request.method).toBe('POST');
    proposition.flush(vue);
    expect((await proposee).identifiant).toBe('e1');

    const lue = service.epuration('e 1');
    http.expectOne(urlApi('/api/conservation/epurations/e%201')).flush(vue);
    await lue;

    const approuvee = service.approuver('e1', null);
    const approbation = http.expectOne(urlApi('/api/conservation/epurations/e1/approbation'));
    expect(approbation.request.body).toEqual({ motif: null });
    approbation.flush(vue);
    await approuvee;

    const refusee = service.refuser('e1', 'Non');
    const refus = http.expectOne(urlApi('/api/conservation/epurations/e1/refus'));
    expect(refus.request.body).toEqual({ motif: 'Non' });
    refus.flush(vue);
    await refusee;

    const archives = service.archives();
    http.expectOne(urlApi('/api/conservation/archives')).flush([]);
    expect(await archives).toEqual([]);

    const paquet = service.paquet('u 1');
    const lecture = http.expectOne(urlApi('/api/conservation/archives/u%201/paquet'));
    expect(lecture.request.responseType).toBe('blob');
    lecture.flush(new Blob(['PK']));
    expect((await paquet).size).toBe(2);
  });

  it('dit en clair l’effet de chaque règle : sans durée fixée, rien n’est détruit', () => {
    expect(effetDeLaRegle(dossier)).toBe('Épurable 24 mois après la fin du dernier épisode, sur approbation seulement.');
    expect(effetDeLaRegle({ ...dossier, enVigueur: null })).toContain('Durée à fixer');
    expect(effetDeLaRegle({ ...dossier, enVigueur: { ...regle, dureeMois: null } })).toContain('Durée à fixer');
    expect(effetDeLaRegle({ ...dossier, enVigueur: { ...regle, dureeMois: null, permanente: true } }))
      .toBe('Conservation permanente : rien n’est détruit.');
    expect(effetDeLaRegle({ ...dossier, objet: null })).toContain('Catégorie documentaire');
  });

  it('dit l’effet d’une règle des pièces jointes : ces pièces seules, ou rien sans catégorie désignée (ADR-0091)', () => {
    const photos: CategorieDeConservation = { ...dossier, objet: 'PIECES_JOINTES', categorieDePiece: 'PHOTO_CLINIQUE' };
    expect(effetDeLaRegle(photos)).toBe('Pièces « PHOTO_CLINIQUE » épurables 24 mois après leur dépôt, sur approbation '
      + 'seulement; le reste du dossier n’est pas touché.');
    expect(effetDeLaRegle({ ...photos, categorieDePiece: null })).toContain('Aucune catégorie de pièce jointe');
    expect(effetDeLaRegle({ ...photos, enVigueur: null })).toContain('Durée à fixer');
  });

  it('dit le bilan en mots, les dossiers archivés compris s’il y en a (ADR-0092)', () => {
    expect(bilanEnClair({ detruits: 2, epargnes: 1, echecs: 0 })).toBe('2 détruit(s), 1 épargné(s), 0 échec(s)');
    expect(bilanEnClair({ detruits: 0, archives: 3, epargnes: 0, echecs: 1 }))
      .toBe('0 détruit(s), 3 archivé(s), 0 épargné(s), 1 échec(s)');
  });

  it('dit l’effet d’une règle qui archive, et la taille d’un paquet (ADR-0092)', () => {
    expect(effetDeLaRegle({ ...dossier, enVigueur: { ...regle, aLEcheance: 'ARCHIVER' } }))
      .toContain('Archivé 24 mois après la fin du dernier épisode');
    expect(tailleEnClair(512)).toBe('512 o');
    expect(tailleEnClair(1536)).toBe('1,5 Ko');
    expect(tailleEnClair(5 * 1024 * 1024)).toBe('5,0 Mo');
  });

  it('une taille en anglais quand la page est servie en anglais (ADR-0121)', () => {
    document.documentElement.lang = 'en';
    try {
      expect(tailleEnClair(512)).toBe('512 B');
      expect(tailleEnClair(1536)).toBe('1.5 KB');
      expect(tailleEnClair(5 * 1024 * 1024)).toBe('5.0 MB');
    } finally {
      document.documentElement.lang = 'fr';
    }
  });
});
