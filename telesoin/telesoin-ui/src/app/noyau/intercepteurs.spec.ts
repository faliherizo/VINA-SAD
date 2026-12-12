import { HttpClient, HttpContext, provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { SANS_ANNONCE, intercepteurContexte, intercepteurErreurs } from './intercepteurs';
import { Notifications } from './notifications';

/**
 * Intercepteurs HTTP — ce qui s'applique à <strong>chaque</strong> requête.
 *
 * <p>C'est ce qui rend cette poignée de lignes plus risquée que n'importe quel écran : un défaut y
 * porte sur tout ce que l'application demande au serveur, et ne se manifeste sur aucun écran en
 * particulier. Un scénario de bout en bout ne les traverse que par les chemins qu'il emprunte —
 * jamais par les cas d'erreur, qui sont précisément ce qu'on veut voir se comporter correctement.
 */
describe('Intercepteurs HTTP', () => {
  let http: HttpClient;
  let serveur: HttpTestingController;
  let contexte: ContexteUtilisateur;
  let notifications: Notifications;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([intercepteurContexte, intercepteurErreurs])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    serveur = TestBed.inject(HttpTestingController);
    contexte = TestBed.inject(ContexteUtilisateur);
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => serveur.verify());

  describe('transmission du contexte', () => {
    it('n’ajoute aucune habilitation tant que personne n’est connecté', () => {
      /*
       * Envoyer des en-têtes vides serait pire que de n'en envoyer aucun : le serveur y verrait
       * une identité déclarée, et refuserait pour une raison qui n'a rien à voir avec la vraie.
       */
      http.get('/api/essai').subscribe();

      const requete = serveur.expectOne('/api/essai');
      expect(requete.request.headers.has('X-Telesoin-Utilisateur')).toBeFalse();
      expect(requete.request.headers.has('X-Telesoin-Etablissement')).toBeFalse();
      requete.flush({});
    });

    it('joint la langue choisie à chaque requête, sauf si elle en fixe une (ADR-0121)', () => {
      http.get('/api/essai').subscribe();
      http.get('/api/autre', { headers: { 'Accept-Language': 'en' } }).subscribe();

      const essai = serveur.expectOne('/api/essai');
      expect(essai.request.headers.get('Accept-Language')).toBe('fr');
      essai.flush({});
      const autre = serveur.expectOne('/api/autre');
      expect(autre.request.headers.get('Accept-Language')).toBe('en');
      autre.flush({});
    });

    it('joint l’identité, l’établissement et les rôles de la personne connectée', () => {
      contexte.definir({
        identifiant: 'inf.tremblay',
        nomAffichage: 'Louise Tremblay',
        etablissement: 'SQ-CN',
        nomEtablissement: 'Santé Québec Capitale-Nationale',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'],
      });

      http.get('/api/essai').subscribe();

      const requete = serveur.expectOne('/api/essai');
      expect(requete.request.headers.get('X-Telesoin-Utilisateur')).toBe('inf.tremblay');
      expect(requete.request.headers.get('X-Telesoin-Etablissement')).toBe('SQ-CN');
      // Les rôles voyagent séparés par des virgules : c'est la forme que le serveur relit.
      expect(requete.request.headers.get('X-Telesoin-Roles'))
        .toBe('ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION');
      requete.flush({});
    });
  });

  describe('traduction des erreurs', () => {
    function erreurAffichee(): { readonly titre: string; readonly detail?: string } | undefined {
      const messages = notifications.messages();
      const derniere = messages[messages.length - 1];
      return derniere && { titre: derniere.titre, detail: derniere.detail };
    }

    it('présente le message rédigé par le serveur, non une trace technique', () => {
      // Le serveur répond en « problem+json » : le champ « detail » est déjà écrit en français à
      // l'intention de l'intervenante. Le remplacer par un code HTTP la laisserait sans recours.
      http.get('/api/essai').subscribe({ error: () => undefined });

      serveur.expectOne('/api/essai').flush(
        { detail: 'Cette personne a refusé l’aide automatisée sur son dossier.' },
        { status: 403, statusText: 'Forbidden' },
      );

      expect(erreurAffichee()?.titre).toBe('Accès refusé');
      expect(erreurAffichee()?.detail)
        .toBe('Cette personne a refusé l’aide automatisée sur son dossier.');
    });

    it('US-648 : relaie le refus neutre d’un identifiant indisponible, en français comme en anglais, sans la valeur saisie', () => {
      // L'identifiant est unique sur toute la plateforme : le refus ne dit pas s'il est pris ici ou ailleurs, et l'écran
      // n'ajoute rien qui le dirait — ni la valeur saisie, ni un libellé « déjà pris » de son cru.
      const refus: readonly [string, string][] = [
        ['Identifiant indisponible : choisissez-en un autre.', 'fr'],
        ['Identifier unavailable: choose another one.', 'en'],
      ];
      for (const [detail, langue] of refus) {
        http.post('/api/administration/comptes', { identifiant: 'inf.abitibi' }).subscribe({ error: () => undefined });
        serveur.expectOne('/api/administration/comptes').flush(
          { status: 422, detail, langue },
          { status: 422, statusText: 'Unprocessable Entity' },
        );

        expect(erreurAffichee()?.titre).toBe('Opération refusée');
        expect(erreurAffichee()?.detail).toBe(detail);
        expect(JSON.stringify(erreurAffichee())).not.toContain('inf.abitibi');
      }
    });

    it('nomme la panne réseau autrement qu’un refus', () => {
      /*
       * Le statut 0 n'est pas une réponse du serveur : c'est l'absence de réponse. Le présenter
       * comme « une erreur est survenue » fait chercher la faute dans ce qu'on vient de saisir,
       * alors qu'il faut regarder le réseau.
       */
      http.get('/api/essai').subscribe({ error: () => undefined });
      serveur.expectOne('/api/essai').error(new ProgressEvent('erreur'), { status: 0 });

      expect(erreurAffichee()?.titre).toBe('Service injoignable');
    });

    it('donne un titre propre à chaque famille de refus', () => {
      const familles: readonly [number, string][] = [
        [404, 'Ressource introuvable'],
        [422, 'Opération refusée'],
        [500, 'Une erreur est survenue'],
      ];

      for (const [statut, titre] of familles) {
        http.get(`/api/essai-${statut}`).subscribe({ error: () => undefined });
        serveur.expectOne(`/api/essai-${statut}`)
          .flush({}, { status: statut, statusText: 'x' });
        expect(erreurAffichee()?.titre).withContext(`statut ${statut}`).toBe(titre);
      }
    });

    it('distingue une fonction non offerte à l’établissement d’une ressource introuvable', () => {
      http.get('/api/education/fiches').subscribe({ error: () => undefined });

      serveur.expectOne('/api/education/fiches').flush(
        {
          code: 'erreur.module-indisponible',
          detail: 'Cette fonction relève du module « education », qui n’est pas offert à votre établissement.',
        },
        { status: 404, statusText: 'Not Found' },
      );

      expect(erreurAffichee()?.titre).toBe('Fonction non offerte à votre établissement');
      expect(erreurAffichee()?.detail).toContain('« education »');
    });

    it('reste muet pour une requête marquée sans annonce, et transmet quand même l’erreur', () => {
      const erreur = spyOn(notifications, 'erreur');
      let transmise = false;
      http
        .get('/api/interface/libelles', { context: new HttpContext().set(SANS_ANNONCE, true) })
        .subscribe({ error: () => (transmise = true) });

      serveur.expectOne('/api/interface/libelles').flush({}, { status: 503, statusText: 'Indisponible' });

      expect(erreur).not.toHaveBeenCalled();
      expect(transmise).toBeTrue();
    });

    it('reste muet quand la sonde de session ne trouve pas de session', () => {
      /*
       * Au démarrage, l'absence de session est le cas normal d'un visiteur non connecté. L'annoncer
       * ferait s'ouvrir un bandeau rouge sur l'écran de connexion lui-même — un message d'erreur
       * pour un état qui n'a rien d'anormal, à l'endroit exact où il décourage le plus.
       */
      http.get('/api/session').subscribe({ error: () => undefined });
      serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });

      expect(notifications.messages()).toHaveSize(0);
    });

    it('reste muet aussi lorsque la fermeture de session échoue', () => {
      http.delete('/api/session').subscribe({ error: () => undefined });
      serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });

      expect(notifications.messages()).toHaveSize(0);
    });

    it('parle en revanche lorsque c’est l’ouverture de session qui échoue', () => {
      // Le silence ne vaut que pour la sonde. Une tentative de connexion refusée doit se dire :
      // sans message, l'écran paraît ignorer l'appui sur le bouton.
      http.post('/api/session', {}).subscribe({ error: () => undefined });
      serveur.expectOne('/api/session').flush({}, { status: 401, statusText: 'Unauthorized' });

      expect(notifications.messages()).toHaveSize(1);
    });

    it('laisse l’erreur poursuivre son chemin jusqu’à l’appelant', () => {
      // L'écran doit pouvoir réagir lui-même — vider un formulaire, réessayer. Un intercepteur qui
      // avale l'erreur après l'avoir affichée laisserait la page dans un état d'attente sans fin.
      let recue: unknown = null;
      http.get('/api/essai').subscribe({ error: (erreur: unknown) => (recue = erreur) });
      serveur.expectOne('/api/essai').flush({}, { status: 500, statusText: 'x' });

      expect(recue).withContext('l’erreur doit être relayée').not.toBeNull();
    });
  });
});
