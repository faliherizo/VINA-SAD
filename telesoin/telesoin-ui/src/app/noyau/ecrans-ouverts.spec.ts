import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';

import { urlApi } from './configuration';
import { EcransOuverts, entreeDuPlan } from './ecrans-ouverts';
import { gardeEcranOuvert } from './garde-ecran-ouvert';
import { Notifications } from './notifications';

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

  const adresse = urlApi('/api/navigation') + '?surface=WEB';

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    ecrans = TestBed.inject(EcransOuverts);
    http = TestBed.inject(HttpTestingController);
    routeur = TestBed.inject(Router);
    notifications = TestBed.inject(Notifications);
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
    expect(ecrans.estOuvert('/rapports')).toBeTrue();
  });

  it('ne garde que les chemins que le serveur déclare, une seule requête pour deux appels', async () => {
    const premier = ecrans.charger();
    const second = ecrans.charger();
    http.expectOne(adresse).flush([{ chemin: '/journal', module: 'plateforme' }]);
    await Promise.all([premier, second]);

    expect(ecrans.estOuvert('/journal')).toBeTrue();
    expect(ecrans.estOuvert('/rapports')).toBeFalse();
  });

  it('un échec ne masque rien, et la requête sera retentée', async () => {
    const attente = ecrans.charger();
    http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
    await attente;
    expect(ecrans.estOuvert('/rapports')).toBeTrue();

    await chargerAvec(['/journal']);
    expect(ecrans.estOuvert('/rapports')).toBeFalse();
  });

  it("oublier rend la liste inconnue jusqu'au prochain chargement", async () => {
    await chargerAvec(['/journal']);
    ecrans.oublier();
    expect(ecrans.estOuvert('/rapports')).toBeTrue();
    await chargerAvec([]);
    expect(ecrans.estOuvert('/journal')).toBeFalse();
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
      const erreur = spyOn(notifications, 'erreur');
      const resultat = garder('/rapports/mensuel');
      http.expectOne(adresse).flush([{ chemin: '/journal', module: 'plateforme' }]);
      const decision = await resultat;

      expect(decision).toBeInstanceOf(UrlTree);
      expect(routeur.serializeUrl(decision as UrlTree)).toBe('/accueil');
      expect(erreur).toHaveBeenCalledWith(
        'Fonction non offerte à votre établissement',
        jasmine.stringContaining("n'est pas activé pour votre établissement"),
      );
    });
  });
});
