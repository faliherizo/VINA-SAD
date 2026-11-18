import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { PhotoDeProfil } from './photo-de-profil';

/**
 * Photo de profil chargée par la voie authentifiée.
 *
 * <p>Ce que ces essais gardent : on n'interroge pas le serveur pour qui n'a pas de photo, une photo
 * absente se remplace par des initiales sans erreur, l'image porte un texte de remplacement, et
 * chaque adresse locale est libérée — à la destruction comme au changement de personne.
 */
describe('PhotoDeProfil', () => {
  let fixture: ComponentFixture<PhotoDeProfil>;
  let http: HttpTestingController;
  let creees: string[];
  let liberees: string[];

  const element = () => fixture.nativeElement as HTMLElement;
  const attendre = () => new Promise((resolution) => setTimeout(resolution, 0));

  function monter(entrees: Record<string, unknown>): void {
    fixture = TestBed.createComponent(PhotoDeProfil);
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    fixture.detectChanges();
  }

  async function servirLaPhoto(identifiant: string): Promise<void> {
    http.expectOne(urlApi(`/api/profils/${encodeURIComponent(identifiant)}/photo`)).flush(new Blob(['png']));
    await attendre();
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    creees = [];
    liberees = [];
    let rang = 0;
    spyOn(URL, 'createObjectURL').and.callFake(() => {
      const adresse = `blob:photo-${++rang}`;
      creees.push(adresse);
      return adresse;
    });
    spyOn(URL, 'revokeObjectURL').and.callFake((adresse: string) => liberees.push(adresse));
  });

  afterEach(() => http.verify());

  it("sans photo déposée, n'interroge pas le serveur et montre deux initiales masquées aux lecteurs d'écran", () => {
    monter({ identifiant: 'inf.tremblay', nomAffichage: 'louise marie-tremblay', classeSubstitut: 'pastille' });

    http.expectNone(() => true);
    const substitut = element().querySelector('span') as HTMLElement;
    expect(substitut.textContent?.trim()).toBe('LM');
    expect(substitut.getAttribute('aria-hidden')).toBe('true');
    expect(substitut.className).toBe('pastille');
    expect(element().querySelector('img')).toBeNull();
  });

  it('charge la photo par la voie authentifiée et la nomme par la personne', async () => {
    monter({ identifiant: 'inf tremblay', avecPhoto: true, nomAffichage: 'Louise Tremblay', classeImage: 'avatar' });
    await servirLaPhoto('inf tremblay');

    const image = element().querySelector('img') as HTMLImageElement;
    expect(image.getAttribute('src')).toBe('blob:photo-1');
    expect(image.alt).toBe('Photo de Louise Tremblay');
    expect(image.className).toBe('avatar');
  });

  it('sans nom connu, le texte de remplacement reste explicite', async () => {
    monter({ identifiant: 'u1', avecPhoto: true });
    await servirLaPhoto('u1');
    expect((element().querySelector('img') as HTMLImageElement).alt).toBe('Photo de profil');
  });

  it("une photo refusée ou absente laisse les initiales, sans erreur", async () => {
    monter({ identifiant: 'u1', avecPhoto: true, nomAffichage: 'Ada Lovelace' });
    http.expectOne(urlApi('/api/profils/u1/photo')).flush(new Blob(), { status: 404, statusText: 'Absente' });
    await attendre();
    fixture.detectChanges();

    expect(element().querySelector('img')).toBeNull();
    expect(element().textContent?.trim()).toBe('AL');
  });

  it("changer de personne libère l'adresse précédente avant de charger la suivante", async () => {
    monter({ identifiant: 'u1', avecPhoto: true });
    await servirLaPhoto('u1');

    fixture.componentRef.setInput('identifiant', 'u2');
    fixture.detectChanges();
    expect(liberees).toEqual(['blob:photo-1']);
    await servirLaPhoto('u2');
    expect((element().querySelector('img') as HTMLImageElement).getAttribute('src')).toBe('blob:photo-2');

    fixture.destroy();
    expect(liberees).toEqual(['blob:photo-1', 'blob:photo-2']);
  });

  it("une réponse arrivée après le changement de personne est libérée sans s'afficher", async () => {
    monter({ identifiant: 'u1', avecPhoto: true });
    const enRetard = http.expectOne(urlApi('/api/profils/u1/photo'));

    fixture.componentRef.setInput('avecPhoto', false);
    fixture.detectChanges();
    enRetard.flush(new Blob(['png']));
    await attendre();
    fixture.detectChanges();

    expect(creees).toEqual(['blob:photo-1']);
    expect(liberees).toEqual(['blob:photo-1']);
    expect(element().querySelector('img')).toBeNull();
  });
});
