import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  FiltresDuDossier,
  ServiceChronologieDuDossier,
  filtresVides,
  nombreDeFiltres,
  parametresDe,
} from './service-chronologie-du-dossier';

const PAGE_VIDE = { elements: [], numeroPage: 0, taillePage: 25, total: 0 };

/**
 * Chronologie et historique du dossier (critères 3.4 et 3.6, ADR-0042) : seuls les filtres donnés partent,
 * les rubriques répétées; l'équipe ne s'applique qu'à la chronologie.
 */
describe('ServiceChronologieDuDossier', () => {
  let service: ServiceChronologieDuDossier;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceChronologieDuDossier);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('compte les filtres donnés, les rubriques pour un seul', () => {
    expect(nombreDeFiltres(filtresVides())).toBe(0);
    const filtres: FiltresDuDossier = {
      rubriques: ['NOTE_D_INTERVENTION', 'ALERTE'],
      du: '2026-11-01',
      au: ' ',
      auteur: 'inf',
      equipe: '',
      texte: 'chute',
      service: '',
      acte: '',
    };
    expect(nombreDeFiltres(filtres)).toBe(4);
  });

  it("n'envoie que les filtres donnés; l'équipe seulement pour la chronologie", () => {
    const filtres: FiltresDuDossier = {
      rubriques: ['NOTE_D_INTERVENTION', 'ALERTE'],
      du: '2026-11-01',
      au: '',
      auteur: ' inf.a ',
      equipe: 'e1',
      texte: '',
      service: '',
      acte: '',
    };
    const avecEquipe = parametresDe(filtres, 2, true);
    expect(avecEquipe.getAll('rubriques')).toEqual(['NOTE_D_INTERVENTION', 'ALERTE']);
    expect(avecEquipe.get('du')).toBe('2026-11-01');
    expect(avecEquipe.has('au')).toBeFalse();
    expect(avecEquipe.get('auteur')).toBe('inf.a');
    expect(avecEquipe.get('equipe')).toBe('e1');
    expect(avecEquipe.has('texte')).toBeFalse();
    expect(avecEquipe.get('page')).toBe('2');
    expect(avecEquipe.get('taille')).toBe('10');
    expect(parametresDe(filtres, 0, false).has('equipe')).toBeFalse();
  });

  it("n'envoie le service et l'acte réalisé que pour la chronologie, et les compte comme filtres", () => {
    const filtres = { ...filtresVides(), service: ' s-1 ', acte: 't-1' };
    expect(nombreDeFiltres(filtres)).toBe(2);
    const chronologie = parametresDe(filtres, 0, true);
    expect(chronologie.get('service')).toBe('s-1');
    expect(chronologie.get('acte')).toBe('t-1');
    const historique = parametresDe(filtres, 0, false);
    expect(historique.has('service')).toBeFalse();
    expect(historique.has('acte')).toBeFalse();
  });

  it('lit la chronologie et l’historique aux adresses du dossier', async () => {
    const chronologie = service.chronologie('u 1', { ...filtresVides(), equipe: 'e1' }, 1);
    const requete = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/u%201/dossier/chronologie'));
    expect(requete.request.params.get('equipe')).toBe('e1');
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush({ page: PAGE_VIDE, rubriques: [{ code: 'NOTE_D_INTERVENTION', libelle: "Note d'intervention" }] });
    expect((await chronologie).rubriques.length).toBe(1);

    const historique = service.historique('u1', { ...filtresVides(), equipe: 'e1' });
    const requeteHistorique = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/u1/dossier/historique'));
    expect(requeteHistorique.request.params.has('equipe')).toBeFalse();
    requeteHistorique.flush({ page: PAGE_VIDE, rubriques: [] });
    expect((await historique).page.total).toBe(0);
  });

  it("lit les équipes pour le filtre, et n'en propose aucune sans droit de les lire", async () => {
    const lues = service.equipes();
    http.expectOne(urlApi('/api/organisation/equipes')).flush([{ identifiant: 'e1', libelle: 'SAD Nord' }]);
    expect((await lues).length).toBe(1);

    const refusees = service.equipes();
    http.expectOne(urlApi('/api/organisation/equipes')).flush('refus', { status: 403, statusText: 'Forbidden' });
    expect(await refusees).toEqual([]);
  });
});
