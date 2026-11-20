import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { CommandeFiche, Fiche, ServicePartenaires, commandeDepuisFiche, dateEnClair } from './service-partenaires';

/**
 * Partenaires, portail et mandats (critères 2.4, 8.1 à 8.6, ADR-0047) : chaque geste part à son adresse et
 * porte ce que le serveur attend; une fiche relue se repart en commande sans rien perdre.
 */
describe('Partenaires, portail et mandats', () => {
  let service: ServicePartenaires;
  let http: HttpTestingController;

  const fiche: Fiche = {
    nom: 'EÉSAD de la Côte', type: { identifiant: 't', libelle: 'EÉSAD' }, adresse: null, telephone: '418',
    courriel: null, territoires: [{ identifiant: 'GASPE', libelle: 'Gaspé' }],
    services: [{ identifiant: 's', libelle: 'Soins' }], capacite: 4,
    responsables: [{ nom: 'Julie', fonction: null, telephone: '418', courriel: null }], statut: 'SUSPENDU',
    libelleStatut: 'Suspendu', motif: 'Vérification',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServicePartenaires);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('tient le répertoire : lire, inscrire, modifier, ententes et comptes', async () => {
    const commande: CommandeFiche = commandeDepuisFiche(fiche);
    const appels: [() => Promise<unknown>, string, string, unknown][] = [
      [() => service.partenaires(), 'GET', '/api/partenaires', null],
      [() => service.partenaire('p 1'), 'GET', '/api/partenaires/p%201', null],
      [() => service.inscrire(commande), 'POST', '/api/partenaires', commande],
      [() => service.modifier('p1', commande), 'POST', '/api/partenaires/p1/versions', commande],
      [() => service.inscrireUneEntente('p1', { reference: 'C', services: ['s'], debut: '2027-01-01', fin: null }),
        'POST', '/api/partenaires/p1/ententes', { reference: 'C', services: ['s'], debut: '2027-01-01', fin: null }],
      [() => service.rattacher('p1', 'eesad.julie'), 'POST', '/api/partenaires/p1/comptes', { compte: 'eesad.julie' }],
      [() => service.retirer('p1', 'r1', 'Départ'), 'POST', '/api/partenaires/p1/comptes/r1/retrait', { motif: 'Départ' }],
      [() => service.options('type-de-partenaire'), 'GET', '/api/referentiels/type-de-partenaire', null],
      [() => service.territoires(), 'GET', '/api/organisation/territoires', null],
    ];
    for (const [appel, methode, adresse, corps] of appels) {
      const promesse = appel();
      const requete = http.expectOne({ method: methode, url: urlApi(adresse) });
      if (corps !== null) {
        expect(requete.request.body).toEqual(corps);
      }
      requete.flush([]);
      await promesse;
    }
  });

  it('suit les mandats, et sert le portail du partenaire', async () => {
    const appels: [() => Promise<unknown>, string, string, unknown][] = [
      [() => service.mandats(), 'GET', '/api/mandats-partenaires', null],
      [() => service.ecrireAuPartenaire('m1', 'Merci'), 'POST', '/api/mandats-partenaires/m1/messages', { texte: 'Merci' }],
      [() => service.terminer('m1', 'Fin'), 'POST', '/api/mandats-partenaires/m1/fin', { motif: 'Fin' }],
      [() => service.prendreEnCharge('s1', 'Appel'), 'POST', '/api/mandats-partenaires/signalements/s1/prise-en-charge',
        { suite: 'Appel' }],
      [() => service.portail(), 'GET', '/api/portail-partenaire', null],
      [() => service.repondre('o1', 'REFUSEE', 'Pas de place'), 'POST', '/api/portail-partenaire/orientations/o1/reponse',
        { statut: 'REFUSEE', motif: 'Pas de place' }],
      [() => service.commenter('o1', 'Lundi'), 'POST', '/api/portail-partenaire/orientations/o1/commentaires',
        { texte: 'Lundi' }],
      [() => service.ecrireALEtablissement('m1', 'Fait'), 'POST', '/api/portail-partenaire/mandats/m1/messages',
        { texte: 'Fait' }],
      [() => service.signaler('m1', 'n1', 'Absent'), 'POST', '/api/portail-partenaire/mandats/m1/signalements',
        { nature: 'n1', description: 'Absent' }],
      [() => service.visitesAConfirmer(), 'GET', '/api/services-rendus/partenaire/occurrences', null],
    ];
    for (const [appel, methode, adresse, corps] of appels) {
      const promesse = appel();
      const requete = http.expectOne({ method: methode, url: urlApi(adresse) });
      if (corps !== null) {
        expect(requete.request.body).toEqual(corps);
      }
      requete.flush([]);
      await promesse;
    }
  });

  it('repart d’une fiche relue, et écrit les instants en clair', () => {
    expect(commandeDepuisFiche(fiche)).toEqual({
      nom: 'EÉSAD de la Côte', type: 't', adresse: null, telephone: '418', courriel: null, territoires: ['GASPE'],
      services: ['s'], capacite: 4, responsables: [{ nom: 'Julie', fonction: null, telephone: '418', courriel: null }],
      statut: 'SUSPENDU', motif: 'Vérification',
    });
    expect(dateEnClair('2027-03-10T15:00:00Z')).toBe('2027-03-10 15:00');
    expect(dateEnClair(null)).toBe('—');
  });
});
