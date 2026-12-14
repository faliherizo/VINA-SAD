import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { Router } from '@angular/router';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { Session } from './session';

/** Fédération, réauthentification et second facteur : rien n'est ouvert avant que le serveur n'ait tranché. */
describe('Session — fédération et second facteur', () => {
  let http: HttpTestingController;
  let service: Session;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(Session);
  });

  afterEach(() => http.verify());

  const IDENTITE = { identifiant: 'inf.tremblay', nomAffichage: 'Louise', etablissement: 'SQ-CN',
    nomEtablissement: 'CN', roles: ['ROLE_TS_INTERVENANT'], motDePasseAChanger: false };

  afterEach(() => sessionStorage.clear());

  it('reprend la session déposée par la fédération et dit si elle existe', async () => {
    const reprise = service.reprendreDepuisLeServeur();
    http.expectOne('/api/session').flush(IDENTITE);
    expect(await reprise).toBeTrue();

    const navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const refusee = service.reprendreDepuisLeServeur();
    http.expectOne('/api/session').flush(null, { status: 401, statusText: 'x',
      headers: { 'X-Telesoin-Session': 'inactivite' } });
    expect(await refusee).toBeFalse();
    expect(navigation).withContext('un refus motivé a déjà conduit à la connexion').not.toHaveBeenCalled();
  });

  it('liste les fournisseurs offerts; aucun si le serveur ne répond pas', async () => {
    const offres = service.offresDeFederation();
    http.expectOne('/api/session/federation').flush([{ etablissement: 'SQ-CN' }]);
    expect((await offres).length).toBe(1);
    const panne = service.offresDeFederation();
    http.expectOne('/api/session/federation').flush(null, REFUS);
    expect(await panne).toEqual([]);
  });

  it('US-649 : les offres d’identité numérique et l’adresse de départ viennent du serveur', async () => {
    const offres = service.offresDIdentiteNumerique();
    http.expectOne('/api/session/identite-numerique').flush([{ etablissement: 'SQ-CN', libelle: 'SQIN' }]);
    expect(await offres).toEqual([{ etablissement: 'SQ-CN', libelle: 'SQIN' }]);
    const panne = service.offresDIdentiteNumerique();
    http.expectOne('/api/session/identite-numerique').flush(null, REFUS);
    expect(await panne).toEqual([]);
    const adresse = service.adresseDIdentiteNumerique('SQ-CN');
    const requete = http.expectOne((r) => r.url === '/api/session/identite-numerique/depart');
    expect(requete.request.params.get('etablissement')).toBe('SQ-CN');
    requete.flush({ adresse: 'https://citoyen/depart' });
    expect(await adresse).toBe('https://citoyen/depart');
  });

  it('l’adresse de départ vient du serveur; elle n’invite à se réauthentifier que sur demande', async () => {
    for (const reauthentification of [false, true]) {
      const adresse = service.adresseDeFederation('SQ-CN', reauthentification);
      const requete = http.expectOne((r) => r.url === '/api/session/federation/depart');
      expect(requete.request.params.get('etablissement')).toBe('SQ-CN');
      expect(requete.request.params.get('invite')).toBe(reauthentification ? 'reauthentification' : null);
      requete.flush({ adresse: 'https://idp/depart' });
      expect(await adresse).toBe('https://idp/depart');
    }
  });

  it('réauthentifie sans envoyer de code vide, et nettoie celui qui est donné', async () => {
    for (const [code, corps] of [['  ', { motDePasse: 'm' }], [' 123456 ', { motDePasse: 'm', code: '123456' }]] as const) {
      const fin = service.reauthentifier('m', code);
      const requete = http.expectOne('/api/session/reauthentification');
      expect(requete.request.body).toEqual(corps);
      requete.flush(null);
      await fin;
    }
  });

  it('un mot de passe juste n’ouvre rien tant que le second facteur est exigé; le code ouvre', async () => {
    const contexte = TestBed.inject(ContexteUtilisateur);
    const premiere = service.ouvrirParMotDePasse('inf.tremblay', 'm');
    http.expectOne('/api/session').flush({ secondFacteurExige: true });
    expect((await premiere).secondFacteurExige).toBeTrue();
    expect(contexte.estAuthentifie()).toBeFalse();
    expect(sessionStorage.getItem('telesoin.session')).toBeNull();

    const seconde = service.acheverAvecLeSecondFacteur('123456', false);
    const requete = http.expectOne('/api/session/second-facteur');
    expect(requete.request.body).toEqual({ code: '123456', codeDeSecours: false });
    requete.flush(IDENTITE);
    await seconde;
    expect(contexte.utilisateur()?.identifiant).toBe('inf.tremblay');
  });
});
