import { HttpClient, HttpHeaders, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';

import { urlApi } from './configuration';
import { ContexteUtilisateur } from './contexte-utilisateur';
import { intercepteurErreurs, intercepteurSession } from './intercepteurs';
import { Notifications } from './notifications';
import { Reauthentification } from './reauthentification';
import { ARRIERE_PLAN, Session } from './session';

/**
 * Encadrement de la session côté interface (devis 18.5, 18.7, 18.9, 18.14; ADR-0025) : ce que
 * l'application fait des refus motivés du serveur, et les appels de fédération et de
 * réauthentification.
 */
describe('Encadrement de la session', () => {
  let http: HttpClient;
  let serveur: HttpTestingController;
  let routeur: Router;
  let reauthentification: Reauthentification;
  let notifications: Notifications;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([intercepteurErreurs, intercepteurSession])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    serveur = TestBed.inject(HttpTestingController);
    routeur = TestBed.inject(Router);
    reauthentification = TestBed.inject(Reauthentification);
    notifications = TestBed.inject(Notifications);
    spyOn(routeur, 'navigate').and.resolveTo(true);
    spyOn(notifications, 'erreur');
  });

  afterEach(() => serveur.verify());

  function refuser(adresse: string, statut: number, code: string, entetes: Record<string, string> = {}): void {
    serveur.expectOne(adresse).flush({ code }, {
      status: statut,
      statusText: 'Refus',
      headers: new HttpHeaders({ 'X-Telesoin-Session': code, ...entetes }),
    });
  }

  describe('réauthentification exigée', () => {
    it('ouvre la confirmation, puis rejoue l’action une fois l’identité confirmée', async () => {
      let reponse: unknown;
      http.put('/api/administration/parametres/x', {}).subscribe((corps) => (reponse = corps));
      refuser('/api/administration/parametres/x', 403, 'reauthentification-exigee');
      expect(reauthentification.ouverte()).toBeTrue();
      expect(notifications.erreur).not.toHaveBeenCalled();

      reauthentification.conclure(true);
      await new Promise((resolution) => setTimeout(resolution, 0));
      serveur.expectOne('/api/administration/parametres/x').flush({ ok: true });
      expect(reponse).toEqual({ ok: true });
      expect(reauthentification.ouverte()).toBeFalse();
    });

    it('abandonne l’action si la confirmation est refermée', async () => {
      let echec: unknown;
      http.post('/api/exploitation/destructions/SQ', {}).subscribe({ error: (erreur) => (echec = erreur) });
      refuser('/api/exploitation/destructions/SQ', 403, 'reauthentification-exigee');
      reauthentification.conclure(false);
      await new Promise((resolution) => setTimeout(resolution, 0));
      expect(echec).toBeDefined();
    });

    it('deux actions refusées ensemble partagent une seule confirmation', () => {
      const premiere = reauthentification.demander();
      expect(reauthentification.demander()).toBe(premiere);
      reauthentification.conclure(true);
      reauthentification.conclure(true);
      expect(reauthentification.ouverte()).toBeFalse();
    });
  });

  it('second facteur à enrôler : conduit à son inscription', () => {
    http.get('/api/alertes').subscribe({ error: () => undefined });
    refuser('/api/alertes', 403, 'second-facteur-a-enroler');
    expect(routeur.navigate).toHaveBeenCalledWith(['/second-facteur-requis']);
  });

  it('inactivité : retour à la connexion avec le motif', () => {
    http.get('/api/alertes').subscribe({ error: () => undefined });
    refuser('/api/alertes', 401, 'inactivite');
    expect(routeur.navigate).toHaveBeenCalledWith(['/connexion'], { queryParams: { motif: 'inactivite' } });
  });

  it('révocation : retour à la connexion', () => {
    http.get('/api/alertes').subscribe({ error: () => undefined });
    refuser('/api/alertes', 401, 'revocation');
    expect(routeur.navigate).toHaveBeenCalledWith(['/connexion']);
  });

  it('revalidation : retour à la connexion, avec l’établissement dont le fournisseur doit être revisité', () => {
    http.get('/api/alertes').subscribe({ error: () => undefined });
    refuser('/api/alertes', 401, 'revalidation', { 'X-Telesoin-Etablissement-Federation': 'SQ-CN' });
    expect(routeur.navigate).toHaveBeenCalledWith(['/connexion'], { queryParams: { revalidation: 'SQ-CN' } });
    http.get('/api/alertes').subscribe({ error: () => undefined });
    refuser('/api/alertes', 401, 'revalidation');
    expect(routeur.navigate).toHaveBeenCalledWith(['/connexion'], { queryParams: { revalidation: '' } });
  });

  it('les autres erreurs restent annoncées et ne déroutent pas', () => {
    http.get('/api/alertes').subscribe({ error: () => undefined });
    serveur.expectOne('/api/alertes').flush({}, { status: 500, statusText: 'Erreur' });
    expect(notifications.erreur).toHaveBeenCalled();
    expect(routeur.navigate).not.toHaveBeenCalled();
  });

  describe('session perdue côté serveur, identité encore dans l’onglet', () => {
    beforeEach(() => TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'inf.tremblay', nomAffichage: 'Louise Tremblay', etablissement: 'SQ-CN',
      nomEtablissement: 'Santé Québec Capitale-Nationale', roles: ['ROLE_TS_INTERVENANT'],
    } as never));

    it('les requêtes refusées ensemble n’ouvrent aucun message d’erreur, et conduisent une fois à la connexion', () => {
      for (const adresse of ['/api/taches', '/api/navigation', '/api/echanges']) {
        http.get(adresse).subscribe({ error: () => undefined });
        serveur.expectOne(adresse).flush({}, { status: 401, statusText: 'Unauthorized' });
      }
      expect(notifications.erreur).not.toHaveBeenCalled();
      expect(routeur.navigate).toHaveBeenCalledOnceWith(['/connexion'], { queryParams: { motif: 'session-terminee' } });
      expect(TestBed.inject(ContexteUtilisateur).estAuthentifie()).toBeFalse();
    });

    it('un mot de passe ou un code refusé aux adresses de session reste annoncé, sans fin de session', () => {
      for (const adresse of [urlApi('/api/session'), urlApi('/api/session/reauthentification')]) {
        http.post(adresse, {}).subscribe({ error: () => undefined });
        serveur.expectOne(adresse).flush({ detail: 'Identifiant ou mot de passe invalide.' }, { status: 401, statusText: 'Unauthorized' });
      }
      expect(notifications.erreur).toHaveBeenCalledTimes(2);
      expect(routeur.navigate).not.toHaveBeenCalled();
      expect(TestBed.inject(ContexteUtilisateur).estAuthentifie()).toBeTrue();
    });
  });

  describe('appels de session', () => {
    let session: Session;
    let contexte: ContexteUtilisateur;

    beforeEach(() => {
      session = TestBed.inject(Session);
      contexte = TestBed.inject(ContexteUtilisateur);
    });

    it('les fournisseurs offerts, ou aucun si le serveur ne répond pas', async () => {
      const offres = session.offresDeFederation();
      serveur.expectOne(urlApi('/api/session/federation')).flush([{ etablissement: 'SQ-CN', libelle: 'Entra ID' }]);
      expect(await offres).toEqual([{ etablissement: 'SQ-CN', libelle: 'Entra ID' }]);
      const aucune = session.offresDeFederation();
      serveur.expectOne(urlApi('/api/session/federation')).flush({}, { status: 500, statusText: 'Panne' });
      expect(await aucune).toEqual([]);
    });

    it('le départ nomme l’établissement, et la réauthentification le dit', async () => {
      const connexion = session.adresseDeFederation('SQ-CN');
      const depart = serveur.expectOne((requete) => requete.url === urlApi('/api/session/federation/depart'));
      expect(depart.request.params.get('etablissement')).toBe('SQ-CN');
      expect(depart.request.params.has('invite')).toBeFalse();
      depart.flush({ adresse: 'https://idp.exemple/autoriser' });
      expect(await connexion).toBe('https://idp.exemple/autoriser');

      const reauth = session.adresseDeFederation('SQ-CN', true);
      const second = serveur.expectOne((requete) => requete.url === urlApi('/api/session/federation/depart'));
      expect(second.request.params.get('invite')).toBe('reauthentification');
      second.flush({ adresse: 'https://idp.exemple/autoriser?prompt=login' });
      expect(await reauth).toContain('prompt=login');
    });

    it('la réauthentification transmet le code seulement s’il est saisi', async () => {
      const sansCode = session.reauthentifier('secret', ' ');
      const premiere = serveur.expectOne(urlApi('/api/session/reauthentification'));
      expect(premiere.request.body).toEqual({ motDePasse: 'secret' });
      premiere.flush(null);
      await sansCode;
      const avecCode = session.reauthentifier('secret', ' 123456 ');
      const requete = serveur.expectOne(urlApi('/api/session/reauthentification'));
      expect(requete.request.body).toEqual({ motDePasse: 'secret', code: '123456' });
      requete.flush(null);
      await avecCode;
    });

    it('la sonde de session est d’arrière-plan, et une session institutionnelle est retenue comme telle', async () => {
      const etat = session.verifierLaSession();
      const sonde = serveur.expectOne(urlApi('/api/session'));
      expect(sonde.request.headers.get('X-Telesoin-Arriere-Plan')).toBe(ARRIERE_PLAN.get('X-Telesoin-Arriere-Plan'));
      sonde.flush({});
      expect(await etat).toBe('ouverte');

      const reprise = session.reprendreDepuisLeServeur();
      serveur.expectOne(urlApi('/api/session')).flush({
        identifiant: 'inf.tremblay', nomAffichage: 'Louise', etablissement: 'SQ-CN', nomEtablissement: 'CN',
        roles: ['ROLE_TS_INTERVENANT'], motDePasseAChanger: false, etablissementFederation: 'SQ-CN',
      });
      expect(await reprise).toBeTrue();
      expect(contexte.utilisateur()?.etablissementFederation).toBe('SQ-CN');
    });

    it('une fin de session motivée ne réécrit pas la destination déjà choisie', async () => {
      contexte.definir({ identifiant: 'a', nomAffichage: 'A', etablissement: 'SQ', nomEtablissement: 'SQ', roles: [] });
      const etat = session.verifierLaSession();
      refuser(urlApi('/api/session'), 401, 'inactivite');
      expect(await etat).toBe('close');
      expect(routeur.navigate).toHaveBeenCalledTimes(1);
      expect(routeur.navigate).toHaveBeenCalledWith(['/connexion'], { queryParams: { motif: 'inactivite' } });
    });
  });
});
