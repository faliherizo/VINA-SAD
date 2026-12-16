import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { LecturesDesMessages } from '../../noyau/lectures-des-messages';
import { Notifications } from '../../noyau/notifications';
import { CANAL_DES_COMPTEURS } from '../../noyau/signal-des-compteurs';
import { VueAppel } from '../../partage/service-appels';
import { SignalPersonnel, VoiePersonnelle } from '../../partage/voie-personnelle';
import { Conversation, ServiceMessagerie } from './service-messagerie';

/** Relevé périodique des messages : on n'annonce que ce qui vient d'arriver, et un échec de fond reste muet. */
describe('ServiceMessagerie', () => {
  let http: HttpTestingController;
  let service: ServiceMessagerie;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  const signaux = new Subject<SignalPersonnel>();
  const arrivees = signal(0);
  let voie: { signaux: typeof signaux; arrivees: typeof arrivees; demarrer: jasmine.Spy; arreter: jasmine.Spy };

  beforeEach(() => {
    arrivees.set(0);
    voie = { signaux, arrivees, demarrer: jasmine.createSpy('demarrer'), arreter: jasmine.createSpy('arreter') };
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: VoiePersonnelle, useValue: voie }],
    });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceMessagerie);
  });

  afterEach(() => http.verify());

  const ADRESSE = urlApi('/api/communication/mes-conversations');
  const fil = (nomAffichage: string, messagesNonLus: number): Conversation =>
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

  it('chez la personne suivie, nomme qui lui écrit, non son propre fil; à défaut du nom, celui du fil', async () => {
    spyOn(TestBed.inject(ContexteUtilisateur), 'possedeUnDes').and.callFake((...roles: Role[]) => roles.includes('ROLE_TS_USAGER'));
    const avis = spyOn(TestBed.inject(Notifications), 'information');
    await relever(fil('Tremblay, Louise', 0));
    await relever({ ...fil('Tremblay, Louise', 1), nomDernierAuteur: 'Julie Tremblay' });
    expect(avis).toHaveBeenCalledOnceWith('Nouveau message', 'De Julie Tremblay.', jasmine.anything());
    await relever(fil('Tremblay, Louise', 2));
    expect(avis.calls.mostRecent().args[1]).toBe('De Tremblay, Louise.');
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

  describe('la voie individuelle (US-633, ADR-0238)', () => {
    const APPEL: VueAppel = {
      identifiant: 'a1', usager: 'louise', nature: 'DEMANDE_DE_LUSAGER', libelleNature: 'Demande de l’usager',
      avecVideo: false, etat: 'OUVERT', libelleEtat: 'Ouvert', ouvertPar: 'louise', ouvertA: '2026-12-11T10:00:00Z',
      termineA: null, participants: ['louise'], dureeSecondes: null, alerteLiee: null, enregistre: false,
    };
    const connecter = (identifiant: string, role: Role) => TestBed.inject(ContexteUtilisateur).definir({
      identifiant, nomAffichage: identifiant, etablissement: 'SQ-CN', nomEtablissement: 'CISSS', roles: [role],
    });
    const appeler = (appel: Partial<VueAppel> = {}, nature: SignalPersonnel['nature'] = 'APPEL') =>
      signaux.next({ nature, usager: 'louise', appel: { ...APPEL, ...appel } });

    it('démarre et arrête la voie avec le relevé', () => {
      service.demarrer();
      http.expectOne(ADRESSE).flush(resume());
      expect(voie.demarrer).toHaveBeenCalled();
      service.arreter();
      expect(voie.arreter).toHaveBeenCalled();
    });

    it('un message signalé fait relever le compte aussitôt, si le relevé tourne', async () => {
      arrivees.set(1);
      TestBed.flushEffects();
      http.expectNone(ADRESSE);

      service.demarrer();
      http.expectOne(ADRESSE).flush(resume(fil('Louise', 0)));
      await tic();
      arrivees.set(2);
      TestBed.flushEffects();
      http.expectOne(ADRESSE).flush(resume(fil('Louise', 1)));
      await tic();
      expect(service.messagesNonLus()).toBe(1);
      service.arreter();
    });

    it('l’usager qui appelle son équipe s’annonce à l’infirmière, une seule fois, et conduit au dossier', () => {
      connecter('inf.roy', 'ROLE_TS_INTERVENANT');
      const avis = spyOn(TestBed.inject(Notifications), 'information');
      appeler();
      appeler();
      expect(avis).toHaveBeenCalledOnceWith('Un usager appelle son équipe', 'Demande de l’usager',
        { chemin: '/usagers/louise/notes-et-formulaires', libelle: 'Ouvrir le dossier pour répondre' });

      appeler({ identifiant: 'a2', avecVideo: true });
      expect(avis.calls.mostRecent().args[0]).toBe('Un usager appelle son équipe en vidéo');
    });

    it('ne s’annonce ni l’appel d’une collègue, ni un appel rejoint ou clos, ni un autre signal, ni chez l’usager', () => {
      connecter('inf.roy', 'ROLE_TS_INTERVENANT');
      const avis = spyOn(TestBed.inject(Notifications), 'information');
      appeler({ ouvertPar: 'inf.gagnon' });
      appeler({ participants: ['louise', 'inf.roy'] });
      appeler({ etat: 'EN_COURS' });
      appeler({}, 'MESSAGE');
      signaux.next({ nature: 'APPEL', usager: 'louise', appel: null });
      expect(avis).not.toHaveBeenCalled();

      connecter('louise', 'ROLE_TS_USAGER');
      appeler({ identifiant: 'a3' });
      connecter('proche', 'ROLE_TS_PROCHE');
      appeler({ identifiant: 'a4' });
      expect(avis).not.toHaveBeenCalled();
    });

    it('sans personne connectée, rien n’exclut l’annonce : nul n’est participant', () => {
      const avis = spyOn(TestBed.inject(Notifications), 'information');
      appeler({ identifiant: 'a5' });
      expect(avis).toHaveBeenCalledTimes(1);
    });
  });
});
