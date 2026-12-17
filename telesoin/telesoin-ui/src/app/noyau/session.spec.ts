import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { SANS_ANNONCE } from './sans-annonce';
import { Session } from './session';

/**
 * Résolution de l'identité au démarrage.
 *
 * <p>Le point délicat n'est pas d'ouvrir une session : c'est de décider <strong>qui fait
 * autorité</strong>. Le stockage local ne prouve rien — il est écrit par la page, donc par
 * quiconque exécute du script dans l'onglet. Le serveur tranche.
 *
 * <p>Ce que ces essais couvrent est justement ce qu'aucun scénario de bout en bout ne visite : les
 * sessions <em>malformées</em>. Un scénario injecte toujours une identité complète ; personne ne
 * simule un stockage à demi écrit par une version antérieure de l'application.
 */
describe('Session', () => {
  const identiteComplete = {
    identifiant: 'inf.tremblay',
    nomAffichage: 'Louise Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_INTERVENANT'],
  };

  let session: Session;
  let serveur: HttpTestingController;
  let contexte: ContexteUtilisateur;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    session = TestBed.inject(Session);
    serveur = TestBed.inject(HttpTestingController);
    contexte = TestBed.inject(ContexteUtilisateur);
  });

  afterEach(() => {
    serveur.verify();
    sessionStorage.clear();
  });

  it('ne suppose aucune identité lorsque rien n’est stocké', () => {
    /*
     * L'application retombait autrefois sur un compte de développement. Elle supposait ainsi une
     * identité d'infirmière sans que personne ne se soit connecté — ce qui rendait la connexion
     * invisible, et rendait invisible du même coup le fait qu'il n'y en avait pas.
     */
    session.demarrer();

    expect(contexte.estAuthentifie()).toBeFalse();
    serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });
  });

  it('affiche sans attendre le réseau ce que le stockage porte déjà', () => {
    // Interroger le serveur seul ferait clignoter l'application à chaque rechargement : écran de
    // connexion, puis contenu.
    sessionStorage.setItem('telesoin.session', JSON.stringify(identiteComplete));

    session.demarrer();

    expect(contexte.utilisateur()?.identifiant).toBe('inf.tremblay');
    serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });
  });

  it('écarte une session incomplète plutôt que de démarrer sur une identité partielle', () => {
    /*
     * Cas réel : un stockage écrit par une version antérieure, à qui il manque un champ. Le lire
     * tel quel produirait un établissement « undefined » qui voyagerait dans chaque requête, et
     * des refus serveur incompréhensibles.
     */
    sessionStorage.setItem(
      'telesoin.session',
      JSON.stringify({ identifiant: 'inf.tremblay', roles: ['ROLE_TS_INTERVENANT'] }),
    );

    session.demarrer();

    expect(contexte.estAuthentifie()).toBeFalse();
    serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });
  });

  it('écarte un stockage illisible sans empêcher l’application de démarrer', () => {
    sessionStorage.setItem('telesoin.session', '{ceci n’est pas du JSON');

    expect(() => session.demarrer()).not.toThrow();
    expect(contexte.estAuthentifie()).toBeFalse();
    serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });
  });

  it('déconnecte lorsque le serveur ne reconnaît plus la session', async () => {
    /*
     * C'est la règle qui manquait, et son absence se voyait en exploitation seulement : une fois
     * la session expirée, un rechargement rouvrait l'application comme si l'on était connecté — la
     * garde laissait entrer sur la foi du stockage local — puis chaque requête répondait « Accès
     * refusé ». On y lit une application cassée, alors que la session a simplement pris fin.
     */
    sessionStorage.setItem('telesoin.session', JSON.stringify(identiteComplete));

    session.demarrer();
    expect(contexte.estAuthentifie()).withContext('avant la réponse du serveur').toBeTrue();
    serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });
    await Promise.resolve();

    expect(contexte.estAuthentifie()).toBeFalse();
    // Le stockage est vidé aussi : le garder ferait réapparaître l'identité au rechargement
    // suivant, et le va-et-vient serait plus déroutant que la déconnexion.
    expect(sessionStorage.getItem('telesoin.session')).toBeNull();
  });

  it('laisse le serveur trancher : sa réponse remplace ce que portait le stockage', async () => {
    sessionStorage.setItem('telesoin.session', JSON.stringify(identiteComplete));

    session.demarrer();
    serveur.expectOne('/api/session').flush({
      ...identiteComplete,
      identifiant: 'dr.gagnon',
      nomAffichage: 'Docteur Gagnon',
      roles: ['ROLE_TS_PILOTAGE'],
      motDePasseAChanger: false,
    });
    // La reprise est asynchrone : sans cette respiration, on mesure l'état d'avant la réponse.
    await Promise.resolve();

    expect(contexte.utilisateur()?.identifiant).toBe('dr.gagnon');
    expect(contexte.possedeUnDes('ROLE_TS_PILOTAGE')).toBeTrue();
  });

  it('retient les permissions résolues que rend le serveur, et ne les invente pas quand il n’en rend pas', async () => {
    session.demarrer();
    serveur.expectOne('/api/session').flush({
      ...identiteComplete,
      roles: [],
      permissions: ['objets-connectes.parc.gerer'],
      motDePasseAChanger: false,
    });
    await Promise.resolve();
    expect(contexte.possedeLaPermission('objets-connectes.parc.gerer', 'ROLE_TS_PARC')).toBeTrue();
    expect(sessionStorage.getItem('telesoin.session')).toContain('objets-connectes.parc.gerer');

    const promesse = session.ouvrirParMotDePasse('inf.tremblay', 'Telesoin2026!');
    serveur.expectOne('/api/session').flush({ ...identiteComplete, motDePasseAChanger: false });
    await promesse;
    // Un champ vide inventé se lirait « aucune permission » et retirerait les gestes des rôles de départ.
    expect(contexte.utilisateur()?.permissions).toBeUndefined();
  });

  it('écarte une session stockée dont les permissions sont mal formées', () => {
    sessionStorage.setItem('telesoin.session', JSON.stringify({ ...identiteComplete, permissions: 'toutes' }));

    session.demarrer();

    expect(contexte.estAuthentifie()).toBeFalse();
    serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });
  });

  it('ouvre une session par mot de passe et la conserve pour le rechargement', async () => {
    const promesse = session.ouvrirParMotDePasse('inf.tremblay', 'Telesoin2026!');

    const requete = serveur.expectOne('/api/session');
    expect(requete.request.method).toBe('POST');
    // Le mot de passe part dans le corps, jamais dans l'adresse : une adresse s'inscrit dans les
    // journaux du relais et dans l'historique du navigateur.
    expect(requete.request.body).toEqual({
      identifiant: 'inf.tremblay',
      motDePasse: 'Telesoin2026!',
    });
    requete.flush({ ...identiteComplete, motDePasseAChanger: false });

    await promesse;
    expect(contexte.utilisateur()?.nomAffichage).toBe('Louise Tremblay');
    expect(sessionStorage.getItem('telesoin.session')).toContain('inf.tremblay');
  });

  it('laisse l’écran de connexion dire lui-même un mot de passe ou un code refusé', async () => {
    const parMotDePasse = session.ouvrirParMotDePasse('inf.tremblay', 'mauvais').catch(() => undefined);
    const premiere = serveur.expectOne('/api/session');
    expect(premiere.request.context.get(SANS_ANNONCE)).toBeTrue();
    premiere.flush({}, { status: 401, statusText: 'Unauthorized' });
    await parMotDePasse;

    const parCode = session.acheverAvecLeSecondFacteur('000000', false).catch(() => undefined);
    const seconde = serveur.expectOne('/api/session/second-facteur');
    expect(seconde.request.context.get(SANS_ANNONCE)).toBeTrue();
    seconde.flush({}, { status: 401, statusText: 'Unauthorized' });
    await parCode;
    expect(contexte.estAuthentifie()).toBeFalse();
  });

  it('ferme la session du serveur, et pas seulement celle de l’appareil', () => {
    // Ne vider que le stockage local laisserait le témoin valable : un simple rechargement
    // rouvrirait la session qu'on vient de quitter.
    session.ouvrir({ ...identiteComplete, roles: ['ROLE_TS_INTERVENANT'] });

    session.terminer();

    expect(contexte.estAuthentifie()).toBeFalse();
    expect(sessionStorage.getItem('telesoin.session')).toBeNull();
    expect(serveur.expectOne('/api/session').request.method).toBe('DELETE');
  });

  it('termine proprement même si le serveur refuse la fermeture', () => {
    // Le témoin peut avoir expiré. L'appareil doit se déconnecter quand même — l'inverse
    // laisserait quelqu'un connecté à l'écran parce que le réseau est tombé.
    session.ouvrir({ ...identiteComplete, roles: ['ROLE_TS_INTERVENANT'] });

    session.terminer();
    serveur.expectOne('/api/session').flush({}, { status: 500, statusText: 'x' });

    expect(contexte.estAuthentifie()).toBeFalse();
  });

  describe('vérification demandée par la voie temps réel', () => {
    it('une session qui tient ne change rien', async () => {
      contexte.definir({ ...identiteComplete, roles: ['ROLE_TS_INTERVENANT'] });

      const verdict = session.verifierLaSession();
      serveur.expectOne('/api/session').flush({ ...identiteComplete, motDePasseAChanger: false });

      expect(await verdict).toBe('ouverte');
      expect(contexte.utilisateur()?.identifiant).toBe('inf.tremblay');
    });

    it('une session close (401) suit la fin de session commune : identité effacée, retour à la connexion', async () => {
      const routeur = TestBed.inject(Router);
      const navigation = spyOn(routeur, 'navigate').and.resolveTo(true);
      sessionStorage.setItem('telesoin.session', JSON.stringify(identiteComplete));
      contexte.definir({ ...identiteComplete, roles: ['ROLE_TS_INTERVENANT'] });

      const verdict = session.verifierLaSession();
      serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });

      expect(await verdict).toBe('close');
      expect(contexte.estAuthentifie()).toBeFalse();
      expect(sessionStorage.getItem('telesoin.session')).toBeNull();
      expect(navigation).toHaveBeenCalledOnceWith(['/connexion'], { queryParams: { motif: 'session-terminee' } });
      expect(session.prendreLeMotifDeFin()).withContext('rendu une fois').toBe('session-terminee');
      expect(session.prendreLeMotifDeFin()).toBeNull();
    });

    it('un serveur injoignable ne déconnecte pas : un hoquet du réseau ne dit rien de la session', async () => {
      contexte.definir({ ...identiteComplete, roles: ['ROLE_TS_INTERVENANT'] });

      const verdict = session.verifierLaSession();
      serveur.expectOne('/api/session').error(new ProgressEvent('error'), { status: 0 });

      expect(await verdict).toBe('injoignable');
      expect(contexte.estAuthentifie()).toBeTrue();
    });
  });
});
