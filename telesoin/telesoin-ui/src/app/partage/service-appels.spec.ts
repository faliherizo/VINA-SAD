import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Room, RoomEvent, Track } from 'livekit-client';

import { urlApi } from '../noyau/configuration';
import { FABRIQUE_DE_SALLE, FabriqueDeSalle } from './fabrique-de-salle';
import { Notifications } from '../noyau/notifications';
import { ServiceAppels, VueAppel } from './service-appels';

/**
 * Appels audio et vidéo, côté interface.
 *
 * <p>Ce qui est éprouvé ici n'est pas que « l'appel fonctionne » — cela demande deux navigateurs et
 * un serveur média, et c'est le scénario `media-de-bout-en-bout` qui s'en charge. C'est
 * <strong>ce que le service décide quand quelque chose échoue</strong>, parce que chacune de ces
 * décisions a déjà été prise à l'envers au moins une fois :
 *
 * <ul>
 *   <li>une caméra absente ne doit pas emporter l'appel audio ;</li>
 *   <li>une entrée en salle ratée doit refermer l'appel, jamais le laisser sonner dans le vide ;</li>
 *   <li>l'annonce d'un autre appel du dossier ne doit pas remplacer celui qu'on affiche ;</li>
 *   <li>un échec de lecture rend une liste vide, jamais une liste périmée.</li>
 * </ul>
 */
describe('Service des appels', () => {
  const APPEL: VueAppel = {
    identifiant: 'appel-1',
    usager: 'usager-1',
    nature: 'SUIVI_PROGRAMME',
    libelleNature: 'Suivi programmé',
    avecVideo: true,
    etat: 'OUVERT',
    libelleEtat: 'Ouvert',
    ouvertPar: 'inf.tremblay',
    ouvertA: '2026-08-31T14:00:00Z',
    termineA: null,
    participants: ['inf.tremblay'],
    dureeSecondes: null,
    alerteLiee: null,
    enregistre: false,
  };

  /**
   * Laisse filer les micro-tâches.
   *
   * <p>La suite « échec en salle → sortie de la salle → clôture côté serveur » traverse plusieurs
   * `await` avant d'atteindre le second appel HTTP. Un seul tour de boucle ne suffit pas, et
   * s'arrêter là ferait passer l'essai pour un défaut du code plutôt que du chronométrage.
   */
  async function laisserFilerLesMicrotaches(): Promise<void> {
    for (let tour = 0; tour < 12; tour++) {
      await Promise.resolve();
    }
  }

  const acces = (appel: VueAppel = APPEL) => ({
    appel,
    jeton: 'jeton-de-cinq-minutes',
    nomDeSalle: 'salle-opaque',
    adresseServeur: 'wss://media.exemple.quebec',
    expireA: '2026-08-31T14:05:00Z',
    peutPublier: true,
  });

  let service: ServiceAppels;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let micro: jasmine.Spy;
  let camera: jasmine.Spy;
  let connecter: jasmine.Spy;
  let ecouteurs: Map<RoomEvent, (...arguments_: never[]) => void>;

  beforeEach(() => {
    /*
     * Le serveur média est remplacé, non simulé.
     *
     * Ce qui l'est ici tient en trois gestes — se connecter, publier le micro, publier la caméra —
     * et ce sont les seuls dont le service tire une décision. Reproduire davantage donnerait
     * l'illusion d'éprouver la bibliothèque du serveur média ; c'est le scénario sur pile réelle
     * qui s'en charge, avec deux vrais navigateurs.
     */
    micro = jasmine.createSpy('setMicrophoneEnabled').and.resolveTo(undefined);
    camera = jasmine.createSpy('setCameraEnabled').and.resolveTo(undefined);
    connecter = jasmine.createSpy('connect').and.resolveTo(undefined);
    ecouteurs = new Map();

    const salle = {
      connect: connecter,
      disconnect: jasmine.createSpy('disconnect').and.resolveTo(undefined),
      on: (evenement: RoomEvent, ecouteur: (...arguments_: never[]) => void) => {
        ecouteurs.set(evenement, ecouteur);
        return salle;
      },
      localParticipant: { setMicrophoneEnabled: micro, setCameraEnabled: camera },
    } as unknown as Room;

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: FABRIQUE_DE_SALLE, useValue: () => salle },
      ],
    });
    service = TestBed.inject(ServiceAppels);
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => {
    serveur.verify();
  });

  describe('Ouvrir un appel', () => {
    it('entre dans la salle et publie le micro', async () => {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', true);
      serveur.expectOne(urlApi('/api/appels')).flush(acces());

      expect(await ouverture).toBeTrue();
      expect(service.estEnAppel()).toBeTrue();
      expect(micro).toHaveBeenCalledWith(true);
      expect(service.microphone()).toBeTrue();
    });

    it('sans relais annoncé, laisse le serveur média fournir ses propres serveurs ICE', async () => {
      /*
       * Une liste vide passée à la bibliothèque l'empêcherait de retenir celle du serveur média :
       * aucune option n'est transmise, pas même vide.
       */
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush({ ...acces(), relais: [] });

      expect(await ouverture).toBeTrue();
      expect(connecter).toHaveBeenCalledWith(
        'wss://media.exemple.quebec',
        'jeton-de-cinq-minutes',
        undefined,
      );
    });

    it('rejoint par le relais TURN sur 443/TLS quand le serveur l’annonce (ADR-0048)', async () => {
      /*
       * C'est la voie d'un poste dont le pare-feu n'ouvre que le 443 sortant. Les identifiants
       * sont transmis tels que le serveur les a calculés pour cette personne.
       */
      const relais = {
        adresses: [
          'turn:relais.exemple.quebec:3478?transport=udp',
          'turns:relais.exemple.quebec:443?transport=tcp',
        ],
        utilisateur: '1763665200:usager-1',
        motDePasse: 'identifiant-ephemere',
      };
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush({ ...acces(), relais: [relais] });

      expect(await ouverture).toBeTrue();
      expect(connecter).toHaveBeenCalledWith('wss://media.exemple.quebec', 'jeton-de-cinq-minutes', {
        rtcConfig: {
          iceServers: [
            {
              urls: relais.adresses,
              username: '1763665200:usager-1',
              credential: 'identifiant-ephemere',
            },
          ],
        },
      });
    });

    it('poursuit en audio quand la caméra est indisponible', async () => {
      /*
       * Un ordinateur sans webcam, une caméra déjà prise, une permission accordée au micro mais
       * pas à l'image : dans les trois cas l'appel audio fonctionne parfaitement. Le faire échouer
       * laissait la personne sans aucun moyen de parler à son équipe, pour un motif qui ne
       * concernait que l'image.
       */
      camera.and.rejectWith(new Error('NotFoundError'));
      const avertir = spyOn(notifications, 'avertissement');

      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', true);
      serveur.expectOne(urlApi('/api/appels')).flush(acces());

      expect(await ouverture).toBeTrue();
      expect(service.estEnAppel()).toBeTrue();
      expect(service.camera()).toBeFalse();
      expect(avertir).toHaveBeenCalled();
      expect(avertir.calls.mostRecent().args[1]).toContain('audio');
    });

    it("n'allume pas la caméra sur un appel déclaré sans vidéo", async () => {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));

      await ouverture;
      expect(camera).not.toHaveBeenCalled();
    });

    it('annule l’appel côté serveur quand l’entrée en salle échoue', async () => {
      /*
       * Le contrôle qui compte le plus de cette série.
       *
       * Sans lui, le serveur gardait un appel « ouvert » que personne ne rejoindrait jamais : le
       * correspondant voyait une invitation sonner dans le vide, puis un appel qui n'apparaissait
       * ni comme terminé ni comme manqué.
       */
      connecter.and.rejectWith(new Error('liaison impossible'));
      spyOn(notifications, 'erreur');

      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', true);
      serveur.expectOne(urlApi('/api/appels')).flush(acces());
      await laisserFilerLesMicrotaches();

      // Annulé, non terminé : l'appel n'a jamais eu lieu, et le compter comme terminé lui
      // donnerait une durée nulle indiscernable d'une conversation très brève.
      serveur.expectOne(urlApi('/api/appels/appel-1/annulation')).flush({});

      expect(await ouverture).toBeFalse();
      expect(service.estEnAppel()).toBeFalse();
    });

    it('sort de l’appel — sans l’annuler — quand c’est un autre qui l’avait ouvert', async () => {
      // Celui qui rejoint n'annule rien : l'appel ne lui appartient pas, il en sort seulement.
      connecter.and.rejectWith(new Error('liaison impossible'));
      spyOn(notifications, 'erreur');

      const entree = service.rejoindre('appel-1');
      serveur.expectOne(urlApi('/api/appels/appel-1/entree')).flush(acces());
      await laisserFilerLesMicrotaches();

      serveur.expectOne(urlApi('/api/appels/appel-1/sortie')).flush({});
      expect(await entree).toBeFalse();
    });

    it('explique la cause plutôt que de renvoyer un message unique', async () => {
      /*
       * Un message unique pour toutes les causes envoyait la personne vérifier son microphone
       * alors que le serveur média était injoignable, ou que la permission n'avait jamais été
       * accordée. Chacune appelle un geste différent ; les confondre revient à ne rien dire.
       */
      const erreur = spyOn(notifications, 'erreur');
      const causes: ReadonlyArray<readonly [Error, string]> = [
        [Object.assign(new Error('refus'), { name: 'NotAllowedError' }), "barre d'adresse"],
        [Object.assign(new Error('rien'), { name: 'NotFoundError' }), 'Branchez'],
        [Object.assign(new Error('prise'), { name: 'NotReadableError' }), 'autre application'],
        [new Error('réseau coupé'), "serveur d'appel"],
      ];

      for (const [echec, attendu] of causes) {
        micro.and.rejectWith(echec);
        const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
        serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));
        await laisserFilerLesMicrotaches();
        serveur.expectOne(urlApi('/api/appels/appel-1/annulation')).flush({});
        await ouverture;

        expect(erreur.calls.mostRecent().args[1]).toContain(attendu);
      }
    });

    it('ne prétend pas expliquer un refus que le serveur a déjà motivé', async () => {
      // L'appel n'a pas même été ouvert : l'intercepteur d'erreurs a déjà dit pourquoi, et
      // inventer une cause de plus contredirait ce que la personne vient de lire.
      const erreur = spyOn(notifications, 'erreur');

      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', true);
      serveur.expectOne(urlApi('/api/appels')).flush({}, { status: 403, statusText: 'Interdit' });

      expect(await ouverture).toBeFalse();
      expect(erreur.calls.mostRecent().args[1]).toBe("L'appel n'a pas pu être ouvert.");
    });
  });

  describe('Pendant et après l’appel', () => {
    async function entrer(): Promise<void> {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));
      await ouverture;
    }

    it('bascule le micro et la caméra sur la salle en cours', async () => {
      await entrer();
      micro.calls.reset();

      service.basculerLeMicrophone();
      expect(service.microphone()).toBeFalse();
      expect(micro).toHaveBeenCalledWith(false);

      service.basculerLaCamera();
      expect(service.camera()).toBeFalse();
      expect(camera).toHaveBeenCalledWith(false);
    });

    it('bascule l’état même hors appel, sans rien exiger d’une salle absente', () => {
      // L'écran doit pouvoir couper son micro avant d'entrer. Exiger une salle ferait échouer un
      // geste que l'interface autorise.
      service.basculerLeMicrophone();
      expect(service.microphone()).toBeFalse();
      expect(micro).not.toHaveBeenCalled();
    });

    it('raccroche et clôt l’appel côté serveur', async () => {
      await entrer();

      const fin = service.raccrocher();
      await laisserFilerLesMicrotaches();
      serveur.expectOne(urlApi('/api/appels/appel-1/fin')).flush({});
      await fin;

      expect(service.estEnAppel()).toBeFalse();
    });

    it('raccroche quand même si l’autre a déjà clos l’appel', async () => {
      // L'appel peut être clos par l'autre participant : ce n'est pas une erreur pour celui qui
      // raccroche, et rester « en appel » lui interdirait d'en ouvrir un autre.
      await entrer();

      const fin = service.raccrocher();
      await laisserFilerLesMicrotaches();
      serveur
        .expectOne(urlApi('/api/appels/appel-1/fin'))
        .flush({}, { status: 409, statusText: 'Déjà clos' });
      await fin;

      expect(service.estEnAppel()).toBeFalse();
    });

    it('ne parle pas au serveur quand il n’y avait pas d’appel', async () => {
      await service.raccrocher();
      expect(service.estEnAppel()).toBeFalse();
    });
  });

  describe('Annonces du serveur', () => {
    it('retient l’annonce qui concerne l’appel affiché', async () => {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));
      await ouverture;

      service.actualiser({ ...APPEL, avecVideo: false, etat: 'EN_COURS', libelleEtat: 'En cours' });

      // L'état affiché était figé à l'ouverture : l'appelante lisait « Ouvert » alors que son
      // correspondant avait décroché depuis une minute.
      expect(service.appel()?.etat).toBe('EN_COURS');
    });

    it('ignore l’annonce d’un autre appel du même dossier', async () => {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));
      await ouverture;

      service.actualiser({ ...APPEL, identifiant: 'appel-2', etat: 'TERMINE' });

      expect(service.appel()?.identifiant).toBe('appel-1');
      expect(service.appel()?.etat).toBe('OUVERT');
    });

    it('un refus de l’autre côté fait quitter la salle et le dit (US-633)', async () => {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
      serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));
      await ouverture;
      const avertir = spyOn(notifications, 'avertissement');

      service.actualiser({ ...APPEL, etat: 'REFUSE', libelleEtat: 'Refusé' });
      await laisserFilerLesMicrotaches();

      expect(service.estEnAppel()).toBeFalse();
      expect(avertir).toHaveBeenCalledOnceWith('Votre correspondant a refusé l\'appel.');
    });

    for (const etat of ['TERMINE', 'MANQUE', 'ANNULE'] as const) {
      it(`un appel ${etat} de l’autre côté se quitte : l’appel est terminé`, async () => {
        const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', false);
        serveur.expectOne(urlApi('/api/appels')).flush(acces({ ...APPEL, avecVideo: false }));
        await ouverture;
        const avertir = spyOn(notifications, 'avertissement');

        service.actualiser({ ...APPEL, etat });
        await laisserFilerLesMicrotaches();

        expect(service.appel()).toBeNull();
        expect(avertir).toHaveBeenCalledOnceWith('L\'appel est terminé.');
      });
    }

    it('n’invente pas un appel courant à partir d’une annonce', () => {
      // Sans appel affiché, une annonce ne doit rien ouvrir : l'écran montrerait une salle où
      // personne n'est entré.
      service.actualiser(APPEL);
      expect(service.estEnAppel()).toBeFalse();
    });
  });

  describe('Listes lues au serveur', () => {
    it('rend une liste vide plutôt que d’échouer sur les appels ouverts', async () => {
      // Sans cette liste, on retombe sur la seule diffusion temps réel : moins bon, pas cassé.
      const lecture = service.appelsOuverts('usager-1');
      serveur
        .expectOne(urlApi('/api/appels/usagers/usager-1/ouverts'))
        .flush({}, { status: 500, statusText: 'Panne' });

      expect(await lecture).toEqual([]);
    });

    it('vide les correspondants plutôt que d’en garder une liste périmée', async () => {
      const premiere = service.chargerLesCorrespondants('usager-1');
      serveur.expectOne(urlApi('/api/appels/usagers/usager-1/correspondants')).flush([
        {
          identifiant: 'inf.tremblay',
          nomAffichage: 'Louise Tremblay',
          role: 'ROLE_TS_INTERVENANT',
          libelleRole: 'Intervenante',
          profession: 'INFIRMIERE',
          libelleProfession: 'Infirmière',
          avecPhoto: false,
          enLigne: true,
        },
      ]);
      await premiere;
      expect(service.correspondants().length).toBe(1);

      const seconde = service.chargerLesCorrespondants('usager-1');
      serveur
        .expectOne(urlApi('/api/appels/usagers/usager-1/correspondants'))
        .flush({}, { status: 500, statusText: 'Panne' });
      await seconde;

      // Une liste périmée ferait appeler quelqu'un qui n'est plus là — et la présence est la
      // seule donnée de la plateforme qui soit vraie une seconde et fausse la suivante.
      expect(service.correspondants()).toEqual([]);
    });

    it('encode l’identifiant d’usager dans l’adresse', async () => {
      const lecture = service.appelsOuverts('usager/1 bis');
      serveur.expectOne(urlApi('/api/appels/usagers/usager%2F1%20bis/ouverts')).flush([]);
      await lecture;
    });
  });
  describe('Pistes reçues des autres participants', () => {
    /** Une piste telle que le serveur média la remet : elle sait s'attacher au document. */
    function piste(genre: Track.Kind, element: HTMLMediaElement) {
      return {
        kind: genre,
        attach: () => element,
        detach: () => [element],
      } as unknown as never;
    }

    async function entrerEnVideo(): Promise<void> {
      const ouverture = service.ouvrir('usager-1', 'SUIVI_PROGRAMME', true);
      serveur.expectOne(urlApi('/api/appels')).flush(acces());
      await ouverture;
    }

    function recevoir(genre: Track.Kind, element: HTMLMediaElement, participant = 'usager-1') {
      ecouteurs.get(RoomEvent.TrackSubscribed)?.(
        piste(genre, element),
        {} as never,
        { identity: participant } as never,
      );
    }

    it('affiche la piste vidéo d’un participant, en le nommant', async () => {
      await entrerEnVideo();
      const video = document.createElement('video');

      recevoir(Track.Kind.Video, video, 'inf.tremblay');

      expect(service.pistesDistantes().length).toBe(1);
      expect(service.pistesDistantes()[0].participant).toBe('inf.tremblay');
      // L'écran place la vidéo et l'audio à des endroits différents : sans cette distinction, le
      // son d'un participant s'afficherait dans la vignette d'un autre.
      expect(service.pistesDistantes()[0].estVideo).toBeTrue();
    });

    it('affiche aussi la piste audio, sans la prendre pour de la vidéo', async () => {
      await entrerEnVideo();
      recevoir(Track.Kind.Audio, document.createElement('audio'));

      expect(service.pistesDistantes()[0].estVideo).toBeFalse();
    });

    it('ignore ce qui n’est ni audio ni vidéo', async () => {
      // Le serveur média sait publier d'autres genres de pistes. Les attacher produirait un
      // élément que l'écran ne saurait pas placer, et une vignette vide.
      await entrerEnVideo();
      recevoir('data' as Track.Kind, document.createElement('video'));

      expect(service.pistesDistantes()).toEqual([]);
    });

    it('retire la piste quand le participant cesse de publier', async () => {
      await entrerEnVideo();
      const video = document.createElement('video');
      document.body.append(video);
      recevoir(Track.Kind.Video, video);

      ecouteurs.get(RoomEvent.TrackUnsubscribed)?.({
        detach: () => [video],
      } as never);

      // Détachée du document, la piste ne doit plus figurer : une vignette qui subsiste montre
      // une image figée, que l'on prend pour une liaison encore active.
      expect(video.isConnected).toBeFalse();
      expect(service.pistesDistantes()).toEqual([]);
    });

    it('vide l’écran quand la liaison avec le serveur média tombe', async () => {
      await entrerEnVideo();
      recevoir(Track.Kind.Video, document.createElement('video'));

      ecouteurs.get(RoomEvent.Disconnected)?.();

      expect(service.pistesDistantes()).toEqual([]);
    });

    it('retire les éléments du document en raccrochant', async () => {
      // Sans cela, les vignettes de l'appel précédent restaient dans la page : on raccrochait et
      // le visage de la personne demeurait à l'écran.
      await entrerEnVideo();
      const video = document.createElement('video');
      document.body.append(video);
      recevoir(Track.Kind.Video, video);

      const fin = service.raccrocher();
      await laisserFilerLesMicrotaches();
      serveur.expectOne(urlApi('/api/appels/appel-1/fin')).flush({});
      await fin;

      expect(video.isConnected).toBeFalse();
      expect(service.pistesDistantes()).toEqual([]);
    });
  });

  describe('Fabrique de salle', () => {
    it('construit une vraie salle quand rien ne la remplace', () => {
      /*
       * La valeur par défaut est ce qui s'applique en production. Ne l'éprouver nulle part
       * laisserait la seule ligne qui parle réellement au serveur média sans aucun contrôle — et
       * c'est la couture qui rend tout le reste de ce fichier possible.
       */
      TestBed.resetTestingModule();
      TestBed.configureTestingModule({
        providers: [provideHttpClient(), provideHttpClientTesting()],
      });

      const fabrique: FabriqueDeSalle = TestBed.inject(FABRIQUE_DE_SALLE);
      const salle = fabrique();

      expect(salle).toBeInstanceOf(Room);
      void salle.disconnect();
    });
  });
});
