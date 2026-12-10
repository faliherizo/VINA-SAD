import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  AdresseDeLaFiche,
  FicheUsager,
  ServiceFicheUsager,
  adresseEnClair,
  criteresDonnes,
  saisieDe,
  texteOuNul,
} from './service-fiche-usager';

const DOMICILE = { id: 't1', code: 'DOMICILE', libelle: 'Domicile', active: true };

const FICHE: FicheUsager = {
  usager: 'u-1',
  identite: {
    nam: 'TREL48031212',
    namFormate: 'TREL-4803-1212',
    nom: 'Tremblay',
    prenom: 'Louise',
    nomAffichage: 'Tremblay, Louise',
    dateDeNaissance: '1948-03-12',
    source: 'SAISIE_MANUELLE',
    libelleSource: 'Saisie par l’équipe',
    creeA: '2027-01-15T17:00:00Z',
    creePar: 'agent',
  },
  version: 2,
  numeroDeDossier: 'D-1',
  langue: { id: 'l1', code: 'FR', libelle: 'Français', active: true },
  preferences: null,
  adresses: [
    {
      type: DOMICILE,
      adresseCivique: '12, rue de la Mer',
      complement: null,
      municipalite: 'Gaspé',
      province: 'QC',
      codePostal: 'G4X 1A1',
      lieuDePrestation: true,
      indications: null,
    },
  ],
  personnesRessources: [
    {
      nom: 'Julie',
      lien: { id: 'e', code: 'ENFANT', libelle: 'Enfant', active: true },
      role: { id: 'r', code: 'PERSONNE_A_JOINDRE', libelle: 'Personne à joindre', active: false },
      telephone: '418-555-0101',
      courriel: null,
    },
  ],
  identifiantsSources: [{ systeme: { id: 's', code: 'ICLSC', libelle: 'I-CLSC', active: true }, valeur: '77' }],
};

/**
 * Fiche usager SAD (critères 3.2 à 3.4) : le formulaire part de ce que la fiche porte, un champ vide
 * part comme « aucun », la recherche n'envoie que les critères donnés.
 */
describe('Fiche usager', () => {
  let service: ServiceFicheUsager;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceFicheUsager);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('un texte vide n’est pas une valeur', () => {
    expect(texteOuNul('  ')).toBeNull();
    expect(texteOuNul(undefined)).toBeNull();
    expect(texteOuNul(' D-1 ')).toBe('D-1');
  });

  it('la saisie de départ reprend la fiche, champ par champ', () => {
    const saisie = saisieDe(FICHE);
    expect(saisie.numeroDeDossier).toBe('D-1');
    expect(saisie.langue).toBe('l1');
    expect(saisie.preferences).toBe('');
    expect(saisie.adresses[0]).toEqual(
      jasmine.objectContaining({ type: 't1', complement: '', province: 'QC', lieuDePrestation: true, indications: '' }),
    );
    expect(saisie.personnesRessources[0]).toEqual({
      nom: 'Julie',
      lien: 'e',
      role: 'r',
      telephone: '418-555-0101',
      courriel: '',
    });
    expect(saisie.identifiantsSources).toEqual([{ systeme: 's', valeur: '77' }]);

    const vierge = saisieDe({ ...FICHE, numeroDeDossier: null, langue: null, preferences: 'Matin', adresses: [] });
    expect(vierge.numeroDeDossier).toBe('');
    expect(vierge.langue).toBe('');
    expect(vierge.preferences).toBe('Matin');
  });

  it('l’adresse se lit en une ligne, sans partie vide', () => {
    expect(adresseEnClair(FICHE.adresses[0])).toBe('12, rue de la Mer, Gaspé (QC), G4X 1A1');
    const minimale: AdresseDeLaFiche = {
      type: DOMICILE,
      adresseCivique: 'C.P. 45',
      complement: 'bureau 2',
      municipalite: 'Percé',
      lieuDePrestation: false,
    };
    expect(adresseEnClair(minimale)).toBe('C.P. 45, bureau 2, Percé');
  });

  it('lit la fiche et son historique', async () => {
    const fiche = service.fiche('u 1');
    http.expectOne(urlApi('/api/registre-usagers/u%201/fiche')).flush(FICHE);
    expect((await fiche).version).toBe(2);

    const historique = service.historique('u-1');
    http.expectOne(urlApi('/api/registre-usagers/u-1/fiche/historique')).flush([
      { numero: 1, auteur: 'inf', survenueA: '2027-01-15T17:00:00Z', changements: [] },
    ]);
    expect((await historique)[0].numero).toBe(1);
  });

  it('enregistre la fiche entière, avec sa version, les vides comme « aucun »', async () => {
    const saisie = saisieDe(FICHE);
    saisie.adresses[0].codePostal = ' ';
    const enregistree = service.enregistrer('u-1', 2, saisie);
    const requete = http.expectOne(urlApi('/api/registre-usagers/u-1/fiche'));
    expect(requete.request.method).toBe('PUT');
    expect(requete.request.body.version).toBe(2);
    expect(requete.request.body.preferences).toBeNull();
    expect(requete.request.body.adresses[0].codePostal).toBeNull();
    expect(requete.request.body.adresses[0].province).toBe('QC');
    expect(requete.request.body.personnesRessources[0]).toEqual({
      nom: 'Julie',
      lien: 'e',
      role: 'r',
      telephone: '418-555-0101',
      courriel: null,
    });
    expect(requete.request.body.identifiantsSources).toEqual([{ systeme: 's', valeur: '77' }]);
    requete.flush({ ...FICHE, version: 3 });
    expect((await enregistree).version).toBe(3);
  });

  it('la recherche n’envoie que les critères donnés', async () => {
    expect(
      criteresDonnes({
        nom: ' Trem ',
        prenom: '',
        dateDeNaissance: '1948-03-12',
        nam: ' ',
        numeroDeDossier: '',
        adresse: '',
        identifiantSource: '77',
      }),
    ).toEqual({ nom: 'Trem', dateDeNaissance: '1948-03-12', identifiantSource: '77' });

    const trouves = service.rechercher(
      { nom: 'Trem', prenom: '', dateDeNaissance: '', nam: '', numeroDeDossier: '', adresse: '', identifiantSource: '' },
      2,
    );
    const requete = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche'));
    expect(requete.request.params.get('nom')).toBe('Trem');
    expect(requete.request.params.has('prenom')).toBeFalse();
    expect(requete.request.params.get('page')).toBe('2');
    requete.flush({ elements: [], numeroPage: 2, taillePage: 25, total: 0 });
    expect((await trouves).total).toBe(0);
  });

  it('lit les listes de la fiche en une fois', async () => {
    const listes = service.listes();
    for (const type of ['langue', 'type-d-adresse', 'lien-avec-l-usager', 'role-de-personne-ressource', 'systeme-source']) {
      http.expectOne(urlApi(`/api/referentiels/${type}`)).flush([{ id: type, code: type, libelle: type, active: true }]);
    }
    const lues = await listes;
    expect(lues.langues[0].id).toBe('langue');
    expect(lues.systemes[0].id).toBe('systeme-source');

  });

  it('demande le NAM entier par un POST, que le serveur consigne au journal (Q-E05-2)', async () => {
    const affiche = service.afficherLeNam('u 1');
    const requete = http.expectOne(urlApi('/api/registre-usagers/u%201/fiche/affichage-du-nam'));
    expect(requete.request.method).toBe('POST');
    requete.flush({ nam: 'TREL48031212', namFormate: 'TREL-4803-1212' });
    expect((await affiche).namFormate).toBe('TREL-4803-1212');
  });

  it('propose les proches qui ont un compte : le nom est retenu, l’identifiant les distingue (ADR-0206)', async () => {
    const proposes = service.chercherDesProches('tre');
    const requete = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/proches-connus'));
    expect(requete.request.params.get('saisie')).toBe('tre');
    requete.flush([{ identifiant: 'paul@exemple.ca', nom: 'Paul Tremblay' }]);
    expect(await proposes).toEqual([{ valeur: 'Paul Tremblay', libelle: 'Paul Tremblay', details: 'paul@exemple.ca' }]);
  });
});
