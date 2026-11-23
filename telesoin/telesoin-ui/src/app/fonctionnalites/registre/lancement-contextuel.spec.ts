import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { LancementContextuel } from './lancement-contextuel';

/** Appel contextuel depuis le DCI (critère 19.10, ADR-0066). */
describe('Lancement contextuel', () => {
  let http: HttpTestingController;

  async function lancer(nam: string | null, reponse: (r: ReturnType<HttpTestingController['expectOne']>) => void) {
    TestBed.configureTestingModule({
      imports: [LancementContextuel],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(nam === null ? {} : { nam }) } } }],
    });
    http = TestBed.inject(HttpTestingController);
    const navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const fixture = TestBed.createComponent(LancementContextuel);
    fixture.detectChanges();
    if (nam) {
      const requete = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/contexte'));
      expect(requete.request.params.get('nam')).toBe(nam.trim());
      reponse(requete);
    }
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    http.verify();
    return { texte: (fixture.nativeElement as HTMLElement).textContent ?? '', navigation };
  }

  it('conduit au dossier désigné par le NAM', async () => {
    const { navigation } = await lancer(' TREL48531216 ', (r) => r.flush({ identifiant: 'u-1' }));
    expect(navigation).toHaveBeenCalledWith(['/usagers', 'u-1']);
  });

  it('dit pourquoi le dossier ne s’ouvre pas, et offre le registre', async () => {
    expect((await lancer(null, () => undefined)).texte).toContain('aucun NAM');
    TestBed.resetTestingModule();
    expect((await lancer('X', (r) => r.flush({}, { status: 404, statusText: 'Introuvable' }))).texte)
      .toContain('Aucun dossier');
    TestBed.resetTestingModule();
    expect((await lancer('X', (r) => r.flush({}, { status: 403, statusText: 'Interdit' }))).texte).toContain('droits');
    TestBed.resetTestingModule();
    const { texte } = await lancer('X', (r) => r.flush({}, { status: 500, statusText: 'Erreur' }));
    expect(texte).toContain('réessayez');
    expect(texte).toContain('Chercher l’usager au registre');
  });
});
