import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { LecturesDesMessages } from '../../noyau/lectures-des-messages';
import { Notifications } from '../../noyau/notifications';
import { CANAL_DES_COMPTEURS } from '../../noyau/signal-des-compteurs';
import { ServiceMessagerie } from './service-messagerie';

/** Relevé périodique des messages : on n'annonce que ce qui vient d'arriver, et un échec de fond reste muet. */
describe('ServiceMessagerie', () => {
  let http: HttpTestingController;
  let service: ServiceMessagerie;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceMessagerie);
  });

  afterEach(() => http.verify());

  const ADRESSE = urlApi('/api/communication/mes-conversations');
  const fil = (nomAffichage: string, messagesNonLus: number) =>
    ({ usager: nomAffichage, nomAffichage, messagesNonLus, dernierMessageA: '2026-11-20T10:00:00Z' });
  const resume = (...fils: ReturnType<typeof fil>[]) => ({
    messagesNonLus: fils.reduce((somme, f) => somme + f.messagesNonLus, 0),
    conversationsAvecDuNonLu: fils.filter((f) => f.messagesNonLus > 0).length,
    conversations: fils,
  });

  async function relever(...fils: ReturnType<typeof fil>[]): Promise<void> {
    const fin = service.rafraichir();
    http.expectOne(ADRESSE).flush(resume(...fils));
    await fin;
  }

  it('part de zéro, puis expose le relevé; le relevé ne compte pas comme activité', async () => {
    expect([service.messagesNonLus(), service.conversationsAvecDuNonLu(), service.conversations().length])
      .toEqual([0, 0, 0]);
    const fin = service.rafraichir();
    expect(service.enChargement()).toBeTrue();
    const requete = http.expectOne(ADRESSE);
    expect(requete.request.headers.keys().length).withContext('en-tête d’arrière-plan').toBeGreaterThan(0);
    requete.flush(resume(fil('Louise', 2), fil('Paul', 0)));
    await fin;
    expect(service.messagesNonLus()).toBe(2);
    expect(service.conversationsAvecDuNonLu()).toBe(1);
    expect(service.conversations().length).toBe(2);
    expect(service.enChargement()).toBeFalse();
  });

  it('n’annonce rien au premier relevé ni quand le compte baisse, puis nomme la personne d’un seul fil', async () => {
    const avis = spyOn(TestBed.inject(Notifications), 'information');
    await relever(fil('Louise', 4));
    await relever(fil('Louise', 1));
    expect(avis).not.toHaveBeenCalled();

    await relever(fil('Louise', 2));
    expect(avis).toHaveBeenCalledOnceWith('Nouveau message', 'De Louise.',
      { chemin: '/messagerie', libelle: 'Aller le lire' });
  });

  it('compte les fils quand plusieurs ont bougé', async () => {
    const avis = spyOn(TestBed.inject(Notifications), 'information');
    await relever(fil('Louise', 0));
    await relever(fil('Louise', 2), fil('Paul', 1));
    expect(avis).toHaveBeenCalledOnceWith('3 nouveaux messages', 'Dans 2 conversations.', jasmine.anything());
  });

  it('une lecture consignée ailleurs fait relever le compte aussitôt, sans attendre la minute', async () => {
    await relever(fil('Louise', 2));
    TestBed.flushEffects();
    http.expectNone(ADRESSE);

    TestBed.inject(LecturesDesMessages).signaler();
    TestBed.flushEffects();
    http.expectOne(ADRESSE).flush(resume(fil('Louise', 0)));
    await tic();
    expect(service.messagesNonLus()).toBe(0);
  });

  it('une lecture dans un autre onglet fait relever le compte, si le relevé tourne (US-632)', async () => {
    const autre = new BroadcastChannel(CANAL_DES_COMPTEURS);
    try {
      autre.postMessage('relire');
      await new Promise((resolve) => setTimeout(resolve, 50));
      TestBed.flushEffects();
      http.expectNone(ADRESSE);

      service.demarrer();
      http.expectOne(ADRESSE).flush(resume(fil('Louise', 2)));
      await tic();
      autre.postMessage('relire');
      await new Promise((resolve) => setTimeout(resolve, 50));
      TestBed.flushEffects();
      http.expectOne(ADRESSE).flush(resume(fil('Louise', 0)));
      await tic();
      expect(service.messagesNonLus()).toBe(0);
    } finally {
      autre.close();
      service.arreter();
    }
  });

  it('un échec reste silencieux et garde le dernier relevé', async () => {
    const erreur = spyOn(TestBed.inject(Notifications), 'erreur');
    await relever(fil('Louise', 2));
    const fin = service.rafraichir();
    http.expectOne(ADRESSE).flush(null, { status: 403, statusText: 'Refusé' });
    await fin;
    expect(service.messagesNonLus()).toBe(2);
    expect(erreur).not.toHaveBeenCalled();
    expect(service.enChargement()).toBeFalse();
  });

  describe('la minuterie', () => {
    beforeEach(() => jasmine.clock().install());
    afterEach(() => jasmine.clock().uninstall());

    it('relève toutes les minutes, sans doubler au second démarrage', () => {
      service.demarrer();
      service.demarrer();
      expect(http.match(ADRESSE).length).withContext('un relevé par demande').toBe(2);
      jasmine.clock().tick(60_000);
      expect(http.match(ADRESSE).length).withContext('une seule minuterie').toBe(1);
      service.arreter();
      jasmine.clock().tick(180_000);
      http.expectNone(ADRESSE);
    });
  });

  it('arrêter oublie le compte : la personne suivante n’hérite d’aucun message ni d’aucune annonce', async () => {
    const avis = spyOn(TestBed.inject(Notifications), 'information');
    await relever(fil('Louise', 1));
    service.arreter();
    expect(service.messagesNonLus()).toBe(0);
    await relever(fil('Paul', 5));
    expect(avis).not.toHaveBeenCalled();
  });
});
