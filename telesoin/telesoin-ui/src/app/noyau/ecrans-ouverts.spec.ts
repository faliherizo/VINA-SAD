import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';

import { urlApi } from './configuration';
import { ContexteUtilisateur, Role, Utilisateur } from './contexte-utilisateur';
import { EcransOuverts, entreeDuPlan, entreesDuChemin, rolesDuChemin } from './ecrans-ouverts';
import { gardeEcranOuvert } from './garde-ecran-ouvert';
import { Notifications } from './notifications';
import { EntreeDeNavigation } from './plan-de-navigation';

/**
 * Écrans ouverts par le serveur (US-105).
 *
 * <p>Ce qui compte : un module désactivé disparaît du menu et son adresse conduit à un refus
 * expliqué; une réponse absente ou en échec ne masque rien.
 */
describe('Écrans ouverts par le serveur', () => {
  let ecrans: EcransOuverts;
  let http: HttpTestingController;
  let routeur: Router;
  let notifications: Notifications;
  let contexte: ContexteUtilisateur;

  const adresse = urlApi('/api/navigation') + '?surface=WEB';
  const pilote: Utilisateur = {
    identifiant: 'pil.gagnon',
    nomAffichage: 'Marc Gagnon',
    etablissement: 'SQ-CN',
    nomEtablissement: 'CIUSSS de la Capitale-Nationale',
    roles: ['ROLE_TS_PILOTAGE'],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    ecrans = TestBed.inject(EcransOuverts);
    http = TestBed.inject(HttpTestingController);
    routeur = TestBed.inject(Router);
    notifications = TestBed.inject(Notifications);
    contexte = TestBed.inject(ContexteUtilisateur);
  });

  afterEach(() => http.verify());

  async function chargerAvec(chemins: readonly string[]): Promise<void> {
    const attente = ecrans.charger();
    http.expectOne(adresse).flush(chemins.map((chemin) => ({ chemin, module: 'm' })));
    await attente;
  }

  function garder(url: string): Promise<boolean | UrlTree> {
    return TestBed.runInInjectionContext(
      () => gardeEcranOuvert({} as never, { url } as never) as Promise<boolean | UrlTree>,
    );
  }

  it("n'écarte rien tant que la réponse n'est pas connue", () => {
    expect(ecrans.ouvertParLeServeur('/rapports')).toBeNull();
  });

  it('ne garde que les chemins que le serveur déclare, une seule requête pour deux appels', async () => {
    const premier = ecrans.charger();
    const second = ecrans.charger();
    http.expectOne(adresse).flush([{ chemin: '/journal', module: 'plateforme' }]);
    await Promise.all([premier, second]);

    expect(ecrans.ouvertParLeServeur('/journal')).toBeTrue();
    expect(ecrans.ouvertParLeServeur('/rapports')).toBeFalse();
  });

  it('un échec ne masque rien, et la requête sera retentée', async () => {
    const attente = ecrans.charger();
    http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
    await attente;
    expect(ecrans.ouvertParLeServeur('/rapports')).toBeNull();

    await chargerAvec(['/journal']);
    expect(ecrans.ouvertParLeServeur('/rapports')).toBeFalse();
  });

  it("oublier rend la liste inconnue jusqu'au prochain chargement", async () => {
    await chargerAvec(['/journal']);
    ecrans.oublier();
    expect(ecrans.ouvertParLeServeur('/rapports')).toBeNull();
    await chargerAvec([]);
    expect(ecrans.ouvertParLeServeur('/journal')).toBeFalse();
  });

  describe('entrée du plan', () => {
    it('retient la plus longue entrée qui couvre l’adresse', () => {
      expect(entreeDuPlan('/exploitation/modules')).toBe('/exploitation/modules');
      expect(entreeDuPlan('/exploitation')).toBe('/exploitation');
      expect(entreeDuPlan('/rapports?periode=mois#haut')).toBe('/rapports');
      expect(entreeDuPlan('/taches/42')).toBe('/taches');
    });

    it("ne confond pas un préfixe de mot avec un sous-chemin, et ignore ce qui n'est pas au plan", () => {
      expect(entreeDuPlan('/rapportsx')).toBeNull();
      expect(entreeDuPlan('/aide')).toBeNull();
    });

    it("rattache une adresse déplacée par la refonte à l'entrée qu'elle garde (US-574)", () => {
      expect(entreeDuPlan('/demandes/listes-d-attente?service=s1')).toBe('/listes-d-attente');
      expect(entreeDuPlan('/demandes/orientations')).toBe('/demandes');
    });

    it('rattache les vues déplacées de la page Services rendus à leur ancienne entrée (US-577)', () => {
      expect(entreeDuPlan('/services-rendus/suivi-des-interventions')).toBe('/suivi-des-interventions');
      expect(entreeDuPlan('/services-rendus/factures-des-prestataires')).toBe('/factures-des-prestataires');
      expect(entreeDuPlan('/services-rendus/corrections')).toBe('/services-rendus');
      expect(entreeDuPlan('/services-rendus?occurrence=o1')).toBe('/services-rendus');
    });

    it('donne aux types de plan leur propre entrée (US-635), et rattache les cibles aux rapports (US-579)', () => {
      expect(entreeDuPlan('/parametrage/types-de-plan')).toBe('/parametrage/types-de-plan');
      expect(entreeDuPlan('/rapports/cibles')).toBe('/rapports');
    });

    it("laisse l'écran d'un objet hors de l'entrée qui le préfixe : le service rendu s'ouvre aussi au partenaire", () => {
      expect(entreeDuPlan('/agenda/occurrences/e31/service-rendu')).toBeNull();
      expect(entreeDuPlan('/agenda/occurrences/e31/service-rendu?retour=portail')).toBeNull();
      expect(entreeDuPlan('/agenda')).toBe('/agenda');
      expect(entreeDuPlan('/agenda/occurrences/e31/service-rendu/autre')).toBe('/agenda');
    });
  });

  describe('garde', () => {
    it("laisse passer une adresse absente du plan sans interroger le serveur", async () => {
      expect(await garder('/aide')).toBeTrue();
    });

    it('laisse passer un écran ouvert', async () => {
      const resultat = garder('/journal');
      http.expectOne(adresse).flush([{ chemin: '/journal', module: 'plateforme' }]);
      expect(await resultat).toBeTrue();
    });

    it("refuse un écran d'un module non offert, le dit, et ramène à l'accueil", async () => {
      contexte.definir(pilote);
      const erreur = spyOn(notifications, 'erreur');
      const resultat = garder('/rapports/mensuel');
      http.expectOne(adresse).flush([{ chemin: '/journal', module: 'plateforme' }]);
      const decision = await resultat;

      expect(decision).toBeInstanceOf(UrlTree);
      expect(routeur.serializeUrl(decision as UrlTree)).toBe('/accueil');
      expect(erreur).toHaveBeenCalledWith(
        'Fonction non offerte à votre établissement',
        jasmine.stringContaining("n'est pas activé pour votre établissement"),
        'fr',
      );
    });

    it('DYN-09 : ouvre à un rôle personnalisé l’écran que le serveur lui déclare, sans rôle codé', async () => {
      contexte.definir({ ...pilote, roles: ['ROLE_TS_PARC'] });
      const resultat = garder('/journal');
      http.expectOne(adresse).flush([{ chemin: '/journal', module: 'plateforme' }]);
      expect(await resultat).toBeTrue();
    });

    it("refuse l'écran que ni le serveur ni les rôles n'ouvrent, en parlant d'habilitation", async () => {
      contexte.definir({ ...pilote, roles: ['ROLE_TS_PARC'] });
      const erreur = spyOn(notifications, 'erreur');
      const resultat = garder('/journal');
      http.expectOne(adresse).flush([{ chemin: '/parc', module: 'objets-connectes' }]);
      const decision = await resultat;

      expect(routeur.serializeUrl(decision as UrlTree)).toBe('/accueil');
      expect(erreur).toHaveBeenCalledWith('Écran non accessible', jasmine.stringContaining('habilitation'), 'fr');
    });

    it('ouvre les échanges au partenaire à qui le portail est offert, et à lui seul (US-578)', async () => {
      contexte.definir({ ...pilote, roles: ['ROLE_TS_PARTENAIRE'] });
      const parLePortail = garder('/echanges');
      http.expectOne(adresse).flush([{ chemin: '/portail-partenaire', module: 'partenaires' }]);
      expect(await parLePortail).toBeTrue();

      ecrans.oublier();
      contexte.definir({ ...pilote, roles: ['ROLE_TS_PARC'] });
      const sansPortail = garder('/echanges');
      http.expectOne(adresse).flush([{ chemin: '/parc', module: 'objets-connectes' }]);
      expect(await sansPortail).toBeInstanceOf(UrlTree);
    });

    it('sans réponse du serveur, les rôles du plan décident', async () => {
      contexte.definir(pilote);
      const ouvert = garder('/journal');
      http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
      expect(await ouvert).toBeTrue();

      contexte.definir({ ...pilote, roles: ['ROLE_TS_PARC'] });
      const ferme = garder('/journal');
      http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
      expect(await ferme).toBeInstanceOf(UrlTree);
    });
  });

  describe('entrée visible au menu (DYN-09)', () => {
    const avec = (...roles: readonly Role[]) => (admis: readonly Role[]) => admis.some((role) => roles.includes(role));
    const entree = (chemin: string, indice = 0): EntreeDeNavigation => entreesDuChemin(chemin)[indice]!;

    it('suit les rôles du plan tant que le serveur ne s’est pas prononcé', () => {
      expect(ecrans.estVisible(entree('/journal'), avec('ROLE_TS_PILOTAGE'))).toBeTrue();
      expect(ecrans.estVisible(entree('/journal'), avec('ROLE_TS_PARC'))).toBeFalse();
    });

    it('montre à un rôle personnalisé l’écran servi, et cache celui que le serveur ferme', async () => {
      await chargerAvec(['/journal']);
      expect(ecrans.estVisible(entree('/journal'), avec('ROLE_TS_PARC'))).toBeTrue();
      expect(ecrans.estVisible(entree('/rapports'), avec('ROLE_TS_PILOTAGE'))).toBeFalse();
    });

    it('un écran présenté à deux publics : chacun le sien, et une seule fois à qui n’a aucun des deux', async () => {
      await chargerAvec(['/messagerie']);
      const [domicile, equipe] = [entree('/messagerie', 0), entree('/messagerie', 1)];

      expect(ecrans.estVisible(domicile, avec('ROLE_TS_USAGER'))).toBeTrue();
      expect(ecrans.estVisible(equipe, avec('ROLE_TS_USAGER'))).toBeFalse();
      expect(ecrans.estVisible(domicile, avec('ROLE_TS_PARC'))).toBeFalse();
      expect(ecrans.estVisible(equipe, avec('ROLE_TS_PARC'))).toBeTrue();
    });

    it('les rôles du chemin réunissent ceux de toutes ses entrées', () => {
      expect(rolesDuChemin('/messagerie')).toEqual(
        jasmine.arrayWithExactContents([
          'ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE',
        ]),
      );
    });
  });
});
