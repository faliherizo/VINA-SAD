import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import jsQR from 'jsqr';

import { urlApi } from '../../noyau/configuration';
import { SecondFacteur } from './second-facteur';
import { ServiceSecondFacteur } from './service-second-facteur';

/**
 * Second facteur : amorce, confirmation, codes de secours, retrait (devis 18.4, 18.5).
 *
 * <p>Le facteur imposé (ADR-0025) passe par ce service : un défaut ici enfermerait un
 * administrateur hors de son compte.
 */
describe('Service du second facteur', () => {
  let service: ServiceSecondFacteur;
  let serveur: HttpTestingController;
  const adresse = urlApi('/api/second-facteur');
  const actif = { configure: true, actif: true, codesDeSecoursRestants: 10 };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceSecondFacteur);
    serveur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => serveur.verify());

  async function repondre(attente: Promise<void>, ...reponses: [string, string, unknown][]): Promise<void> {
    for (const [methode, url, corps] of reponses) {
      await new Promise((resolution) => setTimeout(resolution, 0));
      serveur.expectOne((requete) => requete.method === methode && requete.url === url).flush(corps as object);
    }
    await attente;
  }

  it('amorce, puis confirme : le secret disparaît, les codes de secours sont remis une fois', async () => {
    await repondre(service.amorcer(), ['POST', adresse, { secret: 'ABCDEFGH', adresseOtpauth: 'otpauth://x' }]);
    expect(service.amorce()?.secret).toBe('ABCDEFGH');

    await repondre(service.confirmer(' 123456 '), ['POST', `${adresse}/confirmation`, ['A-1', 'B-2']],
      ['GET', adresse, actif]);
    expect(service.amorce()).toBeNull();
    expect(service.codesDeSecours()).toEqual(['A-1', 'B-2']);
    expect(service.etat()?.actif).toBeTrue();
    service.oublierLesCodes();
    expect(service.codesDeSecours()).toBeNull();
  });

  it('un code refusé est dit, sans perdre l’amorce', async () => {
    const confirmation = service.confirmer('000000');
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(`${adresse}/confirmation`).flush({}, { status: 422, statusText: 'Refus' });
    await confirmation;
    expect(service.echec()).toContain('ne correspond pas');
    expect(service.enCours()).toBeFalse();
  });

  it('une autre erreur que le refus du code ne se fait pas passer pour un code faux', async () => {
    const confirmation = service.confirmer('123456');
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(`${adresse}/confirmation`).flush({}, { status: 403, statusText: 'Refus' });
    await confirmation;
    expect(service.echec()).not.toContain('ne correspond pas');
    expect(service.echec()).toBeTruthy();
  });

  it('renouvelle les codes de secours, et retire le facteur', async () => {
    await repondre(service.renouvelerLesCodesDeSecours(), ['POST', `${adresse}/codes-de-secours`, ['C-3']],
      ['GET', adresse, actif]);
    expect(service.codesDeSecours()).toEqual(['C-3']);

    await repondre(service.retirer(), ['DELETE', adresse, null],
      ['GET', adresse, { configure: false, actif: false, codesDeSecoursRestants: 0 }]);
    expect(service.etat()?.actif).toBeFalse();
    expect(service.codesDeSecours()).toBeNull();
  });

  it('un retrait refusé (facteur imposé) donne le message générique', async () => {
    const retrait = service.retirer();
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(adresse).flush({}, { status: 403, statusText: 'Refus' });
    await retrait;
    expect(service.echec()).toContain('n’a pas abouti');
  });

  it('l’écran groupe la clé par quatre et confirme le code saisi', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ imports: [SecondFacteur], providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SecondFacteur);
    fixture.detectChanges();
    serveur.expectOne(adresse).flush({ configure: false, actif: false, codesDeSecoursRestants: 0 });
    const ecran = fixture.componentInstance as unknown as {
      groupe(secret: string): string;
      changerLeCode(evenement: Event): void;
      confirmer(evenement: Event): Promise<void>;
      code(): string;
    };
    expect(ecran.groupe('ABCDEFGHIJ')).toBe('ABCD EFGH IJ');
    expect(ecran.groupe('')).toBe('');
    ecran.changerLeCode({ target: { value: '654321' } } as unknown as Event);
    const evenement = new Event('submit');
    const confirmation = ecran.confirmer(evenement);
    await new Promise((resolution) => setTimeout(resolution, 0));
    const requete = serveur.expectOne(`${adresse}/confirmation`);
    expect(requete.request.body).toEqual({ code: '654321' });
    requete.flush({}, { status: 422, statusText: 'Refus' });
    await confirmation;
    expect(ecran.code()).toBe('');
  });

  it('le code QR affiché se relit exactement en l’adresse d’enrôlement, et la clé reste lisible à côté', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ imports: [SecondFacteur], providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SecondFacteur);
    fixture.detectChanges();
    serveur.expectOne(adresse).flush({ configure: false, actif: false, codesDeSecoursRestants: 0 });
    await fixture.whenStable();
    fixture.detectChanges();
    const amorce = {
      secret: 'JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP',
      adresseOtpauth: 'otpauth://totp/VINA+T%C3%89L%C3%89SOIN:exploitation?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP'
        + '&issuer=VINA+T%C3%89L%C3%89SOIN&period=30&digits=6',
    };
    const amorcage = TestBed.inject(ServiceSecondFacteur).amorcer();
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((requete) => requete.method === 'POST' && requete.url === adresse).flush(amorce);
    await amorcage;
    let image: HTMLImageElement | null = null;
    for (let essai = 0; essai < 100 && !image?.src; essai++) {
      await new Promise((resolution) => setTimeout(resolution, 10));
      fixture.detectChanges();
      image = (fixture.nativeElement as HTMLElement).querySelector<HTMLImageElement>('img.code-qr');
    }

    expect(image!.alt).toContain('La même clé figure en texte');
    await image!.decode();
    const toile = document.createElement('canvas');
    toile.width = image!.naturalWidth;
    toile.height = image!.naturalHeight;
    const contexte = toile.getContext('2d')!;
    contexte.drawImage(image!, 0, 0);
    const pixels = contexte.getImageData(0, 0, toile.width, toile.height);
    expect(jsQR(pixels.data, toile.width, toile.height)?.data).toBe(amorce.adresseOtpauth);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('JBSW Y3DP EHPK 3PXP');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('« Autre compte »');
  });
});
