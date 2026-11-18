import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from './configuration';
import { ModulesOfferts, sousPartieAMontrer } from './modules-offerts';

/**
 * Modules offerts à l'établissement (FONC-T06).
 *
 * <p>Ce qui compte : une sous-partie d'un module éteint est retirée; tant que l'offre est en route,
 * elle attend; une offre inconnue — panne, réponse illisible — ne retire rien.
 */
describe('Modules offerts à l’établissement', () => {
  const adresse = urlApi('/api/navigation/modules');

  describe('décision d’affichage', () => {
    it('montre une sous-partie dont le module est offert, retire les autres', () => {
      const etat = { sorte: 'connu', offerts: new Set(['communication']) } as const;
      expect(sousPartieAMontrer(etat, 'communication')).toBeTrue();
      expect(sousPartieAMontrer(etat, 'ia-assistance')).toBeFalse();
    });

    it('fait attendre la sous-partie tant que l’offre est en route', () => {
      expect(sousPartieAMontrer({ sorte: 'en-cours' }, 'communication')).toBeNull();
    });

    it('montre tout quand l’offre est inconnue ou pas encore demandée', () => {
      expect(sousPartieAMontrer({ sorte: 'inconnu' }, 'communication')).toBeTrue();
      expect(sousPartieAMontrer({ sorte: 'non-demande' }, 'communication')).toBeTrue();
    });
  });

  describe('service', () => {
    let modules: ModulesOfferts;
    let http: HttpTestingController;

    beforeEach(() => {
      TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
      modules = TestBed.inject(ModulesOfferts);
      http = TestBed.inject(HttpTestingController);
    });

    afterEach(() => http.verify());

    async function servir(reponse: object | string): Promise<void> {
      http.expectOne(adresse).flush(reponse);
      await Promise.resolve();
      await Promise.resolve();
    }

    it('une seule requête pour deux demandes concurrentes, puis l’offre fait foi', async () => {
      const premiere = modules.charger();
      const seconde = modules.charger();
      expect(modules.aMontrer('communication')).toBeNull();

      http.expectOne(adresse).flush(['plateforme', 'communication']);
      await Promise.all([premiere, seconde]);

      expect(modules.aMontrer('communication')).toBeTrue();
      expect(modules.aMontrer('ia-assistance')).toBeFalse();
      await modules.charger();
      http.expectNone(adresse);
    });

    it('une panne ne masque rien, et la demande suivante est retentée', async () => {
      const attente = modules.charger();
      http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
      await attente;
      expect(modules.aMontrer('ia-assistance')).toBeTrue();

      const reprise = modules.charger();
      http.expectOne(adresse).flush(['plateforme']);
      await reprise;
      expect(modules.aMontrer('ia-assistance')).toBeFalse();
    });

    it('une réponse qui n’est pas une liste de clés ne masque rien', async () => {
      modules.suivre('usa.gagnon');
      await servir([{ chemin: '/journal', module: 'plateforme' }]);
      expect(modules.aMontrer('ia-assistance')).toBeTrue();

      modules.suivre('inf.tremblay');
      await servir({ modules: ['plateforme'] });
      expect(modules.aMontrer('ia-assistance')).toBeTrue();
    });

    it('à la connexion, l’offre se charge sans effacer celle qu’une sous-partie a déjà demandée', async () => {
      const demandee = modules.charger();
      modules.suivre('usa.gagnon');
      http.expectOne(adresse).flush(['plateforme']);
      await demandee;

      expect(modules.aMontrer('communication')).toBeFalse();
      modules.suivre('usa.gagnon');
      http.expectNone(adresse);
    });

    it('à la déconnexion, l’offre est oubliée; à la personne suivante, elle est relue', async () => {
      modules.suivre('usa.gagnon');
      await servir(['plateforme']);
      expect(modules.aMontrer('communication')).toBeFalse();

      modules.suivre(null);
      expect(modules.aMontrer('communication')).toBeTrue();
      http.expectNone(adresse);

      modules.suivre('inf.tremblay');
      expect(modules.aMontrer('communication')).toBeNull();
      await servir(['plateforme', 'communication']);
      expect(modules.aMontrer('communication')).toBeTrue();
    });

    it('un changement de personne sans déconnexion relit l’offre', async () => {
      modules.suivre('usa.gagnon');
      await servir(['plateforme', 'communication']);

      modules.suivre('pil.gagnon');
      expect(modules.aMontrer('communication')).toBeNull();
      await servir(['plateforme']);
      expect(modules.aMontrer('communication')).toBeFalse();
    });

    it('la réponse tardive de la personne précédente ne remplace pas celle de la suivante', async () => {
      modules.suivre('usa.gagnon');
      const abandonnee = http.expectOne(adresse);
      modules.suivre('pil.gagnon');
      const courante = http.expectOne(adresse);

      courante.flush(['plateforme']);
      abandonnee.flush(['plateforme', 'communication']);
      await Promise.resolve();
      await Promise.resolve();
      expect(modules.aMontrer('communication')).toBeFalse();
    });

    it('l’échec tardif d’une demande abandonnée ne fait pas oublier l’offre courante', async () => {
      modules.suivre('usa.gagnon');
      const abandonnee = http.expectOne(adresse);
      modules.suivre('pil.gagnon');
      await servir(['plateforme']);

      abandonnee.flush('panne', { status: 503, statusText: 'Indisponible' });
      await Promise.resolve();
      await Promise.resolve();
      expect(modules.aMontrer('communication')).toBeFalse();
      await modules.charger();
      http.expectNone(adresse);
    });
  });
});
