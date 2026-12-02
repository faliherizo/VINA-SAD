import { TestBed } from '@angular/core/testing';
import { Room, RoomEvent, Track } from 'livekit-client';

import { Notifications } from '../../noyau/notifications';
import { FABRIQUE_DE_SALLE } from '../../partage/fabrique-de-salle';
import { SalleDEchange } from './salle-d-echange';
import { AccesAppel, AppelDeFilVu } from './service-echanges-securises';

/**
 * La salle média d'un appel de fil (ADR-0182) : ce que le service décide quand quelque chose échoue — une caméra absente
 * n'emporte pas l'appel; une entrée ratée referme la salle et le dit. Le serveur média est remplacé, non simulé.
 */
describe('Salle d’un appel de fil', () => {
  const APPEL = { identifiant: 'a-1', fil: 'f-1', avecVideo: true } as AppelDeFilVu;
  const ACCES: AccesAppel = {
    appel: APPEL,
    jeton: { jeton: 'jwt', nomDeSalle: 'echange-a-1', expireA: '2027-03-10T14:05:00Z', adresseServeur: 'wss://media',
      peutPublier: true, relais: [{ adresses: ['turns:relais:443'], utilisateur: 'u', motDePasse: 'm' }] },
  };
  let salle: SalleDEchange;
  let micro: jasmine.Spy;
  let camera: jasmine.Spy;
  let connecter: jasmine.Spy;
  let deconnecter: jasmine.Spy;
  let ecouteurs: Map<RoomEvent, (...arguments_: never[]) => void>;

  beforeEach(() => {
    micro = jasmine.createSpy('micro').and.resolveTo(undefined);
    camera = jasmine.createSpy('camera').and.resolveTo(undefined);
    connecter = jasmine.createSpy('connect').and.resolveTo(undefined);
    deconnecter = jasmine.createSpy('disconnect').and.resolveTo(undefined);
    ecouteurs = new Map();
    const fausse = {
      connect: connecter,
      disconnect: deconnecter,
      on: (evenement: RoomEvent, ecouteur: (...arguments_: never[]) => void) => {
        ecouteurs.set(evenement, ecouteur);
        return fausse;
      },
      localParticipant: { setMicrophoneEnabled: micro, setCameraEnabled: camera },
    } as unknown as Room;
    TestBed.configureTestingModule({ providers: [{ provide: FABRIQUE_DE_SALLE, useValue: () => fausse }] });
    salle = TestBed.inject(SalleDEchange);
  });

  it('entre avec le relais, publie le micro puis la caméra; bascule l’un et l’autre; sort', async () => {
    expect(await salle.entrer(ACCES)).toBeTrue();
    expect(connecter).toHaveBeenCalledWith('wss://media', 'jwt', jasmine.objectContaining({ rtcConfig: jasmine.anything() }));
    expect(salle.estConnectee()).toBeTrue();
    expect(salle.microphone()).toBeTrue();
    expect(salle.camera()).toBeTrue();
    salle.basculerLeMicro();
    expect(micro).toHaveBeenCalledWith(false);
    salle.basculerLaCamera();
    expect(camera).toHaveBeenCalledWith(false);
    await salle.sortir();
    expect(deconnecter).toHaveBeenCalled();
    expect(salle.estConnectee()).toBeFalse();
  });

  it('sans caméra, l’appel continue avec la voix et le dit', async () => {
    camera.and.rejectWith(new Error('NotFoundError'));
    const avertissement = spyOn(TestBed.inject(Notifications), 'avertissement');

    expect(await salle.entrer(ACCES)).toBeTrue();
    expect(salle.camera()).toBeFalse();
    expect(avertissement).toHaveBeenCalled();
  });

  it('une entrée ratée referme la salle et dit quoi faire; un appel sans image n’ouvre pas la caméra', async () => {
    connecter.and.rejectWith(new Error('refus'));
    const erreur = spyOn(TestBed.inject(Notifications), 'erreur');

    expect(await salle.entrer(ACCES)).toBeFalse();
    expect(deconnecter).toHaveBeenCalled();
    expect(erreur).toHaveBeenCalled();
    connecter.and.resolveTo(undefined);
    expect(await salle.entrer({ ...ACCES, appel: { ...APPEL, avecVideo: false } })).toBeTrue();
    expect(camera).not.toHaveBeenCalled();
  });

  it('rattache les pistes distantes, ignore les autres, les retire à leur départ et à la déconnexion', async () => {
    await salle.entrer(ACCES);
    const element = document.createElement('video');
    const video = { kind: Track.Kind.Video, attach: () => element, detach: () => [element] };
    ecouteurs.get(RoomEvent.TrackSubscribed)!(video as never, {} as never, { identity: 'inf.roy' } as never);
    ecouteurs.get(RoomEvent.TrackSubscribed)!({ kind: 'data' } as never, {} as never, { identity: 'x' } as never);
    expect(salle.pistes().length).toBe(1);
    expect(salle.pistes()[0].estVideo).toBeTrue();
    ecouteurs.get(RoomEvent.TrackUnsubscribed)!(video as never);
    expect(salle.pistes().length).toBe(0);
    ecouteurs.get(RoomEvent.TrackSubscribed)!({ kind: Track.Kind.Audio, attach: () => document.createElement('audio') } as never,
      {} as never, { identity: 'inf.roy' } as never);
    ecouteurs.get(RoomEvent.Disconnected)!();
    expect(salle.pistes().length).toBe(0);
    expect(salle.estConnectee()).toBeFalse();
  });

  it('sortir sans salle ne fait rien d’autre que remettre à zéro', async () => {
    await salle.sortir();
    salle.basculerLeMicro();
    salle.basculerLaCamera();
    expect(salle.microphone()).toBeTrue();
    expect(deconnecter).not.toHaveBeenCalled();
  });
});
