import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { ConsoleObjets } from './console-objets';
import { ServiceConsole } from './service-console';

/**
 * Mise en service depuis la console (DYN-09) : le geste se décide par la permission que le serveur
 * exige, {@code objets-connectes.parc.gerer}, et non par le rôle du magasin.
 */
describe('Console des objets connectés — mise en service par permission', () => {
  let fixture: ComponentFixture<ConsoleObjets>;
  let http: HttpTestingController;

  const RESERVE_AU_PARC = 'la mise en service revient à qui gère le parc';
  const OXYMETRE = {
    code: 'OXY',
    fabricant: 'Nonin',
    modele: '3230',
    famille: 'OXYMETRE',
    libelleFamille: 'Oxymètre',
    libelleProtocole: 'Bluetooth basse énergie',
    libelleFormat: 'Hexadécimal',
    parametresRecueillis: ['SpO2'],
  };

  async function ouvrir(roles: readonly Role[], permissions?: readonly string[]): Promise<void> {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'compte',
      nomAffichage: 'Compte',
      etablissement: 'SQ-CN',
      nomEtablissement: 'Capitale-Nationale',
      roles,
      ...(permissions ? { permissions } : {}),
    });
    fixture = TestBed.createComponent(ConsoleObjets);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/objets-connectes/modeles')).flush([OXYMETRE]);
    // Un essai concluant : seule l'habilitation sépare alors l'écran du bouton.
    const essai = TestBed.inject(ServiceConsole).eprouverUneCharge('OXY', '0A');
    http.expectOne(urlApi('/api/objets-connectes/banc-essai')).flush({
      decodee: true,
      codeModele: 'OXY',
      format: 'HEX',
      libelleFormat: 'Hexadécimal',
      protocole: 'BLE',
      lectures: [],
    });
    await essai;
    fixture.detectChanges();
  }

  const texte = () => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const boutonEntrer = () =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).find((bouton) =>
      bouton.textContent?.includes('Entrer au parc'),
    );

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ConsoleObjets],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('offre le bouton à un rôle personnalisé qui porte la seule permission de gérer le parc', async () => {
    await ouvrir([], ['objets-connectes.console.utiliser', 'objets-connectes.parc.gerer']);
    expect(boutonEntrer()).toBeDefined();
    expect(texte()).not.toContain(RESERVE_AU_PARC);
  });

  describe('une fois offerte', () => {
    async function entrerAuParc(reponse: { status: number; statusText: string } | null): Promise<void> {
      await ouvrir([], ['objets-connectes.parc.gerer']);
      const choix = (fixture.nativeElement as HTMLElement).querySelector('#modele-a-eprouver') as HTMLSelectElement;
      choix.value = 'OXY';
      choix.dispatchEvent(new Event('change'));
      fixture.detectChanges();
      const serie = (fixture.nativeElement as HTMLElement).querySelector('input[placeholder="OXY-2026-0042"]') as HTMLInputElement;
      serie.value = '  OXY-1  ';
      serie.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      boutonEntrer()?.click();
      const envoi = http.expectOne(urlApi('/api/parc'));
      // Le numéro part nettoyé, avec la famille et le modèle du catalogue, non le code d'affichage.
      expect(envoi.request.body).toEqual({ numeroDeSerie: 'OXY-1', famille: 'OXYMETRE', modele: '3230' });
      if (reponse) {
        envoi.flush({ message: 'refus' }, reponse);
      } else {
        envoi.flush(null);
      }
      await fixture.whenStable();
      fixture.detectChanges();
    }

    it("entre l'appareil au parc et renvoie à l'appairage", async () => {
      await entrerAuParc(null);
      expect(texte()).toContain('Prêt à être apparié.');
    });

    it("un refus du serveur n'annonce pas l'appareil comme prêt", async () => {
      await entrerAuParc({ status: 403, statusText: 'Refusé' });
      expect(texte()).not.toContain('Prêt à être apparié.');
    });
  });

  it('le retire à qui ne porte pas la permission, même avec le rôle du magasin', async () => {
    // Permissions résolues : elles font foi, comme côté serveur; le rôle de départ ne tranche plus.
    await ouvrir(['ROLE_TS_PARC'], ['objets-connectes.console.utiliser', 'objets-connectes.parc.consulter']);
    expect(boutonEntrer()).toBeUndefined();
    expect(texte()).toContain(RESERVE_AU_PARC);
  });

  it('sans permissions rendues par la session, le rôle de départ décide, comme le serveur', async () => {
    await ouvrir(['ROLE_TS_PARC']);
    expect(boutonEntrer()).toBeDefined();
  });

  it("sans permissions rendues, l'administration éprouve sans pouvoir mettre en service", async () => {
    await ouvrir(['ROLE_TS_ADMINISTRATION']);
    expect(boutonEntrer()).toBeUndefined();
    expect(texte()).toContain(RESERVE_AU_PARC);
  });
});
