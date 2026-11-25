import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { FORMATS, FormatExtraction, ServiceExtraction } from './service-extraction';

/** Extraction : le format choisit l'adresse et le nom du fichier; un refus ne remet aucun fichier. */
describe('ServiceExtraction', () => {
  let http: HttpTestingController;
  let service: ServiceExtraction;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceExtraction);
  });

  afterEach(() => http.verify());

  const DICTIONNAIRE = urlApi('/api/extraction/dictionnaire');

  it('lit le dictionnaire; un refus le vide', async () => {
    const fin = service.rafraichir();
    expect(service.enChargement()).toBeTrue();
    http.expectOne(DICTIONNAIRE).flush([{ nom: 'mesures', description: '', colonnes: [] }]);
    await fin;
    expect(service.dictionnaire().length).toBe(1);

    const refuse = service.rafraichir();
    http.expectOne(DICTIONNAIRE).flush(null, REFUS);
    await refuse;
    expect(service.dictionnaire()).toEqual([]);
    expect(service.enChargement()).toBeFalse();
  });

  describe('extraire', () => {
    let remis: { href: string; nom: string }[];
    let liberees: string[];

    beforeEach(() => {
      remis = [];
      liberees = [];
      spyOn(URL, 'createObjectURL').and.returnValue('blob:essai');
      spyOn(URL, 'revokeObjectURL').and.callFake((url) => liberees.push(url));
      spyOn(HTMLAnchorElement.prototype, 'click').and.callFake(function (this: HTMLAnchorElement) {
        remis.push({ href: this.href, nom: this.download });
      });
    });

    const requeteDuJeu = (suffixe: string) =>
      http.expectOne((requete) => requete.url === urlApi(`/api/extraction/jeu%20a${suffixe}`));

    for (const { code, suffixe } of FORMATS()) {
      it(`remet le fichier « ${suffixe} », puis libère son adresse`, async () => {
        const succes = spyOn(TestBed.inject(Notifications), 'succes');
        const fin = service.extraire('jeu a', '2026-01-01', '2026-02-01', code);
        expect(service.jeuEnCours()).toBe('jeu a');
        const requete = requeteDuJeu(suffixe);
        expect(requete.request.responseType).toBe('blob');
        expect(requete.request.params.get('debut')).toBe('2026-01-01T00:00:00.000Z');
        expect(requete.request.params.get('fin')).toBe('2026-02-01T00:00:00.000Z');
        requete.flush(new Blob(['x']));
        await fin;
        expect(remis).toEqual([{ href: 'blob:essai', nom: `jeu a-2026-01-01-2026-02-01${suffixe}` }]);
        expect(liberees).toEqual(['blob:essai']);
        expect(succes).toHaveBeenCalledTimes(1);
        expect(service.jeuEnCours()).toBeNull();
      });
    }

    it('sans format, ou format inconnu, remet un CSV', async () => {
      for (const format of [undefined, 'inconnu' as FormatExtraction]) {
        const fin = service.extraire('jeu a', '2026-01-01', '2026-02-01', format);
        requeteDuJeu('.csv').flush(new Blob(['x']));
        await fin;
      }
      expect(remis.length).toBe(2);
    });

    it('un refus ne remet rien et n’annonce aucun succès', async () => {
      const succes = spyOn(TestBed.inject(Notifications), 'succes');
      const fin = service.extraire('jeu a', '2026-01-01', '2026-02-01');
      requeteDuJeu('.csv').flush(new Blob(), REFUS);
      await fin;
      expect(remis).toEqual([]);
      expect(succes).not.toHaveBeenCalled();
      expect(service.jeuEnCours()).toBeNull();
    });
  });
});
