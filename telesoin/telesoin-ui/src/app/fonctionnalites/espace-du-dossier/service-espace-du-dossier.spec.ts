import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Allergie } from '../../partage/modeles-sante';
import { Agenda, Occurrence } from '../planification/service-planification';
import { VueTache } from '../taches/service-taches';
import {
  ServiceEspaceDuDossier,
  ageAu,
  allergieEnEvidence,
  estOuverte,
  namMasque,
  prochainesDe,
} from './service-espace-du-dossier';

function allergie(identifiant: string, gravite: number, opposable = true): Allergie {
  return {
    identifiant, substance: `substance ${identifiant}`, categorie: 'MEDICAMENT', categorieLibelle: 'Médicament',
    criticite: 'HAUTE', criticiteLibelle: 'grave', gravite, statut: 'ACTIVE', statutLibelle: 'Active', opposable,
    consigneeA: '2026-11-01T10:00:00Z', consigneePar: 'inf.tremblay',
  };
}

function occurrence(identifiant: string, usager: string | null, debut: string, fin: string,
  statut: Occurrence['statut'] = 'PREVUE'): Occurrence {
  const choix = { id: 'x', code: null, libelle: 'x' };
  return {
    identifiant, intervention: 'i', jour: debut.slice(0, 10), debut, fin, debutLocal: debut, dureeMinutes: 45,
    mode: choix, service: choix, priorite: choix, lieu: '', equipe: choix, participants: [], competencesRequises: [],
    usager: usager ? { identifiant: usager, nom: 'Louise Tremblay' } : null, statut, libelleStatut: statut,
    motifAnnulation: null, recurrence: '',
  };
}

function tache(identifiant: string, etat: VueTache['etat']): VueTache {
  return { identifiant, etat } as VueTache;
}

/** US-569 : les lectures de l'espace de l'usager, aux adresses existantes, sans annoncer leur échec. */
describe('Lectures de l’espace de l’usager', () => {
  let service: ServiceEspaceDuDossier;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceEspaceDuDossier);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function silencieuse(requete: TestRequest): TestRequest {
    expect(requete.request.context.get(SANS_ANNONCE)).withContext(requete.request.url).toBeTrue();
    return requete;
  }

  it('masque le NAM : les quatre derniers caractères seulement', () => {
    expect(namMasque('TREL 4012 1216')).toBe('•••• 1216');
    expect(namMasque('TREL40121216')).toBe('•••• 1216');
  });

  it('calcule l’âge révolu, anniversaire compris', () => {
    expect(ageAu('1944-12-01', '2026-12-01')).toBe(82);
    expect(ageAu('1944-12-02', '2026-12-01')).toBe(81);
    expect(ageAu('1944-11-30', '2026-12-01')).toBe(82);
    expect(ageAu('1944-01-15', '2026-12-01')).toBe(82);
  });

  it('retient l’allergie opposable la plus grave, à partir de « grave »', () => {
    expect(allergieEnEvidence([])).toBeNull();
    expect(allergieEnEvidence([allergie('legere', 2)])).toBeNull();
    expect(allergieEnEvidence([allergie('infirmee', 4, false)])).toBeNull();
    expect(allergieEnEvidence([allergie('grave', 3), allergie('critique', 4), allergie('autre', 3)])?.identifiant)
      .toBe('critique');
    expect(allergieEnEvidence([allergie('premiere', 3), allergie('seconde', 3)])?.identifiant).toBe('premiere');
  });

  it('ne garde, de l’agenda, que les occurrences à venir de l’usager, non annulées, dans l’ordre', () => {
    const agenda: Agenda = {
      portee: 'MOI', vue: 'SEMAINE', du: '2026-12-01', au: '2026-12-07', fuseau: 'America/Toronto',
      jours: [
        { date: '2026-12-04', libelle: 'jeudi', occurrences: [occurrence('jeudi', 'u-1', '2026-12-04T19:00:00Z', '2026-12-04T20:00:00Z')] },
        {
          date: '2026-12-01', libelle: 'mardi', occurrences: [
            occurrence('passee', 'u-1', '2026-12-01T13:00:00Z', '2026-12-01T13:30:00Z'),
            occurrence('en-cours', 'u-1', '2026-12-01T14:30:00Z', '2026-12-01T15:15:00Z'),
            occurrence('annulee', 'u-1', '2026-12-01T18:00:00Z', '2026-12-01T19:00:00Z', 'ANNULEE'),
            occurrence('autre', 'u-2', '2026-12-01T18:00:00Z', '2026-12-01T19:00:00Z'),
            occurrence('sans-usager', null, '2026-12-01T18:00:00Z', '2026-12-01T19:00:00Z'),
          ],
        },
      ],
    };
    const maintenant = new Date('2026-12-01T15:00:00Z');
    expect(prochainesDe(agenda, 'u-1', maintenant).map((une) => une.identifiant)).toEqual(['en-cours', 'jeudi']);
  });

  it('dit ouverte une tâche à faire ou en cours, non une tâche faite ou annulée', () => {
    expect(['A_FAIRE', 'EN_COURS', 'FAITE', 'ANNULEE'].map((etat) => estOuverte(tache('t', etat as VueTache['etat']))))
      .toEqual([true, true, false, false]);
  });

  it('lit l’identité et le milieu de vie au registre', async () => {
    const identite = service.identite('u 1');
    silencieuse(http.expectOne(urlApi('/api/registre-usagers/u%201'))).flush({ identifiant: 'u 1', nomAffichage: 'L' });
    expect((await identite).nomAffichage).toBe('L');

    const milieu = service.milieuDeVie('u-1');
    silencieuse(http.expectOne(urlApi('/api/registre-usagers/u-1/milieux-de-vie')))
      .flush({ usager: 'u-1', periodes: [], ressources: [] });
    expect((await milieu).periodes).toEqual([]);
  });

  it('lit l’allergie grave dans le dossier de santé', async () => {
    const grave = service.allergieGrave('u-1');
    silencieuse(http.expectOne(urlApi('/api/usagers/u-1/sante'))).flush({
      problemes: [], medication: [], consultations: [],
      allergies: { statut: { etat: 'DOCUMENTE', libelle: 'Documenté', questionPosee: true }, allergies: [allergie('a', 4)] },
    });
    expect((await grave)?.identifiant).toBe('a');
  });

  it('lit les plans et ne garde que ceux qui ont une version en vigueur', async () => {
    const plans = service.plansEnVigueur('u-1');
    silencieuse(http.expectOne(urlApi('/api/plans-d-intervention/usagers/u-1'))).flush([
      { identifiant: 'p-1', versionEnVigueur: 2 },
      { identifiant: 'p-2', versionEnVigueur: null },
      { identifiant: 'p-3' },
    ]);
    expect((await plans).map((plan) => plan.identifiant)).toEqual(['p-1']);
  });

  it('lit les tâches de l’usager et ne garde que les ouvertes', async () => {
    const taches = service.tachesOuvertes('u-1');
    const requete = silencieuse(http.expectOne((r) => r.url === urlApi('/api/taches')));
    expect(requete.request.params.get('usager')).toBe('u-1');
    requete.flush({ elements: [tache('a', 'A_FAIRE'), tache('b', 'FAITE')], numeroPage: 0, taillePage: 25, total: 2 });
    expect((await taches).map((une) => une.identifiant)).toEqual(['a']);
  });

  it('lit l’agenda de la semaine pour les prochaines interventions', async () => {
    const prochaines = service.prochainesInterventions('u-1', new Date('2026-12-01T00:00:00Z'));
    const requete = silencieuse(http.expectOne((r) => r.url === urlApi('/api/planification/agenda')));
    expect(requete.request.params.get('vue')).toBe('SEMAINE');
    requete.flush({ portee: 'MOI', vue: 'SEMAINE', du: '', au: '', fuseau: '', jours: [] });
    expect(await prochaines).toEqual([]);
  });

  it('lit les trois éléments les plus récents de la chronologie', async () => {
    const notes = service.dernieresNotes('u-1');
    const requete = silencieuse(
      http.expectOne((r) => r.url === urlApi('/api/registre-usagers/u-1/dossier/chronologie')),
    );
    expect(requete.request.params.get('page')).toBe('0');
    expect(requete.request.params.get('taille')).toBe('3');
    requete.flush({ page: { elements: [{ identifiant: 'n-1' }], numeroPage: 0, taillePage: 3, total: 1 }, rubriques: [] });
    expect((await notes).map((note) => note.identifiant)).toEqual(['n-1']);
  });
});
