import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { Accueil } from './accueil';

/**
 * Accueil (DYN-09, FONC-T06) : les cartes suivent la décision du serveur. Une carte dont l'écran
 * est fermé à l'établissement ne conduit pas à « Fonction non offerte »; un rôle personnalisé voit
 * les espaces que ses permissions lui ouvrent.
 */
describe('Accueil', () => {
  let http: HttpTestingController;
  let contexte: ContexteUtilisateur;
  let ecrans: EcransOuverts;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Accueil],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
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
    connecter('ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION');
    expect(cartes()).toEqual(['Pilotage clinique', 'Extraction des données']);
  });

  it('une carte dont le serveur ferme l’écran disparaît', async () => {
    connecter('ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION');
    await serveur(['/protocoles']);
    expect(cartes()).toEqual(['Pilotage clinique']);
  });

  it('le serveur n’ajoute pas à un rôle de départ les espaces d’un autre public', async () => {
    connecter('ROLE_TS_PILOTAGE');
    await serveur(['/protocoles', '/tableau-bord']);
    expect(cartes()).toEqual(['Pilotage clinique']);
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
