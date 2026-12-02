import { TestBed } from '@angular/core/testing';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../../noyau/modules-offerts';
import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { Offre, OffreDesMessages, avisOfferts, destinationDesMessages, vuesOffertes } from './offre-des-messages';

const AUCUNE_SOURCE = { affectations: false, notifications: false, changements: false, corrections: false, taches: false, portail: false };

function offre(autres: Partial<Offre> = {}): Offre {
  return { echanges: true, messagerie: true, sources: { ...AUCUNE_SOURCE, taches: true }, ...autres };
}

/** US-580 (maquette E16) : ce que la page « Messages » offre, et où mène l'entrée de la barre. */
describe('Offre de la page Messages', () => {
  describe('les vues', () => {
    it('range les vues offertes dans l’ordre de la page : échanges, messagerie, avis', () => {
      expect(vuesOffertes(offre()).map((une) => une.chemin)).toEqual(['/echanges', '/messagerie', '/messages']);
      expect(vuesOffertes(offre({ echanges: false, sources: AUCUNE_SOURCE })).map((une) => une.vue)).toEqual(['messagerie']);
    });

    it('offre les avis dès qu’une de leurs sources l’est', () => {
      expect(avisOfferts(offre({ sources: AUCUNE_SOURCE }))).toBeFalse();
      expect(avisOfferts(offre({ sources: { ...AUCUNE_SOURCE, portail: true } }))).toBeTrue();
    });

    it('mène à la première vue qui a du non-lu, sinon à la première offerte, sinon nulle part', () => {
      expect(destinationDesMessages(offre(), {})).toBe('/echanges');
      expect(destinationDesMessages(offre(), { echanges: 0, messagerie: 2 })).toBe('/messagerie');
      expect(destinationDesMessages(offre({ echanges: false, messagerie: false }), { messagerie: 3 })).toBe('/messages');
      expect(destinationDesMessages(offre({ echanges: false, messagerie: false, sources: AUCUNE_SOURCE }), {})).toBeNull();
    });
  });

  describe('le service', () => {
    let offerts: Set<string>;
    let roles: readonly Role[];
    let permissions: Set<string>;
    let modules: Record<string, boolean | null>;

    beforeEach(() => {
      offerts = new Set();
      roles = [];
      permissions = new Set();
      modules = { communication: true, 'communication.messagerieUsager': true };
      TestBed.configureTestingModule({
        providers: [
          { provide: NavigationOfferte, useValue: { estOffert: (chemin: string) => offerts.has(chemin) } },
          { provide: ModulesOfferts, useValue: { aMontrer: (module: string) => modules[module] ?? null } },
          {
            provide: ContexteUtilisateur,
            useValue: {
              possedeUnDes: (...voulus: Role[]) => voulus.some((role) => roles.includes(role)),
              possedeLaPermission: (permission: string) => permissions.has(permission),
            },
          },
        ],
      });
    });

    it('offre à la coordination les échanges, la messagerie et chaque source d’avis selon ses écrans', () => {
      offerts = new Set(['/echanges', '/messagerie', '/agenda', '/routes', '/changements-de-situation', '/services-rendus', '/taches']);
      roles = ['ROLE_TS_PILOTAGE'];
      permissions = new Set(['services-rendus.corrections.approuver']);
      expect(TestBed.inject(OffreDesMessages).offre()).toEqual({
        echanges: true,
        messagerie: true,
        sources: { affectations: true, notifications: true, changements: true, corrections: true, taches: true, portail: false },
      });
    });

    it('ne lit les corrections que pour qui peut les trancher; les notifications suivent aussi les routes', () => {
      offerts = new Set(['/services-rendus', '/routes']);
      const lue = TestBed.inject(OffreDesMessages).offre();
      expect(lue.sources.corrections).toBeFalse();
      expect(lue.sources.notifications).toBeTrue();
      expect(lue.sources.affectations).toBeFalse();
    });

    it('mène le partenaire aux échanges par son portail, et lui offre les avis du portail', () => {
      offerts = new Set(['/portail-partenaire']);
      roles = ['ROLE_TS_PARTENAIRE'];
      const lue = TestBed.inject(OffreDesMessages).offre();
      expect(lue.echanges).toBeTrue();
      expect(lue.messagerie).toBeFalse();
      expect(lue.sources.portail).toBeTrue();
    });

    it('retire la messagerie sans le module, et à l’usager sans « messagerie avec l’usager »', () => {
      offerts = new Set(['/messagerie']);
      roles = ['ROLE_TS_USAGER'];
      const service = TestBed.inject(OffreDesMessages);
      expect(service.messagerie()).toBeTrue();
      modules['communication.messagerieUsager'] = false;
      expect(TestBed.runInInjectionContext(() => new OffreDesMessages()).messagerie()).toBeFalse();
      modules['communication'] = false;
      roles = ['ROLE_TS_INTERVENANT'];
      expect(TestBed.runInInjectionContext(() => new OffreDesMessages()).messagerie()).toBeFalse();
      modules['communication'] = true;
      expect(TestBed.runInInjectionContext(() => new OffreDesMessages()).messagerie()).toBeTrue();
    });
  });
});
