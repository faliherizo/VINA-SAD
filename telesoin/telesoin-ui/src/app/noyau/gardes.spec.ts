import { TestBed } from '@angular/core/testing';
import { Router, UrlTree } from '@angular/router';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur, Utilisateur } from './contexte-utilisateur';
import { gardeAuthentification } from './garde-authentification';
import { gardePermission, gardeRoles } from './garde-role';
import { Notifications } from './notifications';

/**
 * Les gardes de navigation.
 *
 * Aucune de ces gardes ne protège quoi que ce soit — elles se contournent depuis la console, et
 * c'est le serveur qui décide. Ce qu'elles évitent, c'est de conduire quelqu'un dans une impasse :
 * un écran qui s'ouvre puis refuse tout se lit comme une panne, pas comme un refus. Ce qui est
 * vérifié ici est donc la clarté du message et la destination de repli, pas une frontière de
 * sécurité.
 */
describe('Gardes de navigation', () => {
  let contexte: ContexteUtilisateur;
  let routeur: Router;
  let notifications: Notifications;

  const intervenante: Utilisateur = {
    identifiant: 'inf.tremblay',
    nomAffichage: 'Louise Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'CIUSSS de la Capitale-Nationale',
    roles: ['ROLE_TS_INTERVENANT'],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    contexte = TestBed.inject(ContexteUtilisateur);
    routeur = TestBed.inject(Router);
    notifications = TestBed.inject(Notifications);
  });

  function executer<T>(garde: () => T): T {
    return TestBed.runInInjectionContext(garde as () => T);
  }

  describe("garde d'authentification", () => {
    it('conduit à la connexion en l’absence d’identité', () => {
      const resultat = executer(() => gardeAuthentification({} as never, {} as never));

      expect(resultat).toBeInstanceOf(UrlTree);
      expect(routeur.serializeUrl(resultat as UrlTree)).toBe('/connexion');
    });

    it('laisse passer une personne connectée', () => {
      contexte.definir(intervenante);

      expect(executer(() => gardeAuthentification({} as never, {} as never))).toBeTrue();
    });
  });

  describe('garde de rôles', () => {
    it('laisse passer qui possède un des rôles admis', () => {
      contexte.definir(intervenante);
      const garde = gardeRoles('ROLE_TS_PILOTAGE', 'ROLE_TS_INTERVENANT');

      expect(executer(() => garde({} as never, {} as never))).toBeTrue();
      expect(notifications.messages().length)
        .withContext('un accès accordé ne produit aucun message')
        .toBe(0);
    });

    it("renvoie à l'accueil et explique le refus, sans laisser deviner", () => {
      contexte.definir(intervenante);
      const garde = gardeRoles('ROLE_TS_PILOTAGE');

      const resultat = executer(() => garde({} as never, {} as never));

      expect(resultat).toBeInstanceOf(UrlTree);
      expect(routeur.serializeUrl(resultat as UrlTree)).toBe('/accueil');
      expect(notifications.messages().length).toBe(1);
      const message = notifications.messages()[0];
      expect(message.ton).toBe('erreur');
      expect(message.titre).toBe('Écran non accessible');
      expect(message.detail)
        .withContext('le message doit dire à qui s’adresser, pas seulement que c’est refusé')
        .toContain('gère les accès');
    });

    it("refuse aussi une personne non connectée, sans planter", () => {
      const garde = gardeRoles('ROLE_TS_PILOTAGE');

      expect(executer(() => garde({} as never, {} as never))).toBeInstanceOf(UrlTree);
    });
  });

  /*
   * FONC-T01, DYN-09 : le dossier d'un usager s'ouvre comme ses adresses, par permission dès que la
   * session la rend, par les rôles de départ sinon.
   */
  describe('garde de permission', () => {
    const garde = gardePermission('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE');
    const magasinier: Utilisateur = { ...intervenante, identifiant: 'magasin.parc', roles: ['ROLE_TS_PARC'] };

    it('ouvre à un rôle personnalisé qui porte la permission, sans rôle codé', () => {
      contexte.definir({ ...magasinier, permissions: ['dossier-sante.dossier.consulter'] });

      expect(executer(() => garde({} as never, {} as never))).toBeTrue();
      expect(notifications.messages().length).toBe(0);
    });

    it('refuse à qui ne la porte pas, même tenant un rôle de départ, et dit pourquoi', () => {
      contexte.definir({ ...intervenante, permissions: ['communication.messages.echanger'] });

      const resultat = executer(() => garde({} as never, {} as never));

      expect(resultat).toBeInstanceOf(UrlTree);
      expect(routeur.serializeUrl(resultat as UrlTree)).toBe('/accueil');
      expect(notifications.messages()[0].titre).toBe('Écran non accessible');
    });

    it('décide par les rôles de départ quand la session ne rend pas les permissions', () => {
      contexte.definir(intervenante);
      expect(executer(() => garde({} as never, {} as never))).toBeTrue();

      contexte.definir(magasinier);
      expect(executer(() => garde({} as never, {} as never))).toBeInstanceOf(UrlTree);
    });
  });
});
