import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import {
  CATEGORIES,
  EvenementDeDemande,
  Orientation,
  ServiceDemandes,
  delaiEnClair,
  urgenceRedite,
  destinataireEnClair,
  instantOuRien,
  natureEnClair,
  texteOuRien,
} from './service-demandes';

/**
 * Demandes de services (critères 2.1 à 2.5) : chaque geste part à son adresse, un texte vide part
 * comme « aucun » — c'est le serveur qui dit s'il fallait un motif —, et les délais se lisent en clair.
 */
describe('Demandes de services', () => {
  let service: ServiceDemandes;
  let http: HttpTestingController;
  const page = { elements: [], numeroPage: 0, taillePage: 25, total: 0 };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceDemandes);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit la file par catégorie, avec le service s’il y en a un, et ses compteurs', async () => {
    const toutes = service.file('OUVERTES', '');
    const sansService = http.expectOne((r) => r.url === urlApi('/api/demandes'));
    expect(sansService.request.params.get('categorie')).toBe('OUVERTES');
    expect(sansService.request.params.has('service')).toBeFalse();
    sansService.flush(page);
    await toutes;

    const urgentes = service.file('URGENTES', 's1', 2);
    const avecService = http.expectOne((r) => r.url === urlApi('/api/demandes'));
    expect(avecService.request.params.get('service')).toBe('s1');
    expect(avecService.request.params.get('page')).toBe('2');
    avecService.flush(page);
    await urgentes;

    const parTerritoire = service.file('OUVERTES', '', 0, 'GASPE');
    const avecTerritoire = http.expectOne((r) => r.url === urlApi('/api/demandes'));
    expect(avecTerritoire.request.params.get('territoire')).toBe('GASPE');
    expect(avecTerritoire.request.params.has('service')).toBeFalse();
    avecTerritoire.flush(page);
    await parTerritoire;

    const compteurs = service.compteurs();
    http.expectOne(urlApi('/api/demandes/compteurs')).flush({ OUVERTES: 3 });
    expect((await compteurs).OUVERTES).toBe(3);
  });

  it('nomme les catégories de la file dans l’ordre où l’écran les propose', () => {
    expect(CATEGORIES().map((categorie) => categorie.libelle)).toEqual([
      'Toutes', 'Nouvelles', 'Urgentes', 'Incomplètes', 'Assignées', 'En attente', 'Échues',
    ]);
  });

  it('lit les territoires de l’établissement; un refus rend une liste vide (US-574)', async () => {
    const lus = service.territoires();
    http.expectOne(urlApi('/api/organisation/territoires')).flush([{ code: 'GASPE', libelle: 'Gaspé', pointsDeService: 1, actif: true }]);
    expect((await lus).map((t) => t.code)).toEqual(['GASPE']);

    const refuses = service.territoires();
    http.expectOne(urlApi('/api/organisation/territoires')).flush({}, { status: 403, statusText: 'Forbidden' });
    expect(await refuses).toEqual([]);
  });

  it('reçoit, lit et fait avancer une demande, un motif vide partant comme « aucun »', async () => {
    const recue = service.recevoir({
      usager: 'u', service: 's', programme: null, territoire: null, provenance: 'p', priorite: 'r', echeance: null,
      objet: 'o', elementsManquants: null, equipe: 'e', recueA: null,
    });
    const reception = http.expectOne(urlApi('/api/demandes'));
    expect(reception.request.method).toBe('POST');
    reception.flush({});
    await recue;

    const lue = service.consulter('d 1');
    http.expectOne(urlApi('/api/demandes/d%201')).flush({});
    await lue;

    const transition = service.transiter('d1', 'SUSPENDRE', '  ');
    const requete = http.expectOne(urlApi('/api/demandes/d1/transitions'));
    expect(requete.request.body).toEqual({ transition: 'SUSPENDRE', motif: null });
    requete.flush({});
    await transition;
  });

  it('assigne, priorise, reporte, complète et déclare la première intervention à leurs adresses', async () => {
    const gestes: [Promise<unknown>, string, unknown][] = [
      [service.assigner('d1', '', 'Retour'), '/api/demandes/d1/assignation', { intervenant: null, motif: 'Retour' }],
      [service.prioriser('d1', 'p1', 'Plaie'), '/api/demandes/d1/priorite', { priorite: 'p1', motif: 'Plaie' }],
      [service.reporter('d1', '', 'Levée'), '/api/demandes/d1/echeance', { echeance: null, motif: 'Levée' }],
      [service.completer('d1', ' '), '/api/demandes/d1/completude', { elementsManquants: null }],
      [service.declarerPremiereIntervention('d1', '2027-03-01T10:00'), '/api/demandes/d1/premiere-intervention',
        { le: new Date('2027-03-01T10:00').toISOString() }],
    ];
    for (const [promesse, adresse, corps] of gestes) {
      const requete = http.expectOne(urlApi(adresse));
      expect(requete.request.body).toEqual(corps);
      requete.flush({});
      await promesse;
    }
  });

  it('oriente, répond, commente et lit les orientations', async () => {
    const appels: [() => Promise<unknown>, string, string][] = [
      [() => service.orientations('d1'), 'GET', '/api/demandes/d1/orientations'],
      [() => service.orienter('d1', 'e2', 'Secteur'), 'POST', '/api/demandes/d1/orientations'],
      [() => service.aRepondre(), 'GET', '/api/demandes/orientations/a-repondre'],
      [() => service.repondre('o1', 'REFUSEE', 'Pas de place'), 'POST', '/api/demandes/orientations/o1/reponse'],
      [() => service.commenter('o1', 'Jeudi'), 'POST', '/api/demandes/orientations/o1/commentaires'],
    ];
    for (const [appel, methode, adresse] of appels) {
      const promesse = appel();
      http.expectOne({ method: methode, url: urlApi(adresse) }).flush([]);
      await promesse;
    }
  });

  it('oriente vers un partenaire du répertoire, et ne propose que ceux qui couvrent le service (ADR-0047)', async () => {
    const orientation = service.orienter('d1', 'partenaire:p1', '  ');
    const requete = http.expectOne({ method: 'POST', url: urlApi('/api/demandes/d1/orientations') });
    expect(requete.request.body).toEqual({ equipe: null, partenaire: 'p1', motif: null });
    requete.flush({});
    await orientation;

    const equipe = service.orienter('d1', 'e2', 'Secteur');
    const versLEquipe = http.expectOne(urlApi('/api/demandes/d1/orientations'));
    expect(versLEquipe.request.body).toEqual({ equipe: 'e2', partenaire: null, motif: 'Secteur' });
    versLEquipe.flush({});
    await equipe;

    const lus = service.partenairesPour('soins');
    http.expectOne(urlApi('/api/partenaires')).flush([
      { identifiant: 'p1', fiche: { nom: 'EÉSAD' }, recoitDesOrientations: true, servicesCouverts: [{ identifiant: 'soins' }] },
      { identifiant: 'p2', fiche: { nom: 'Suspendu' }, recoitDesOrientations: false, servicesCouverts: [{ identifiant: 'soins' }] },
      { identifiant: 'p3', fiche: { nom: 'Autre service' }, recoitDesOrientations: true, servicesCouverts: [] },
    ]);
    expect(await lus).toEqual([{ identifiant: 'p1', nom: 'EÉSAD' }]);

    const refuses = service.partenairesPour('soins');
    const refus = http.expectOne(urlApi('/api/partenaires'));
    expect(refus.request.context.get(SANS_ANNONCE)).withContext('un refus du répertoire ne s’annonce pas').toBeTrue();
    refus.flush({}, { status: 403, statusText: 'Forbidden' });
    expect(await refuses).toEqual([]);
  });

  it('lit équipes et référentiels sans annoncer leur échec quand l’écran s’en passe, et l’annonce sinon', async () => {
    const lectures: [() => Promise<unknown>, string, boolean][] = [
      [() => service.equipes(true), '/api/organisation/equipes', true],
      [() => service.options('priorite-de-demande', true), '/api/referentiels/priorite-de-demande', true],
      [() => service.equipes(), '/api/organisation/equipes', false],
      [() => service.options('priorite-de-demande'), '/api/referentiels/priorite-de-demande', false],
    ];
    for (const [lire, adresse, facultative] of lectures) {
      const promesse = lire();
      const requete = http.expectOne(urlApi(adresse));
      expect(requete.request.context.get(SANS_ANNONCE)).withContext(adresse).toBe(facultative);
      requete.flush([]);
      await promesse;
    }
  });

  it('dit à qui une orientation est adressée : équipe, partenaire, ou destinataire retiré', () => {
    const base = { destinataire: null, partenaire: null } as unknown as Orientation;
    expect(destinataireEnClair({ ...base, destinataire: { identifiant: 'e', libelle: 'Équipe Est' } } as Orientation))
      .toBe('Équipe Est');
    expect(destinataireEnClair({ ...base, partenaire: { identifiant: 'p', nom: 'EÉSAD' } })).toBe('EÉSAD');
    expect(destinataireEnClair(base)).toBe('Destinataire retiré');
  });

  it('tient les listes d’attente et lit référentiels, équipes et usagers', async () => {
    const appels: [Promise<unknown>, string, unknown][] = [
      [service.inscrire('d1'), '/api/demandes/d1/liste-d-attente', {}],
      [service.changerDePriorite('i1', 'p1', 'Aidant épuisé'), '/api/demandes/listes-d-attente/i1/priorite', []],
      [service.sortir('i1', 'Prise en charge'), '/api/demandes/listes-d-attente/i1/sortie', []],
      [service.historique('i1'), '/api/demandes/listes-d-attente/i1/historique', []],
      [service.options('priorite-de-demande'), '/api/referentiels/priorite-de-demande', []],
      [service.equipes(), '/api/organisation/equipes', []],
    ];
    for (const [promesse, adresse, reponse] of appels) {
      http.expectOne(urlApi(adresse)).flush(reponse as object);
      await promesse;
    }

    const liste = service.liste('s1');
    const requete = http.expectOne((r) => r.url === urlApi('/api/demandes/listes-d-attente'));
    expect(requete.request.params.get('service')).toBe('s1');
    requete.flush(page);
    await liste;

    const usagers = service.rechercherDesUsagers(' Bou ');
    const recherche = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche'));
    expect(recherche.request.params.get('nom')).toBe('Bou');
    recherche.flush({ ...page, elements: [{ identifiant: 'u1', nomAffichage: 'Boucher, Sophie', namFormate: 'x' }] });
    expect((await usagers).length).toBe(1);
  });

  it('écrit les délais, les textes et les instants en clair', () => {
    expect(delaiEnClair(null)).toBe('non atteint');
    // L'API omet le champ d'un jalon non atteint : absent, il ne devient pas « NaN j NaN h ».
    expect(delaiEnClair(undefined)).toBe('non atteint');
    expect(delaiEnClair(45)).toBe('45 min');
    expect(delaiEnClair(125)).toBe('2 h 5 min');
    expect(delaiEnClair(2400)).toBe('1 j 16 h');
    expect(texteOuRien(' a ')).toBe('a');
    expect(texteOuRien(undefined)).toBeNull();
    expect(instantOuRien('')).toBeNull();
    expect(instantOuRien(null)).toBeNull();
  });

  it('nomme chaque nature de ligne d’historique', () => {
    const ligne = (nature: string, libelleTransition: string | null = null) =>
      ({ nature, libelleTransition }) as EvenementDeDemande;
    expect(natureEnClair(ligne('RECEPTION'))).toBe('Réception');
    expect(natureEnClair(ligne('TRANSITION', 'Fermer'))).toBe('Fermer');
    expect(natureEnClair(ligne('TRANSITION'))).toBe('Transition');
    expect(natureEnClair(ligne('ASSIGNATION'))).toBe('Assignation');
    expect(natureEnClair(ligne('PRIORISATION'))).toBe('Changement de priorité');
    expect(natureEnClair(ligne('ECHEANCE'))).toBe('Échéance');
    expect(natureEnClair(ligne('COMPLETUDE'))).toBe('Éléments manquants');
    expect(natureEnClair(ligne('PREMIERE_INTERVENTION'))).toBe('Première intervention');
    expect(natureEnClair(ligne('ORIENTATION'))).toBe('Orientation acceptée');
  });

  it('reconnaît une priorité qui dit déjà l’urgence, sans casse ni accents', () => {
    expect(urgenceRedite({ priorite: { libelle: 'Urgente' } })).toBeTrue();
    expect(urgenceRedite({ priorite: { libelle: ' URGENT ' } })).toBeTrue();
    expect(urgenceRedite({ priorite: { libelle: 'Régulière' } })).toBeFalse();
    expect(urgenceRedite({ priorite: { libelle: 'Urgente sous 24 h' } })).toBeFalse();
  });
});
