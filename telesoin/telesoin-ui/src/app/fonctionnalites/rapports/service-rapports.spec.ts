import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ServiceRapports,
  VueEnregistree,
  VueRapport,
  VueTypeRapport,
  estNumerique,
  etatDuTri,
  operateurEnClair,
  triSuivant,
} from './service-rapports';
import { filtrerLesTables, ServiceDictionnaireDeDonnees, TableDecrite } from './service-dictionnaire-de-donnees';

/**
 * Rapports (critère 11.2) : filtres et tri partent au serveur — l'écran ne les applique pas lui-même —,
 * une vue rejoue ses paramètres, et le détail désigne sa ligne par ses colonnes de dimension.
 */
/** Laisse s'écouler les suites de promesses : la requête suivante n'est émise qu'après elles. */
const tic = (): Promise<void> => new Promise((resolve) => setTimeout(resolve));

describe('Rapports, vues et détail', () => {
  let service: ServiceRapports;
  let http: HttpTestingController;

  const delais: VueTypeRapport = {
    code: 'delais_des_demandes',
    titre: 'Délais des demandes de services',
    description: 'd',
    colonnes: [
      { nom: 'service', description: 's', type: 'texte' },
      { nom: 'territoire', description: 't', type: 'texte' },
      { nom: 'intervalle', description: 'i', type: 'texte' },
      { nom: 'demandes', description: 'n', type: 'entier' },
    ],
    dimensionsDuDetail: ['service', 'territoire', 'intervalle'],
  };
  const rapport: VueRapport = {
    code: 'delais_des_demandes',
    titre: 'Délais',
    description: 'd',
    colonnes: ['service', 'territoire', 'intervalle', 'demandes'],
    descriptionsColonnes: ['s', 't', 'i', 'n'],
    lignes: [['Soins infirmiers', '', 'RECEPTION_ASSIGNATION', '2']],
    debut: '2026-10-20T00:00:00Z',
    fin: '2026-11-19T00:00:00Z',
    produitA: '2026-11-19T00:00:00Z',
    vide: false,
  };
  const adresse = urlApi('/api/rapports/delais_des_demandes');

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceRapports);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function produire(): Promise<void> {
    const produit = service.choisir('delais_des_demandes');
    http.expectOne((r) => r.url === adresse).flush(rapport);
    await produit;
  }

  async function catalogue(): Promise<void> {
    const charge = service.chargerLeCatalogue();
    http.expectOne(urlApi('/api/rapports')).flush([delais]);
    await charge;
  }

  it('produit, filtre et trie par l’adresse; changer de rapport efface filtres et tri', async () => {
    await catalogue();
    await produire();
    expect(service.typeCourant()?.code).toBe('delais_des_demandes');

    service.ajouterUnFiltre({ colonne: 'service', operateur: 'CONTIENT', valeur: ' soins ' });
    const filtre = http.expectOne((r) => r.url === adresse);
    expect(filtre.request.params.getAll('filtre')).toEqual(['service:CONTIENT:soins']);
    filtre.flush(rapport);

    service.trierPar('demandes');
    const tri = http.expectOne((r) => r.url === adresse);
    expect(tri.request.params.get('tri')).toBe('demandes');
    expect(tri.request.params.get('sens')).toBe('CROISSANT');
    tri.flush(rapport);

    expect(service.adresseCsv('delais_des_demandes')).toContain('filtre=service:CONTIENT:soins');
    expect(service.adresseCsv('delais_des_demandes')).toContain('tri=demandes');

    service.retirerLeFiltre(0);
    http.expectOne((r) => r.url === adresse && !r.params.has('filtre')).flush(rapport);
    service.changerLaPeriode(7);
    http.expectOne((r) => r.url === adresse && r.params.get('jours') === '7').flush(rapport);
    await tic();

    const autre = service.choisir('parc');
    const parc = http.expectOne((r) => r.url === urlApi('/api/rapports/parc'));
    expect(parc.request.params.has('tri')).toBeFalse();
    parc.flush({ ...rapport, code: 'parc' });
    await autre;
    expect(service.filtres()).toEqual([]);
    expect(service.tri()).toBeNull();
  });

  it('un rapport refusé ne laisse aucun tableau; un catalogue refusé est vide', async () => {
    const charge = service.chargerLeCatalogue();
    http.expectOne(urlApi('/api/rapports')).flush('non', { status: 500, statusText: 'Erreur' });
    await charge;
    expect(service.catalogue()).toEqual([]);

    const produit = service.produire('parc');
    http.expectOne((r) => r.url === urlApi('/api/rapports/parc')).flush('non', { status: 403, statusText: 'Refusé' });
    await produit;
    expect(service.rapport()).toBeNull();
    expect(service.enChargement()).toBeFalse();
    service.changerLaPeriode(90);
    expect(service.jours()).toBe(90);
  });

  it('enregistre la vue courante, l’ouvre et la supprime', async () => {
    await expectAsync(service.enregistrerLaVue('Vide', 'PERSONNELLE', null)).toBeRejected();
    await produire();
    service.trierPar('demandes');
    http.expectOne((r) => r.url === adresse).flush(rapport);

    const enregistree = service.enregistrerLaVue(' Assignations ', 'EQUIPE', 'e1');
    const envoi = http.expectOne(urlApi('/api/rapports/vues'));
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual(jasmine.objectContaining({
      nom: 'Assignations', codeRapport: 'delais_des_demandes', periodeJours: 30, partage: 'EQUIPE', equipe: 'e1',
      triColonne: 'demandes', triSens: 'CROISSANT',
    }));
    const vue: VueEnregistree = {
      identifiant: 'v1', nom: 'Assignations', codeRapport: 'delais_des_demandes', titreRapport: 'Délais',
      periodeJours: 90, codeTerritoire: null, filtres: [{ colonne: 'service', operateur: 'EGAL', valeur: 'x' }],
      triColonne: 'demandes', triSens: 'DECROISSANT', partage: 'EQUIPE', equipe: 'e1', libelleEquipe: 'Est',
      mienne: true, modifieeA: '2026-11-19T00:00:00Z',
    };
    envoi.flush(vue);
    await tic();
    http.expectOne(urlApi('/api/rapports/vues')).flush([vue]);
    expect((await enregistree).nom).toBe('Assignations');
    expect(service.vues().length).toBe(1);

    const ouverte = service.ouvrirLaVue(vue);
    const rejouee = http.expectOne((r) => r.url === adresse);
    expect(rejouee.request.params.get('jours')).toBe('90');
    expect(rejouee.request.params.get('sens')).toBe('DECROISSANT');
    expect(rejouee.request.params.getAll('filtre')).toEqual(['service:EGAL:x']);
    rejouee.flush(rapport);
    await ouverte;

    const sansTri = service.ouvrirLaVue({ ...vue, triColonne: null, triSens: null });
    http.expectOne((r) => r.url === adresse && !r.params.has('tri')).flush(rapport);
    await sansTri;

    const supprimee = service.supprimerLaVue(vue);
    http.expectOne(urlApi('/api/rapports/vues/v1')).flush(null);
    await tic();
    http.expectOne(urlApi('/api/rapports/vues')).flush([]);
    await supprimee;
    expect(service.vues()).toEqual([]);

    const personnelle = service.enregistrerLaVue('P', 'PERSONNELLE', 'ignoree');
    const corps = http.expectOne(urlApi('/api/rapports/vues'));
    expect(corps.request.body.equipe).toBeNull();
    corps.flush(vue);
    await tic();
    http.expectOne(urlApi('/api/rapports/vues')).flush('non', { status: 500, statusText: 'Erreur' });
    await personnelle;
    expect(service.vues()).toEqual([]);
  });

  it('ouvre le détail d’une ligne par ses dimensions, et le ferme', async () => {
    await service.ouvrirLeDetail(['x']);
    await catalogue();
    await produire();

    const detail = service.ouvrirLeDetail(rapport.lignes[0]);
    const requete = http.expectOne((r) => r.url === urlApi('/api/rapports/delais_des_demandes/detail'));
    expect(requete.request.params.get('ligne.service')).toBe('Soins infirmiers');
    expect(requete.request.params.get('ligne.territoire')).toBe('');
    expect(requete.request.params.get('ligne.intervalle')).toBe('RECEPTION_ASSIGNATION');
    requete.flush({ code: 'delais_des_demandes', titre: 'Délais', ligne: {}, colonnes: [], elements: [], tronque: false,
      debut: '', fin: '' });
    await detail;
    expect(service.detail()).not.toBeNull();
    service.fermerLeDetail();
    expect(service.detail()).toBeNull();
  });

  it('lit les équipes actives de la personne, et rien si la lecture échoue', async () => {
    const equipes = service.mesEquipes();
    http.expectOne(urlApi('/api/organisation/mes-equipes')).flush([
      { identifiant: 'e1', libelle: 'Est', active: true }, { identifiant: 'e2', libelle: 'Ancienne', active: false }]);
    expect((await equipes).map((equipe) => equipe.identifiant)).toEqual(['e1']);

    const refusees = service.mesEquipes();
    http.expectOne(urlApi('/api/organisation/mes-equipes')).flush('non', { status: 403, statusText: 'Refusé' });
    expect(await refusees).toEqual([]);

    const vues = service.chargerLesVues();
    http.expectOne(urlApi('/api/rapports/vues')).flush('non', { status: 500, statusText: 'Erreur' });
    await vues;
    expect(service.vues()).toEqual([]);
  });

  it('dit le tri suivant, l’état annoncé et les comparaisons en clair', () => {
    expect(triSuivant(null, 'a')).toEqual({ colonne: 'a', sens: 'CROISSANT' });
    expect(triSuivant({ colonne: 'a', sens: 'CROISSANT' }, 'a')).toEqual({ colonne: 'a', sens: 'DECROISSANT' });
    expect(triSuivant({ colonne: 'a', sens: 'DECROISSANT' }, 'a')).toEqual({ colonne: 'a', sens: 'CROISSANT' });
    expect(triSuivant({ colonne: 'b', sens: 'CROISSANT' }, 'a')).toEqual({ colonne: 'a', sens: 'CROISSANT' });
    expect(etatDuTri(null, 'a')).toBe('none');
    expect(etatDuTri({ colonne: 'a', sens: 'CROISSANT' }, 'a')).toBe('ascending');
    expect(etatDuTri({ colonne: 'a', sens: 'DECROISSANT' }, 'a')).toBe('descending');
    expect(etatDuTri({ colonne: 'b', sens: 'DECROISSANT' }, 'a')).toBe('none');
    expect(estNumerique('entier')).toBeTrue();
    expect(estNumerique('décimal')).toBeTrue();
    expect(estNumerique('texte')).toBeFalse();
    expect(estNumerique(undefined)).toBeFalse();
    expect(operateurEnClair('AU_MOINS')).toBe('au moins');
    expect(operateurEnClair('INCONNU' as never)).toBe('INCONNU');
  });
});

describe('Dictionnaire de données', () => {
  const tables: TableDecrite[] = [
    { nom: 'vue_de_rapport', fichier: 'f', portee: 'p', signification: 'Vue de rapport enregistrée',
      colonnes: [{ nom: 'proprietaire', type: 'varchar', obligatoire: true, signification: 'Compte auteur' }] },
    { nom: 'demande_service', fichier: 'f', portee: 'p', signification: 'Demande de services',
      colonnes: [{ nom: 'recue_a', type: 'timestamp', obligatoire: true, signification: 'Réception' }] },
  ];

  it('cherche dans les noms et les significations, sans égard aux accents', () => {
    expect(filtrerLesTables(tables, '').length).toBe(2);
    expect(filtrerLesTables(tables, 'RECEPTION').map((table) => table.nom)).toEqual(['demande_service']);
    expect(filtrerLesTables(tables, 'enregistree').map((table) => table.nom)).toEqual(['vue_de_rapport']);
    expect(filtrerLesTables(tables, 'introuvable')).toEqual([]);
  });

  it('lit le dictionnaire et donne l’adresse du CSV', async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const service = TestBed.inject(ServiceDictionnaireDeDonnees);
    const http = TestBed.inject(HttpTestingController);

    const lu = service.lire();
    http.expectOne(urlApi('/api/rapports/dictionnaire-de-donnees')).flush({ versionDuSchema: '081', tables, exclusions: [] });
    expect((await lu).versionDuSchema).toBe('081');
    expect(service.adresseCsv()).toBe(urlApi('/api/rapports/dictionnaire-de-donnees/csv'));
    http.verify();
  });
});
