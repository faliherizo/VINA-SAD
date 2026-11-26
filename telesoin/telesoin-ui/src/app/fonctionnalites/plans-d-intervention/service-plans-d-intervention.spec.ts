import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ContenuSaisi,
  ServicePlansDIntervention,
  VersionLue,
  bilanEnClair,
  elementVierge,
  elementsAReviser,
  envoi,
  etatEnClair,
  natureEnClair,
  valeurEnClair,
} from './service-plans-d-intervention';

/**
 * Plans d'intervention (critères 4.2 et 4.11) : les adresses du serveur, ce que le formulaire envoie, et
 * ce que l'écran dit en mots — bilan d'une version, états, natures — sans s'en remettre à la couleur.
 */
describe('Service des plans d’intervention', () => {
  let service: ServicePlansDIntervention;
  let http: HttpTestingController;
  const plans = urlApi('/api/plans-d-intervention/usagers/u%201');

  const version: VersionLue = {
    resume: {
      numero: 2, enVigueurLe: '2027-03-20', auteur: 'inf.tremblay', enregistreeA: '2027-03-20T15:00:00Z',
      motif: 'Bilan', situation: 'EN_VIGUEUR', situationEnClair: 'En vigueur',
      bilan: { ajouts: 1, modifications: 0, atteints: 1, cessations: 0 },
    },
    elements: [{
      cle: 'e1',
      intention: { problematique: 'Plaie', problemeDeSante: 'p1', problemeDeSanteLibelle: 'Plaie au talon',
        objectif: 'Cicatrisation', moyens: 'Pansement' },
      responsables: [{ nature: 'EQUIPE', natureEnClair: 'Équipe', reference: 'q1', libelle: 'Soins infirmiers' },
        { nature: 'PARTENAIRE', natureEnClair: 'Partenaire', reference: null, libelle: 'Coopérative' }],
      suivi: { echeance: '2027-04-01', resultatAttendu: 'Refermée', resultatAtteint: null, etat: 'ACTIF',
        etatEnClair: 'Actif', motifDeCessation: null },
    }, {
      cle: 'e2',
      intention: { problematique: 'Chutes', objectif: 'Prévenir', moyens: 'Évaluation' },
      responsables: [],
      suivi: { etat: 'CESSE', etatEnClair: 'Cessé', motifDeCessation: 'Hébergement' },
    }],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServicePlansDIntervention);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('cherche les usagers au registre, par page, avec le terme s’il y en a un', async () => {
    const tous = service.usagers('  ');
    const sansTerme = http.expectOne((r) => r.url === urlApi('/api/registre-usagers'));
    expect(sansTerme.request.params.has('terme')).toBeFalse();
    sansTerme.flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
    await tous;

    const cherches = service.usagers(' Gagnon ', 2);
    const avecTerme = http.expectOne((r) => r.url === urlApi('/api/registre-usagers'));
    expect(avecTerme.request.params.get('terme')).toBe('Gagnon');
    expect(avecTerme.request.params.get('page')).toBe('2');
    avecTerme.flush({ elements: [], numeroPage: 2, taillePage: 25, total: 0 });
    await cherches;
  });

  it('lit les types, les responsables possibles et les problèmes du dossier', async () => {
    const types = service.types();
    http.expectOne(urlApi('/api/plans-d-intervention/types')).flush([{ identifiant: 't', libelle: 'PTI' }]);
    expect((await types)[0].libelle).toBe('PTI');

    const responsables = service.responsables();
    http.expectOne(urlApi('/api/plans-d-intervention/responsables')).flush({ equipes: [], intervenants: [] });
    expect((await responsables).equipes).toEqual([]);

    const problemes = service.problemes('u 1');
    http.expectOne(urlApi('/api/usagers/u%201/sante'))
      .flush({ problemes: [{ identifiant: 'p1', libelle: 'Plaie', actif: true }] });
    expect((await problemes)[0].libelle).toBe('Plaie');

    const aucun = service.problemes('u 1');
    http.expectOne(urlApi('/api/usagers/u%201/sante')).flush({});
    expect(await aucun).toEqual([]);
  });

  it('lit les types proposés, avec ou sans contexte, les contextes, les ciblages, et cible un type', async () => {
    const sansContexte = service.typesProposes('u 1', '');
    const premiere = http.expectOne((r) => r.url === `${plans}/types-proposes`);
    expect(premiere.request.params.has('contexte')).toBeFalse();
    premiere.flush([]);
    expect(await sansContexte).toEqual([]);

    const avecContexte = service.typesProposes('u 1', 'DOMICILE');
    const seconde = http.expectOne((r) => r.url === `${plans}/types-proposes`);
    expect(seconde.request.params.get('contexte')).toBe('DOMICILE');
    seconde.flush([{ type: { identifiant: 't', libelle: 'PTI' }, propose: false, motifs: ['profession hors de : X'] }]);
    expect((await avecContexte)[0].motifs).toEqual(['profession hors de : X']);

    const contextes = service.contextes();
    http.expectOne(urlApi('/api/referentiels/contexte-d-intervention')).flush([{ code: 'DOMICILE', libelle: 'Domicile' }]);
    expect((await contextes)[0].code).toBe('DOMICILE');
    const sansContextes = service.contextes();
    http.expectOne(urlApi('/api/referentiels/contexte-d-intervention')).error(new ProgressEvent('panne'));
    expect(await sansContextes).toEqual([]);

    const ciblages = service.ciblages();
    http.expectOne(urlApi('/api/plans-d-intervention/ciblages')).flush({ dimensions: {}, types: [] });
    expect((await ciblages).types).toEqual([]);

    const cible = service.cibler('t 1', { professions: ['INFIRMIERE'] });
    const envoiDuCiblage = http.expectOne(urlApi('/api/plans-d-intervention/ciblages/t%201'));
    expect(envoiDuCiblage.request.method).toBe('PUT');
    expect(envoiDuCiblage.request.body).toEqual({ professions: ['INFIRMIERE'] });
    envoiDuCiblage.flush({ type: 't 1', libelle: 'PTI', actif: true, dimensions: { professions: ['INFIRMIERE'] },
      definiPar: 'pilote', definiA: '2026-11-21T12:00:00Z' });
    expect((await cible).definiPar).toBe('pilote');
  });

  it('ouvre un plan en déclarant, ou non, son contexte d’intervention', async () => {
    const contenu: ContenuSaisi = { enVigueurLe: '2027-03-01', motif: '', elements: [] };
    const sans = service.ouvrir('u 1', 't', ' PTI ', contenu);
    const premier = http.expectOne((r) => r.url === plans && r.method === 'POST');
    expect(premier.request.body.contexteDIntervention).toBeUndefined();
    premier.flush({ identifiant: 'p1' });
    expect(await sans).toBe('p1');

    const avec = service.ouvrir('u 1', 't', 'PTI', contenu, 'DOMICILE');
    const second = http.expectOne((r) => r.url === plans && r.method === 'POST');
    expect(second.request.body.contexteDIntervention).toBe('DOMICILE');
    second.flush({ identifiant: 'p2' });
    expect(await avec).toBe('p2');

    const surDemande = service.ouvrir('u 1', 't', 'PTI', contenu, '', 'd 1');
    const troisieme = http.expectOne((r) => r.url === plans && r.method === 'POST');
    expect(troisieme.request.body.demandeDeService).toBe('d 1');
    expect(troisieme.request.body.contexteDIntervention).toBeUndefined();
    troisieme.flush({ identifiant: 'p3' });
    expect(await surDemande).toBe('p3');
  });

  it('lit un usager du registre et les demandes de services d’où un plan peut découler (ADR-0124)', async () => {
    const lu = service.usager('u 1');
    http.expectOne(urlApi('/api/registre-usagers/u%201')).flush({ identifiant: 'u 1', nomAffichage: 'Gagnon, Paul' });
    expect((await lu).nomAffichage).toBe('Gagnon, Paul');

    const possibles = service.demandesPossibles('u 1');
    http.expectOne(`${plans}/demandes-possibles`).flush([{ identifiant: 'd1', libelle: 'Soins', lisible: true }]);
    expect((await possibles)[0].libelle).toBe('Soins');
  });

  it('lit les plans, un plan, une version et une comparaison', async () => {
    const liste = service.plans('u 1');
    http.expectOne(plans).flush([]);
    expect(await liste).toEqual([]);

    const plan = service.plan('u 1', 'p 1');
    http.expectOne(`${plans}/p%201`).flush({ identifiant: 'p 1', titre: 'PTI' });
    expect((await plan).titre).toBe('PTI');

    const lue = service.version('u 1', 'p 1', 2);
    http.expectOne(`${plans}/p%201/versions/2`).flush(version);
    expect((await lue).resume.numero).toBe(2);

    const comparee = service.comparer('u 1', 'p 1', 1, 2);
    const requete = http.expectOne((r) => r.url === `${plans}/p%201/comparaison`);
    expect(requete.request.params.get('de')).toBe('1');
    expect(requete.request.params.get('a')).toBe('2');
    requete.flush({ changements: [] });
    expect((await comparee).changements).toEqual([]);
  });

  it('ouvre et révise en envoyant un contenu nettoyé', async () => {
    const contenu: ContenuSaisi = { enVigueurLe: '2027-03-01', motif: '  ', elements: [elementVierge()] };
    contenu.elements[0].problematique = ' Plaie ';
    const ouvert = service.ouvrir('u 1', 't', ' PTI ', contenu);
    const ouverture = http.expectOne(plans);
    expect(ouverture.request.method).toBe('POST');
    expect(ouverture.request.body.titre).toBe('PTI');
    expect(ouverture.request.body.contenu.motif).toBeUndefined();
    expect(ouverture.request.body.contenu.elements[0].problematique).toBe('Plaie');
    ouverture.flush({ identifiant: 'p1' });
    expect(await ouvert).toBe('p1');

    const revise = service.reviser('u 1', 'p1', 1, { ...contenu, motif: 'Bilan' });
    const revision = http.expectOne(`${plans}/p1/versions`);
    expect(revision.request.body.versionLue).toBe(1);
    expect(revision.request.body.contenu.motif).toBe('Bilan');
    revision.flush({ numero: 2 });
    expect(await revise).toBe(2);
  });

  it('reprend une version dans le formulaire, chaque élément gardant sa clé, puis l’envoie', () => {
    const elements = elementsAReviser(version);
    expect(elements[0].cle).toBe('e1');
    expect(elements[0].problemeDeSante).toBe('p1');
    expect(elements[0].responsables[1]).toEqual({ nature: 'PARTENAIRE', reference: '', libelle: 'Coopérative' });
    expect(elements[1].echeance).toBe('');
    expect(elements[1].problemeDeSante).toBe('');
    expect(elements[1].motifDeCessation).toBe('Hébergement');

    const envoye = envoi({ enVigueurLe: '2027-03-21', motif: 'Bilan', elements }) as {
      elements: Record<string, unknown>[];
    };
    expect(envoye.elements[0]['responsables']).toEqual([
      { nature: 'EQUIPE', reference: 'q1' },
      { nature: 'PARTENAIRE', libelle: 'Coopérative' },
    ]);
    expect(envoye.elements[0]['motifDeCessation']).toBeUndefined();
    expect(envoye.elements[1]['motifDeCessation']).toBe('Hébergement');
    expect(envoye.elements[1]['cle']).toBe('e2');
    expect(envoye.elements[1]['echeance']).toBeUndefined();
    expect(envi(elementVierge())['cle']).toBeUndefined();
  });

  it('dit en mots ce qu’une version a changé, les états et les natures', () => {
    expect(bilanEnClair({ ajouts: 1, modifications: 2, atteints: 0, cessations: 1 }))
      .toBe('1 ajouté, 2 modifiés, 1 cessé');
    expect(bilanEnClair({ ajouts: 0, modifications: 0, atteints: 3, cessations: 0 })).toBe('3 atteints');
    expect(bilanEnClair({ ajouts: 0, modifications: 0, atteints: 0, cessations: 0 }))
      .toBe('Date d’entrée en vigueur seulement');
    expect(etatEnClair('ACTIF')).toBe('Actif');
    expect(etatEnClair('ATTEINT')).toBe('Atteint');
    expect(etatEnClair('CESSE')).toBe('Cessé');
    expect(natureEnClair('INTERVENANT')).toBe('Intervenant');
    expect(natureEnClair('EQUIPE')).toBe('Équipe');
    expect(natureEnClair('PARTENAIRE')).toBe('Partenaire');
    expect(valeurEnClair(null)).toBe('(vide)');
    expect(valeurEnClair(undefined)).toBe('(vide)');
    expect(valeurEnClair('Refermée')).toBe('Refermée');
  });
});

function envi(element: ReturnType<typeof elementVierge>): Record<string, unknown> {
  return (envoi({ enVigueurLe: '2027-03-01', motif: '', elements: [element] }) as { elements: Record<string, unknown>[] })
    .elements[0];
}
