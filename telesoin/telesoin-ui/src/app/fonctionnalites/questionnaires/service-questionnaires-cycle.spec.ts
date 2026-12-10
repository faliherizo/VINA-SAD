import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServiceQuestionnaires, VueBrouillon, VueProvenance } from './service-questionnaires';

/**
 * Cycle d'un questionnaire (lot G) : brouillon, enregistrement, publication, provenance et liste
 * paginée.
 *
 * <p>Deux décisions sont gardées ici. Un refus du serveur laisse le brouillon local intact et ne
 * confirme rien — le pilote corrige sans ressaisir. Et la provenance déclarée se relit après chaque
 * geste, parce que c'est elle qui décide si un instrument sous licence est publiable.
 */
describe('Service des questionnaires — brouillon, publication et provenance', () => {
  let service: ServiceQuestionnaires;
  let http: HttpTestingController;
  let succes: jasmine.Spy;

  const liste = urlApi('/api/questionnaires');
  const brouillon = (code: string): VueBrouillon => ({
    code,
    titre: `Titre ${code}`,
    modifiePar: null,
    modifieA: null,
    questions: [],
    destination: 'USAGER',
  });
  const provenance = (code: string, publiable: boolean): VueProvenance => ({
    code,
    licence: 'SOUS_LICENCE',
    libelleLicence: 'Sous licence',
    source: 'Éditeur',
    reference: 'ISBN',
    droitDUsageConfirme: publiable,
    confirmePar: null,
    confirmeA: null,
    publiable,
  });

  async function laisserPasser(): Promise<void> {
    for (let tour = 0; tour < 5; tour++) {
      await Promise.resolve();
    }
  }

  function repondreALaListe(numeroPage: number, elements: VueBrouillon[], total: number): void {
    const lecture = http.expectOne((r) => r.url === liste && r.method === 'GET');
    expect(lecture.request.params.get('page')).toBe(String(numeroPage));
    expect(lecture.request.params.get('taille')).toBe('10');
    lecture.flush({ elements, numeroPage, taillePage: 10, total });
  }

  async function rouvrir(code: string, versions: object[] = []): Promise<void> {
    await laisserPasser();
    repondreALaListe(0, [brouillon(code)], 1);
    await laisserPasser();
    http.expectOne(urlApi(`/api/questionnaires/${code}`)).flush(brouillon(code));
    http.expectOne(urlApi(`/api/questionnaires/${code}/versions`)).flush(versions);
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceQuestionnaires);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  describe('liste paginée', () => {
    it('lit par pages de dix, chacune remplaçant la précédente, et ne relit pas la page montrée', async () => {
      const premiere = Array.from({ length: 10 }, (_, i) => brouillon(`Q${i}`));
      const lecture = service.rafraichir();
      repondreALaListe(0, premiere, 11);
      http.expectOne(urlApi('/api/questionnaires/types-de-question')).flush('panne', { status: 500, statusText: 'x' });
      http.expectOne(urlApi('/api/questionnaires/series')).flush('panne', { status: 500, statusText: 'x' });
      http.expectOne(urlApi('/api/questionnaires/provenances')).flush('panne', { status: 500, statusText: 'x' });
      http.expectOne(urlApi('/api/questionnaires/referentiels')).flush([]);
      await lecture;
      expect(service.total()).toBe(11);
      expect(service.pages.nombreDePages()).toBe(2);
      // Types et séries indisponibles se lisent comme vides : l'éditeur reste utilisable.
      expect(service.types()).toEqual([]);
      expect(service.series()).toEqual([]);
      expect(service.provenances()).toEqual([]);

      service.pages.allerA(1);
      expect(service.enChargement()).toBeTrue();
      repondreALaListe(1, [brouillon('Q10')], 11);
      await laisserPasser();
      expect(service.enChargement()).toBeFalse();
      expect(service.elements().map((b) => b.code)).toEqual(['Q10']);

      service.pages.allerA(1);
      http.expectNone(liste);
    });

    it('une page illisible garde ce qui était chargé et lève l’indicateur de chargement', async () => {
      const lecture = service.rafraichir();
      http.expectOne((r) => r.url === liste).flush('panne', { status: 503, statusText: 'x' });
      http.expectOne(urlApi('/api/questionnaires/types-de-question')).flush([{ code: 'TEXTE', libelle: 'Texte', exigeDesChoix: false }]);
      http.expectOne(urlApi('/api/questionnaires/series')).flush([]);
      http.expectOne(urlApi('/api/questionnaires/provenances')).flush([]);
      http.expectOne(urlApi('/api/questionnaires/referentiels')).flush([]);
      await lecture;
      expect(service.elements()).toEqual([]);
      expect(service.enChargement()).toBeFalse();
      expect(service.types().map((t) => t.code)).toEqual(['TEXTE']);
    });
  });

  describe('brouillon', () => {
    it('crée le brouillon puis l’ouvre sous son code normalisé', async () => {
      const cree = service.creer(' eval ', 'Évaluation');
      const envoi = http.expectOne((r) => r.url === liste && r.method === 'POST');
      expect(envoi.request.body).toEqual({ code: ' eval ', titre: 'Évaluation' });
      envoi.flush(null);
      await rouvrir('EVAL', [{ numeroVersion: 1 }]);
      expect(await cree).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Brouillon de questionnaire créé.');
      expect(service.brouillon()?.code).toBe('EVAL');
      expect(service.versions().length).toBe(1);

      service.fermer();
      expect(service.brouillon()).toBeNull();
      expect(service.versions()).toEqual([]);
    });

    it('enregistre titre et questions, puis relit le brouillon', async () => {
      const questions = [
        { code: 'DOULEUR', libelle: 'Douleur', aide: null, type: 'ECHELLE' as const, choix: [], obligatoire: true, condition: null },
      ];
      const enregistre = service.enregistrer('EVAL', 'Évaluation', questions);
      const envoi = http.expectOne(urlApi('/api/questionnaires/EVAL'));
      expect(envoi.request.method).toBe('PUT');
      expect(envoi.request.body).toEqual({ titre: 'Évaluation', questions });
      envoi.flush(null);
      await rouvrir('EVAL');
      expect(await enregistre).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Questionnaire enregistré.');
    });

    it('publie une version, en rappelant que les réponses passées restent sur la leur', async () => {
      const publie = service.publier('EVAL');
      const envoi = http.expectOne(urlApi('/api/questionnaires/EVAL/publication'));
      expect(envoi.request.method).toBe('POST');
      envoi.flush(null);
      await rouvrir('EVAL', [{ numeroVersion: 2 }]);
      expect(await publie).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Version publiée. Les réponses déjà recueillies restent sur leur version.');
    });

    it('insère une série clinique à la suite, puis relit le brouillon', async () => {
      const insere = service.insererUneSerie('EVAL', 'phq 9');
      http.expectOne(urlApi('/api/questionnaires/EVAL/series/phq%209')).flush(null);
      await rouvrir('EVAL');
      expect(await insere).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Série insérée dans le brouillon.');
    });

    it('un refus du serveur ne confirme rien et ne rouvre pas le brouillon', async () => {
      const gestes: Array<[Promise<boolean>, string]> = [
        [service.creer('EVAL', 'x'), liste],
        [service.enregistrer('EVAL', 'x', []), urlApi('/api/questionnaires/EVAL')],
        [service.publier('EVAL'), urlApi('/api/questionnaires/EVAL/publication')],
        [service.insererUneSerie('EVAL', 'PHQ9'), urlApi('/api/questionnaires/EVAL/series/PHQ9')],
        [service.destiner('EVAL', 'USAGER'), urlApi('/api/questionnaires/EVAL/destination')],
      ];
      for (const [, adresse] of gestes) {
        http.expectOne((r) => r.url === adresse && r.method !== 'GET').flush('refus', { status: 422, statusText: 'x' });
      }
      for (const [geste] of gestes) {
        expect(await geste).toBeFalse();
      }
      expect(succes).not.toHaveBeenCalled();
      expect(service.brouillon()).toBeNull();
    });

    it('abandonne un brouillon jamais publié, relit la liste et ferme l’éditeur (US-608)', async () => {
      const ouvert = service.ouvrir('ESSAI');
      http.expectOne(urlApi('/api/questionnaires/ESSAI')).flush(brouillon('ESSAI'));
      http.expectOne(urlApi('/api/questionnaires/ESSAI/versions')).flush([]);
      await ouvert;

      const abandonne = service.abandonner('ESSAI');
      const envoi = http.expectOne(urlApi('/api/questionnaires/ESSAI'));
      expect(envoi.request.method).toBe('DELETE');
      envoi.flush(null);
      await laisserPasser();
      repondreALaListe(0, [], 0);
      expect(await abandonne).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Brouillon abandonné.');
      expect(service.brouillon()).toBeNull();
    });

    it('un abandon refusé (questionnaire déjà publié) laisse le brouillon ouvert', async () => {
      const ouvert = service.ouvrir('EVAL');
      http.expectOne(urlApi('/api/questionnaires/EVAL')).flush(brouillon('EVAL'));
      http.expectOne(urlApi('/api/questionnaires/EVAL/versions')).flush([{ numeroVersion: 1 }]);
      await ouvert;

      const abandonne = service.abandonner('EVAL');
      http.expectOne((r) => r.method === 'DELETE').flush('refus', { status: 422, statusText: 'x' });
      expect(await abandonne).toBeFalse();
      expect(succes).not.toHaveBeenCalled();
      expect(service.brouillon()?.code).toBe('EVAL');
    });

    it('un brouillon introuvable ferme l’éditeur plutôt que d’afficher le précédent', async () => {
      const ouvert = service.ouvrir('EVAL');
      http.expectOne(urlApi('/api/questionnaires/EVAL')).flush(brouillon('EVAL'));
      http.expectOne(urlApi('/api/questionnaires/EVAL/versions')).flush([{ numeroVersion: 1 }]);
      await ouvert;
      expect(service.brouillon()?.code).toBe('EVAL');

      const absent = service.ouvrir('DISPARU');
      http.expectOne(urlApi('/api/questionnaires/DISPARU')).flush('absent', { status: 404, statusText: 'x' });
      http.expectOne(urlApi('/api/questionnaires/DISPARU/versions')).flush([]);
      await absent;
      expect(service.brouillon()).toBeNull();
      expect(service.versions()).toEqual([]);
    });
  });

  describe('provenance', () => {
    const adresse = urlApi('/api/questionnaires/PHQ9/provenance');
    const droit = urlApi('/api/questionnaires/PHQ9/provenance/droit-d-usage');

    async function relireLesProvenances(lues: VueProvenance[]): Promise<void> {
      await laisserPasser();
      http.expectOne(urlApi('/api/questionnaires/provenances')).flush(lues);
    }

    it('déclare la provenance, puis relit la liste qui dit si l’instrument est publiable', async () => {
      const declare = service.declarerLaProvenance('PHQ9', 'SOUS_LICENCE', 'Éditeur', null);
      const envoi = http.expectOne(adresse);
      expect(envoi.request.method).toBe('PUT');
      expect(envoi.request.body).toEqual({ licence: 'SOUS_LICENCE', source: 'Éditeur', reference: null });
      envoi.flush(null);
      await relireLesProvenances([provenance('PHQ9', false)]);
      expect(await declare).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Provenance enregistrée.');
      expect(service.provenanceDe('PHQ9')?.publiable).toBeFalse();
      expect(service.provenanceDe('AUTRE')).toBeNull();
    });

    it('confirmer puis retirer le droit d’usage rend l’instrument publiable, puis non', async () => {
      const confirme = service.confirmerLeDroitDUsage('PHQ9');
      const confirmation = http.expectOne(droit);
      expect(confirmation.request.method).toBe('POST');
      confirmation.flush(null);
      await relireLesProvenances([provenance('PHQ9', true)]);
      expect(await confirme).toBeTrue();
      expect(service.provenanceDe('PHQ9')?.publiable).toBeTrue();

      const retire = service.retirerLeDroitDUsage('PHQ9');
      const retrait = http.expectOne(droit);
      expect(retrait.request.method).toBe('DELETE');
      retrait.flush(null);
      await relireLesProvenances([provenance('PHQ9', false)]);
      expect(await retire).toBeTrue();
      expect(succes).toHaveBeenCalledWith('Droit d’usage retiré : l’instrument n’est plus publiable.');
      expect(service.provenanceDe('PHQ9')?.publiable).toBeFalse();
    });

    it('un refus laisse la liste des provenances telle qu’elle était', async () => {
      const declare = service.declarerLaProvenance('PHQ9', 'LIBRE', null, null);
      http.expectOne(adresse).flush(null);
      await relireLesProvenances([provenance('PHQ9', true)]);
      await declare;
      succes.calls.reset();

      const retire = service.retirerLeDroitDUsage('PHQ9');
      http.expectOne(droit).flush('refus', { status: 403, statusText: 'x' });
      expect(await retire).toBeFalse();
      expect(succes).not.toHaveBeenCalled();
      expect(service.provenanceDe('PHQ9')?.publiable).toBeTrue();
    });
  });
});
