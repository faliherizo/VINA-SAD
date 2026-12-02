import { Injectable, inject, signal } from '@angular/core';
import { Room, RoomEvent, Track } from 'livekit-client';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { FABRIQUE_DE_SALLE } from '../../partage/fabrique-de-salle';
import { optionsDeConnexion } from '../../partage/service-appels';
import { LIBELLES_SALLE_D_ECHANGE } from './libelles-salle-d-echange';
import { AccesAppel } from './service-echanges-securises';

/** Une piste distante à montrer : l'image d'un participant, ou sa voix, cachée. */
export interface PisteDEchange {
  readonly participant: string;
  readonly element: HTMLMediaElement;
  readonly estVideo: boolean;
}

/**
 * La salle média d'un appel de fil (ADR-0182) : le même serveur et le même relais que les appels avec l'usager, sous un
 * jeton court que le serveur n'émet qu'après les règles du fil. Le micro d'abord; une caméra absente n'emporte pas
 * l'appel. Rien n'est enregistré.
 */
@Injectable({ providedIn: 'root' })
export class SalleDEchange {
  private readonly t = libellesDeLEcran(LIBELLES_SALLE_D_ECHANGE);
  private readonly notifications = inject(Notifications);
  private readonly fabriqueDeSalle = inject(FABRIQUE_DE_SALLE);
  private salle: Room | null = null;

  private readonly pistesEnCours = signal<readonly PisteDEchange[]>([]);
  private readonly connectee = signal(false);
  private readonly microActif = signal(false);
  private readonly cameraActive = signal(false);

  readonly pistes = this.pistesEnCours.asReadonly();
  readonly estConnectee = this.connectee.asReadonly();
  readonly microphone = this.microActif.asReadonly();
  readonly camera = this.cameraActive.asReadonly();

  /** Entre dans la salle; vrai si la voix passe. Un échec referme la salle et dit quoi faire. */
  async entrer(acces: AccesAppel): Promise<boolean> {
    await this.sortir();
    const salle = this.fabriqueDeSalle();
    this.brancher(salle);
    try {
      await salle.connect(acces.jeton.adresseServeur, acces.jeton.jeton, optionsDeConnexion(acces.jeton.relais));
      this.salle = salle;
      await salle.localParticipant.setMicrophoneEnabled(true);
      this.microActif.set(true);
      this.connectee.set(true);
    } catch {
      await salle.disconnect();
      this.salle = null;
      this.notifications.erreur(this.t('ecran.salle-d-echange.appel-impossible'),
        this.t('ecran.salle-d-echange.verifiez-le-micro'));
      return false;
    }
    if (acces.appel.avecVideo) {
      await this.tenterLaCamera(salle);
    }
    return true;
  }

  private async tenterLaCamera(salle: Room): Promise<void> {
    try {
      await salle.localParticipant.setCameraEnabled(true);
      this.cameraActive.set(true);
    } catch {
      this.notifications.avertissement(this.t('ecran.salle-d-echange.appel-sans-image'),
        this.t('ecran.salle-d-echange.camera-indisponible'));
    }
  }

  basculerLeMicro(): void {
    const actif = !this.microActif();
    this.microActif.set(actif);
    void this.salle?.localParticipant.setMicrophoneEnabled(actif);
  }

  basculerLaCamera(): void {
    const active = !this.cameraActive();
    this.cameraActive.set(active);
    void this.salle?.localParticipant.setCameraEnabled(active);
  }

  /** Quitte la salle, s'il y en a une; les pistes disparaissent avec elle. */
  async sortir(): Promise<void> {
    this.pistesEnCours().forEach((piste) => piste.element.remove());
    this.pistesEnCours.set([]);
    const salle = this.salle;
    this.salle = null;
    this.connectee.set(false);
    this.microActif.set(false);
    this.cameraActive.set(false);
    await salle?.disconnect();
  }

  private brancher(salle: Room): void {
    salle.on(RoomEvent.TrackSubscribed, (piste, _publication, participant) => {
      if (piste.kind !== Track.Kind.Video && piste.kind !== Track.Kind.Audio) {
        return;
      }
      this.pistesEnCours.update((pistes) => [...pistes,
        { participant: participant.identity, element: piste.attach(), estVideo: piste.kind === Track.Kind.Video }]);
    });
    salle.on(RoomEvent.TrackUnsubscribed, (piste) => {
      piste.detach().forEach((element) => element.remove());
      this.pistesEnCours.update((pistes) => pistes.filter((une) => une.element.isConnected));
    });
    salle.on(RoomEvent.Disconnected, () => {
      this.pistesEnCours.set([]);
      this.connectee.set(false);
    });
  }
}
