import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { Accueil } from './accueil';
import { ServiceDeLAccueil } from './service-de-l-accueil';

/**
 * Accueil (DYN-09, FONC-T06) : les cartes suivent la décision du serveur. Une carte dont l'écran
 * est fermé à l'établissement ne conduit pas à « Fonction non offerte »; un rôle personnalisé voit
 * les espaces que ses permissions lui ouvrent.
 */
function enAttente(): Promise<never> {
  return new Promise<never>(() => undefined);
}

describe('Accueil', () => {
  let http: HttpTestingController;
  let contexte: ContexteUtilisateur;
  let ecrans: EcransOuverts;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Accueil],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        // Les lectures de l'accueil par rôle restent en attente : ces essais portent sur la variante rendue.
        { provide: ServiceDeLAccueil, useValue: jasmine.createSpyObj('ServiceDeLAccueil', {
          interventionsDuJour: enAttente(), mesTaches: enAttente(), compteursDesTaches: enAttente(), aDecider: enAttente(),
          mesBrouillons: enAttente(), chargeDeTravail: enAttente(), suivi: enAttente(), anomalies: enAttente(),
          compteursDesDemandes: enAttente(),
        }) },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    contexte = TestBed.inject(ContexteUtilisateur);
    ecrans = TestBed.inject(EcransOuverts);
  });

  afterEach(() => http.verify());

  function connecter(...roles: Role[]): void {
    contexte.definir({
      identifiant: 'p.essai',
      nomAffichage: 'Personne Essai',
      etablissement: 'SQ-CN',
      nomEtablissement: 'Établissement d’essai',
      roles,
    });
  }

  async function serveur(chemins: readonly string[]): Promise<void> {
    const attente = ecrans.charger();
    http.expectOne(urlApi('/api/navigation') + '?surface=WEB')
      .flush(chemins.map((chemin) => ({ chemin, module: 'm' })));
    await attente;
  }

  function cartes(): string[] {
    const fixture = TestBed.createComponent(Accueil);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return [...element.querySelectorAll('nav[aria-label="Vos espaces"] a strong')].map((e) => e.textContent ?? '');
  }

  function texte(): string {
    const fixture = TestBed.createComponent(Accueil);
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  it('tant que le serveur ne s’est pas prononcé, le rôle oriente', () => {
    connecter('ROLE_TS_INSCRIPTION', 'ROLE_TS_EXTRACTION');
    expect(cartes()).toEqual(['Inscription au suivi', 'Extraction des données']);
  });

  it('une carte dont le serveur ferme l’écran disparaît', async () => {
    connecter('ROLE_TS_INSCRIPTION', 'ROLE_TS_EXTRACTION');
    await serveur(['/registre-usagers']);
    expect(cartes()).toEqual(['Inscription au suivi']);
  });

  it('le serveur n’ajoute pas à un rôle de départ les espaces d’un autre public', async () => {
    connecter('ROLE_TS_INSCRIPTION');
    await serveur(['/registre-usagers', '/tableau-bord']);
    expect(cartes()).toEqual(['Inscription au suivi']);
  });

  describe('accueil par rôle (US-573, maquette E01)', () => {
    function rendu(): HTMLElement {
      const fixture = TestBed.createComponent(Accueil);
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    it('l’intervenante ouvre sur « Ma journée », même si elle coordonne aussi', () => {
      connecter('ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE');
      const page = rendu();
      expect(page.querySelector('ts-ma-journee')).not.toBeNull();
      expect(page.querySelector('ts-tableau-de-coordination')).toBeNull();
      expect(page.querySelector('nav[aria-label="Vos espaces"]')).toBeNull();
    });

    it('la coordination ouvre sur le tableau de coordination', () => {
      connecter('ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION');
      const page = rendu();
      expect(page.querySelector('ts-tableau-de-coordination h1')?.textContent).toContain('Tableau de coordination');
      expect(page.querySelector('ts-ma-journee')).toBeNull();
    });
  });

  it('l’administration de l’établissement voit son espace, non celui du pilotage que ses réglages ouvrent (US-635)', async () => {
    connecter('ROLE_TS_ADMINISTRATION');
    await serveur(['/administration', '/protocoles', '/questionnaires']);
    expect(cartes()).toEqual(["Administration de l'établissement"]);
  });

  it('l’exploitant de la plateforme voit son espace, non un écran qui lui dit qu’il n’en a aucun (US-628)', async () => {
    connecter('ROLE_TS_SUPER_ADMIN');
    await serveur(['/exploitation', '/exploitation/modules']);
    expect(cartes()).toEqual(['Exploitation de la plateforme']);
    expect(texte()).not.toContain('Aucun espace ne vous est ouvert');
  });

  it('un rôle personnalisé voit les espaces que le serveur lui ouvre', async () => {
    connecter();
    await serveur(['/extraction', '/journal']);
    expect(cartes()).toEqual(['Extraction des données']);
  });

  it('sans aucun espace ouvert, l’écran le dit et dit à qui s’adresser', async () => {
    connecter('ROLE_TS_EXTRACTION');
    await serveur([]);
    expect(texte()).toContain('Aucun espace ne vous est ouvert');
  });

  it('un seul espace : la présentation le décrit', () => {
    connecter('ROLE_TS_EXTRACTION');
    expect(texte()).toContain("Personne Essai — Jeux de données d'évaluation et dictionnaire.");
  });

  it('l’usager est conduit à son espace sans étape', () => {
    const routeur = TestBed.inject(Router);
    const navigation = spyOn(routeur, 'navigate').and.resolveTo(true);
    connecter('ROLE_TS_USAGER');
    TestBed.createComponent(Accueil);
    expect(navigation).toHaveBeenCalledWith(['/mon-espace', 'p.essai']);
  });

  it('sans identité, l’écran le dit', () => {
    expect(texte()).toContain('Vous n’êtes pas identifié.');
  });
});
