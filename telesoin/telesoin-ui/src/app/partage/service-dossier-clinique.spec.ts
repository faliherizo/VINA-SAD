import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import { Page } from './modeles-pagination';
import { ServiceDossierClinique, VueFiche, VueNote, VueRemise } from './service-dossier-clinique';

/**
 * Notes d'intervention et contenu éducatif d'un usager.
 *
 * <p>Ce qui compte d'abord (FONC-T06) : sans le module du contenu éducatif, ni les fiches remises
 * ni la bibliothèque ne sont demandées — l'API les refuserait —, et rien d'une lecture précédente
 * ne subsiste. Ensuite, la règle du domaine : une note ne se modifie pas, elle se rectifie.
 */
describe('Dossier clinique d’un usager', () => {
  let service: ServiceDossierClinique;
  let http: HttpTestingController;
  let notifications: Notifications;

  const USAGER = 'u-1';
  const notes = urlApi(`/api/interventions/usagers/${USAGER}`);
  const remises = urlApi(`/api/education/usagers/${USAGER}/remises`);
  const bibliotheque = urlApi('/api/education/fiches');

  const note: VueNote = {
    identifiant: 'n-1', type: 'APPEL', libelleType: 'Appel', resume: 'Appel de suivi', dureeMinutes: 15,
    alerteLiee: null, noteRectifiee: null, motifRectification: null, auteur: 'inf.tremblay',
    realiseeA: '2026-11-17T14:00:00Z', consigneeA: '2026-11-17T14:05:00Z',
    tardive: false, delaiDeConsignationMinutes: 5, motifDeCorrectionExige: true, addenda: [],
  };
  const remise: VueRemise = {
    identifiant: 'r-1', codeFiche: 'MPOC', numeroVersion: 2, titre: 'Vivre avec la MPOC', resume: null,
    contenu: 'Texte', remiseA: '2026-11-10T10:00:00Z', lueA: null,
  };
  const fiche: VueFiche = {
    code: 'MPOC', numeroVersion: 2, titre: 'Vivre avec la MPOC', resume: null, contenu: 'Texte',
    langue: 'fr', publieeA: '2026-11-01T10:00:00Z', publieePar: 'pil.gagnon',
  };

  function page<T>(elements: readonly T[], numeroPage = 0, total = elements.length): Page<T> {
    return { elements, numeroPage, taillePage: 25, total };
  }

  function lire(url: string): TestRequest {
    return http.expectOne((requete) => requete.url === url && requete.method === 'GET');
  }

  async function laisserFiler(): Promise<void> {
    for (let i = 0; i < 4; i++) {
      await Promise.resolve();
    }
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ServiceDossierClinique, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceDossierClinique);
    http = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => http.verify());

  async function chargerProfessionnel(): Promise<void> {
    const attente = service.charger(USAGER, true, true);
    lire(notes).flush(page([note], 0, 30));
    lire(remises).flush([remise]);
    lire(bibliotheque).flush(page([fiche]));
    await attente;
  }

  describe('module du contenu éducatif (FONC-T06)', () => {
    it('offert, en vue professionnelle : notes, fiches remises et bibliothèque', async () => {
      await chargerProfessionnel();

      expect(service.notes()).toEqual([note]);
      expect(service.remises()).toEqual([remise]);
      expect(service.bibliotheque()).toEqual([fiche]);
      expect(service.fichesNonLues()).toBe(1);
      expect(service.minutesCumulees()).toBe(15);
    });

    it('éteint, en vue professionnelle : les notes seules, aucun appel au contenu éducatif', async () => {
      await chargerProfessionnel();

      const attente = service.charger(USAGER, true, false);
      lire(notes).flush(page([note]));
      await attente;

      http.expectNone(remises);
      http.expectNone((requete) => requete.url === bibliotheque);
      expect(service.remises()).toEqual([]);
      expect(service.bibliotheque()).toEqual([]);
      expect(service.fichesNonLues()).toBe(0);
    });

    it('offert, dans l’espace de l’usager : ses fiches seulement, ni notes ni bibliothèque', async () => {
      const attente = service.charger(USAGER, false, true);
      lire(remises).flush([remise]);
      await attente;

      http.expectNone((requete) => requete.url === notes);
      http.expectNone((requete) => requete.url === bibliotheque);
      expect(service.remises()).toEqual([remise]);
    });

    it('éteint, dans l’espace de l’usager : aucun appel du tout', async () => {
      await service.charger(USAGER, false, false);

      http.expectNone(() => true);
      expect(service.remises()).toEqual([]);
    });
  });

  it('une lecture refusée laisse des listes vides, sans lever', async () => {
    const attente = service.charger(USAGER, true, true);
    lire(notes).flush(null, { status: 403, statusText: 'Refusé' });
    lire(remises).flush(null, { status: 404, statusText: 'Introuvable' });
    lire(bibliotheque).flush(null, { status: 404, statusText: 'Introuvable' });
    await attente;

    expect(service.notes()).toEqual([]);
    expect(service.remises()).toEqual([]);
    expect(service.bibliotheque()).toEqual([]);
    expect(service.enChargement()).toBeFalse();
  });

  it('charge la page suivante tant qu’il en reste, et l’ajoute aux précédentes', async () => {
    await chargerProfessionnel();
    expect(service.resteACharger()).toBeTrue();

    const suite = service.chargerLaSuite();
    const requete = lire(notes);
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([{ ...note, identifiant: 'n-2' }], 1, 30));
    await suite;

    expect(service.nombreCharges()).toBe(2);
    expect(service.total()).toBe(30);
    expect(service.resteACharger()).toBeFalse();
    await service.chargerLaSuite();
    http.expectNone((r) => r.url === notes);
  });

  it('relit les notes depuis la première page après une inscription (ADR-0057)', async () => {
    await chargerProfessionnel();

    const relecture = service.rechargerLesNotes();
    lire(notes).flush(page([note]));
    await relecture;

    expect(service.notes().map((lue) => lue.identifiant)).toEqual([note.identifiant]);
  });

  it('rectifie une note sans la modifier, motif transmis, et un refus le dit à l’appelant', async () => {
    await chargerProfessionnel();
    const adresse = urlApi('/api/interventions/n-1/rectification');

    const acceptee = service.rectifier('n-1', 'Texte corrigé', 'Erreur de saisie');
    const envoi = http.expectOne(adresse);
    expect(envoi.request.body).toEqual({ resume: 'Texte corrigé', motif: 'Erreur de saisie' });
    envoi.flush({});
    await laisserFiler();
    lire(notes).flush(page([note]));
    expect(await acceptee).toBeTrue();

    const refusee = service.rectifier('n-1', 'Texte corrigé', 'Erreur de saisie');
    http.expectOne(adresse).flush(null, { status: 409, statusText: 'Conflit' });
    expect(await refusee).toBeFalse();
  });

  it('rectifie sans motif quand la règle du type le permet : le motif part nul (Devis 4.7)', async () => {
    await chargerProfessionnel();

    const acceptee = service.rectifier('n-1', 'Texte corrigé', '');
    const envoi = http.expectOne(urlApi('/api/interventions/n-1/rectification'));
    expect(envoi.request.body).toEqual({ resume: 'Texte corrigé', motif: null });
    envoi.flush({});
    await laisserFiler();
    lire(notes).flush(page([note]));
    expect(await acceptee).toBeTrue();
  });

  it('ajoute un addenda, confirme et relit les notes (Devis 4.6)', async () => {
    await chargerProfessionnel();
    spyOn(notifications, 'succes');

    const ajoute = service.completer('n-1', 'Résultat reçu');
    const envoi = http.expectOne(urlApi('/api/interventions/n-1/addenda'));
    expect(envoi.request.body).toEqual({ texte: 'Résultat reçu' });
    envoi.flush({});
    await laisserFiler();
    lire(notes).flush(page([note]));

    expect(await ajoute).toBeTrue();
    expect(notifications.succes).toHaveBeenCalledWith('Addenda consigné. La note d’origine demeure inchangée.');
  });

  it('après un addenda, relit chaque page déjà chargée : la note complétée reste à l’écran (Devis 4.6)', async () => {
    await chargerProfessionnel();
    const suite = service.chargerLaSuite();
    lire(notes).flush(page([{ ...note, identifiant: 'n-ancienne' }], 1, 30));
    await suite;
    expect(service.notes().map((lue) => lue.identifiant)).toEqual([note.identifiant, 'n-ancienne']);

    const ajoute = service.completer('n-ancienne', 'Résultat reçu');
    http.expectOne(urlApi('/api/interventions/n-ancienne/addenda')).flush({});
    await laisserFiler();
    const premiere = lire(notes);
    expect(premiere.request.params.get('page')).toBe('0');
    premiere.flush(page([note], 0, 30));
    await laisserFiler();
    const seconde = lire(notes);
    expect(seconde.request.params.get('page')).toBe('1');
    seconde.flush(page([{ ...note, identifiant: 'n-ancienne' }], 1, 30));

    expect(await ajoute).toBeTrue();
    expect(service.notes().map((lue) => lue.identifiant)).toEqual([note.identifiant, 'n-ancienne']);
  });

  it('lit les types permis; un refus rend une liste vide (Devis 4.1)', async () => {
    const types = service.typesPermis();
    lire(urlApi('/api/interventions/types-permis')).flush([
      { identifiant: 't-1', code: 'APPEL', libelle: 'Appel', motifDeCorrectionExige: true },
    ]);
    expect((await types).map((type) => type.code)).toEqual(['APPEL']);

    const refuses = service.typesPermis();
    lire(urlApi('/api/interventions/types-permis')).flush(null, { status: 403, statusText: 'Refusé' });
    expect(await refuses).toEqual([]);
  });

  it('sans usager chargé, ni relecture ni remise ne partent', async () => {
    await service.rechargerLesNotes();
    expect(await service.remettreUneFiche('MPOC')).toBeFalse();
    http.expectNone(() => true);
  });

  it('remet une fiche, confirme et relit les remises; un refus rend faux', async () => {
    await chargerProfessionnel();
    spyOn(notifications, 'succes');

    const remiseFaite = service.remettreUneFiche('MPOC');
    const envoi = http.expectOne((r) => r.url === remises && r.method === 'POST');
    expect(envoi.request.body).toEqual({ codeFiche: 'MPOC' });
    envoi.flush({});
    await laisserFiler();
    lire(remises).flush([remise]);
    expect(await remiseFaite).toBeTrue();

    const refusee = service.remettreUneFiche('MPOC');
    http.expectOne((r) => r.url === remises && r.method === 'POST')
      .flush(null, { status: 404, statusText: 'Introuvable' });
    expect(await refusee).toBeFalse();
  });

  it('marque une fiche lue et relit les remises; un refus ne lève pas', async () => {
    await chargerProfessionnel();
    const adresse = urlApi('/api/education/remises/r-1/lecture');

    const lue = service.marquerLue('r-1');
    http.expectOne(adresse).flush({});
    await laisserFiler();
    lire(remises).flush([{ ...remise, lueA: '2026-11-17T09:00:00Z' }]);
    await lue;
    expect(service.fichesNonLues()).toBe(0);

    const refusee = service.marquerLue('r-1');
    http.expectOne(adresse).flush(null, { status: 404, statusText: 'Introuvable' });
    await expectAsync(refusee).toBeResolved();
  });
});
