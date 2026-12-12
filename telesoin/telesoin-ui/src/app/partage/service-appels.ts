import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Room, RoomConnectOptions, RoomEvent, Track } from 'livekit-client';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { FABRIQUE_DE_SALLE } from './fabrique-de-salle';
import { Notifications } from '../noyau/notifications';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SERVICE_APPELS } from './libelles-service-appels';

export type EtatAppel = 'OUVERT' | 'EN_COURS' | 'TERMINE' | 'MANQUE' | 'ANNULE' | 'REFUSE';

/** Personne joignable à propos d'un usager, avec sa qualité et sa présence. */
export interface Correspondant {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly role: string;
  readonly libelleRole: string;
  readonly profession: string;
  readonly libelleProfession: string;
  readonly avecPhoto: boolean;
  readonly enLigne: boolean;
}

export interface VueAppel {
  readonly identifiant: string;
  readonly usager: string;
  /** Identifiant de la valeur du référentiel « nature-d-appel ». */
  readonly nature: string;
  readonly libelleNature: string;
  readonly avecVideo: boolean;
  readonly etat: EtatAppel;
  readonly libelleEtat: string;
  readonly ouvertPar: string;
  readonly ouvertA: string;
  readonly termineA: string | null;
  readonly participants: readonly string[];
  readonly dureeSecondes: number | null;
  readonly alerteLiee: string | null;
  readonly enregistre: boolean;
}

/**
 * Accès au relais média (TURN) remis avec le jeton d'entrée (ADR-0048).
 *
 * <p>Ses identifiants sont éphémères et propres à la personne : le secret du relais reste au
 * serveur. C'est par lui qu'un poste dont le pare-feu n'ouvre que le 443 sortant joint l'appel.
 */
export interface AccesRelais {
  readonly adresses: readonly string[];
  readonly utilisateur: string;
  readonly motDePasse: string;
}

interface VueAcces {
  readonly appel: VueAppel;
  readonly jeton: string;
  readonly nomDeSalle: string;
  readonly adresseServeur: string;
  readonly expireA: string;
  readonly peutPublier: boolean;
  readonly relais?: readonly AccesRelais[];
}

/**
 * Options de connexion à la salle : les relais annoncés par le serveur, ou aucune option.
 *
 * <p>Sans relais, rien n'est transmis — pas même une liste vide : la bibliothèque du serveur média
 * ne retient les serveurs ICE annoncés par celui-ci que si le client n'en a fourni aucune liste, et
 * une liste vide l'en priverait.
 */
export function optionsDeConnexion(
  relais: readonly AccesRelais[] | undefined,
): RoomConnectOptions | undefined {
  if (!relais?.length) {
    return undefined;
  }
  return {
    rtcConfig: {
      iceServers: relais.map((acces) => ({
        urls: [...acces.adresses],
        username: acces.utilisateur,
        credential: acces.motDePasse,
      })),
    },
  };
}

/** Piste distante rattachée à un participant, telle que l'écran doit l'afficher. */
export interface PisteDistante {
  readonly participant: string;
  readonly element: HTMLMediaElement;
  readonly estVideo: boolean;
}

/**
 * Appels audio et vidéo (section 10.6 de l'avis).
 *
 * <p>Le jeton d'accès au serveur média est demandé **à chaque entrée** et jamais conservé : il vaut
 * cinq minutes, et un jeton gardé serait un droit d'entrée dans une salle dont on est sorti.
 *
 * <p>Le serveur média ne reçoit qu'un nom de salle opaque et un identifiant de participant : il
 * n'apprend ni l'usager, ni l'établissement, ni le motif de l'appel. C'est ce qui permet d'employer
 * un serveur du commerce sans lui confier la moindre règle de confidentialité.
 */
@Injectable({ providedIn: 'root' })
export class ServiceAppels {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_APPELS);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  // Injectée plutôt que construite : voir « fabrique-de-salle.ts » pour la raison.
  private readonly fabriqueDeSalle = inject(FABRIQUE_DE_SALLE);

  private readonly appelCourant = signal<VueAppel | null>(null);
  private readonly correspondantsConnus = signal<readonly Correspondant[]>([]);

  readonly correspondants = this.correspondantsConnus.asReadonly();
  private readonly pistes = signal<readonly PisteDistante[]>([]);
  private readonly enConnexion = signal(false);
  private readonly microActif = signal(true);
  private readonly cameraActive = signal(true);

  readonly appel = this.appelCourant.asReadonly();
  readonly pistesDistantes = this.pistes.asReadonly();
  readonly connexionEnCours = this.enConnexion.asReadonly();
  readonly microphone = this.microActif.asReadonly();
  readonly camera = this.cameraActive.asReadonly();

  readonly estEnAppel = computed(() => this.appelCourant() !== null);

  private salle: Room | null = null;

  /**
   * Met à jour l'appel en cours à partir d'une annonce du serveur.
   *
   * <p>L'état affiché était figé à l'ouverture : l'appelante lisait « Ouvert » alors que son
   * correspondant avait décroché depuis une minute, et pouvait croire qu'il ne répondait pas.
   * L'annonce n'est retenue que si elle concerne l'appel affiché — celles des autres appels du
   * dossier ne doivent pas s'y substituer.
   */
  actualiser(appel: VueAppel): void {
    if (this.appelCourant()?.identifiant !== appel.identifiant) {
      return;
    }
    if (!['TERMINE', 'MANQUE', 'ANNULE', 'REFUSE'].includes(appel.etat)) {
      this.appelCourant.set(appel);
      return;
    }
    /*
     * Clos par l'autre côté (US-633) : refusé, raccroché, annulé. L'appelante restait seule dans la salle d'un appel
     * refusé, devant « En attente de votre correspondant… » : elle quitte la salle, et l'écran dit pourquoi.
     */
    void this.quitterLaSalle();
    this.appelCourant.set(null);
    this.notifications.avertissement(this.t(appel.etat === 'REFUSE'
      ? 'ecran.service-appels.votre-correspondant-a-refuse-l-appel'
      : 'ecran.service-appels.l-appel-est-termine'));
  }

  /**
   * Appels déjà ouverts que cette personne peut rejoindre.
   *
   * <p>Le fil temps réel n'annonce qu'un appel <strong>ouvert pendant qu'on écoute</strong>. Or
   * l'équipe appelle souvent avant que l'usager n'ait ouvert son écran : la sonnerie était alors
   * diffusée dans le vide, et l'usager arrivait devant une application qui ne lui disait rien
   * pendant qu'on l'attendait dans une salle. La liste est donc relue à l'ouverture.
   */
  async appelsOuverts(usager: string): Promise<readonly VueAppel[]> {
    try {
      return await firstValueFrom(
        this.http.get<VueAppel[]>(
          urlApi(`/api/appels/usagers/${encodeURIComponent(usager)}/ouverts`),
        ),
      );
    } catch {
      // Sans cette liste, on retombe sur la seule diffusion temps réel : moins bon, pas cassé.
      return [];
    }
  }

  /**
   * Qui l'on peut appeler à propos de cet usager, et qui est joignable maintenant.
   *
   * <p>Relue à l'ouverture du bloc d'appel puis rafraîchie périodiquement : la présence est la
   * seule donnée de la plateforme qui soit vraie une seconde et fausse la suivante. Une liste
   * figée annoncerait disponible quelqu'un qui vient de fermer son écran, et l'appel sonnerait
   * dans le vide.
   */
  async chargerLesCorrespondants(usager: string): Promise<void> {
    try {
      this.correspondantsConnus.set(
        await firstValueFrom(
          this.http.get<Correspondant[]>(
            urlApi(`/api/appels/usagers/${encodeURIComponent(usager)}/correspondants`),
          ),
        ),
      );
    } catch {
      // L'intercepteur a déjà signalé l'échec ; une liste vide vaut mieux qu'une liste périmée,
      // qui ferait appeler quelqu'un qui n'est plus là.
      this.correspondantsConnus.set([]);
    }
  }

  /** Ouvre un appel et entre aussitôt dans la salle. */
  async ouvrir(
    usager: string,
    nature: string,
    avecVideo: boolean,
    alerteLiee?: string,
  ): Promise<boolean> {
    return this.entrerDansLaSalle(
      () =>
        firstValueFrom(
          this.http.post<VueAcces>(urlApi('/api/appels'), {
            usager,
            nature,
            avecVideo,
            alerteLiee: alerteLiee ?? null,
          }),
        ),
      true,
    );
  }

  async rejoindre(identifiantAppel: string): Promise<boolean> {
    return this.entrerDansLaSalle(
      () =>
        firstValueFrom(
          this.http.post<VueAcces>(
            urlApi(`/api/appels/${encodeURIComponent(identifiantAppel)}/entree`),
            {},
          ),
        ),
      false,
    );
  }

  /** Raccroche : quitte la salle, puis clôt l'appel côté serveur. */
  async raccrocher(): Promise<void> {
    const appel = this.appelCourant();
    await this.quitterLaSalle();

    if (appel) {
      try {
        await firstValueFrom(
          this.http.post(urlApi(`/api/appels/${encodeURIComponent(appel.identifiant)}/fin`), {}),
        );
      } catch {
        // L'appel peut déjà être clos par l'autre participant : ce n'est pas une erreur pour
        // celui qui raccroche, et l'en avertir n'apporterait rien.
      }
    }
    this.appelCourant.set(null);
  }

  basculerLeMicrophone(): void {
    const actif = !this.microActif();
    this.microActif.set(actif);
    void this.salle?.localParticipant.setMicrophoneEnabled(actif);
  }

  basculerLaCamera(): void {
    const active = !this.cameraActive();
    this.cameraActive.set(active);
    void this.salle?.localParticipant.setCameraEnabled(active);
  }

  private async entrerDansLaSalle(
    demande: () => Promise<VueAcces>,
    jeSuisLInitiateur: boolean,
  ): Promise<boolean> {
    this.enConnexion.set(true);
    let acces: VueAcces | null = null;
    try {
      acces = await demande();
      this.appelCourant.set(acces.appel);

      const salle = this.fabriqueDeSalle();
      this.brancherLesEvenements(salle);

      await salle.connect(acces.adresseServeur, acces.jeton, optionsDeConnexion(acces.relais));
      this.salle = salle;

      // Le micro d'abord : un appel sans micro n'est pas un appel, et son échec est le seul qui
      // doive interrompre l'entrée dans la salle.
      await salle.localParticipant.setMicrophoneEnabled(true);
      this.microActif.set(true);

      if (acces.appel.avecVideo) {
        await this.tenterLaCamera(salle);
      }
      return true;
    } catch (echec) {
      await this.abandonnerLAppel(acces, echec, jeSuisLInitiateur);
      return false;
    } finally {
      this.enConnexion.set(false);
    }
  }

  /**
   * Active la caméra sans faire échouer l'appel si elle manque.
   *
   * <p>Un ordinateur de bureau sans webcam, une caméra déjà prise par une autre application, une
   * permission accordée au micro mais pas à l'image : dans les trois cas l'appel audio fonctionne
   * parfaitement. Le faire échouer laissait l'usager sans aucun moyen de parler à son équipe, pour
   * un motif qui ne concernait que l'image.
   */
  private async tenterLaCamera(salle: Room): Promise<void> {
    try {
      await salle.localParticipant.setCameraEnabled(true);
      this.cameraActive.set(true);
    } catch {
      this.cameraActive.set(false);
      this.notifications.avertissement(
        this.t('ecran.service-appels.appel-sans-image'),
        this.t('ecran.service-appels.votre-camera-n-a-pas-pu-etre-activee-l-appel'),
      );
    }
  }

  /**
   * Referme un appel dont l'entrée en salle a échoué.
   *
   * <p>Sans cela, le serveur gardait un appel « ouvert » que personne ne rejoindrait jamais : le
   * correspondant voyait une invitation sonner dans le vide, puis un appel qui n'apparaissait ni
   * comme terminé ni comme manqué. Un appel qu'on n'a pas pu prendre doit se clore, pas se
   * perdre.
   */
  private async abandonnerLAppel(
    acces: VueAcces | null,
    echec: unknown,
    jeSuisLInitiateur: boolean,
  ): Promise<void> {
    // La salle peut être connectée alors que le micro a échoué : la quitter, sinon le participant
    // reste dans la salle sans rien y publier — l'autre le voit entrer puis se taire.
    await this.quitterLaSalle();
    this.notifications.erreur(this.t('ecran.service-appels.appel-impossible'), this.expliquer(acces, echec));

    if (acces) {
      // Annulé, non terminé : l'appel n'a jamais eu lieu, et le compter comme terminé lui
      // donnerait une durée nulle indiscernable d'une conversation très brève. Celui qui
      // rejoignait, lui, n'annule rien — l'appel ne lui appartient pas : il en sort seulement.
      const issue = jeSuisLInitiateur ? 'annulation' : 'sortie';
      try {
        await firstValueFrom(
          this.http.post(
            urlApi(`/api/appels/${encodeURIComponent(acces.appel.identifiant)}/${issue}`),
            {},
          ),
        );
      } catch {
        // L'appel se clora de lui-même faute de participant ; insister n'apporterait rien à
        // l'utilisateur, qui vient déjà d'apprendre que la liaison a échoué.
      }
    }
    this.appelCourant.set(null);
  }

  /**
   * Dit ce qui a échoué, et quoi faire.
   *
   * <p>Un message unique pour toutes les causes envoyait l'usager vérifier son microphone alors
   * que le serveur média était injoignable, ou que la permission n'avait simplement jamais été
   * accordée. Chacune de ces situations appelle un geste différent ; les confondre revient à ne
   * rien dire.
   */
  private expliquer(acces: VueAcces | null, echec: unknown): string {
    if (!acces) {
      // Le refus vient du serveur, et l'intercepteur d'erreurs l'a déjà expliqué en détail.
      return this.t('ecran.service-appels.l-appel-n-a-pas-pu-etre-ouvert');
    }

    const nom = echec instanceof Error ? echec.name : '';
    const texte = echec instanceof Error ? echec.message : String(echec ?? '');

    if (nom === 'NotAllowedError' || /permission|denied/i.test(texte)) {
      return this.t('ecran.service-appels.l-acces-au-microphone-a-ete-refuse-autorisez');
    }
    if (nom === 'NotFoundError' || /device|found/i.test(texte)) {
      return this.t('ecran.service-appels.aucun-microphone-n-a-ete-detecte-branchez');
    }
    if (nom === 'NotReadableError' || /in use|busy/i.test(texte)) {
      return this.t('ecran.service-appels.votre-microphone-est-utilise-par-une-autre');
    }
    return this.t('ecran.service-appels.la-liaison-avec-le-serveur-d-appel-n-a-pas-pu');
  }

  private brancherLesEvenements(salle: Room): void {
    salle.on(RoomEvent.TrackSubscribed, (piste, _publication, participant) => {
      if (piste.kind !== Track.Kind.Video && piste.kind !== Track.Kind.Audio) {
        return;
      }
      const element = piste.attach();
      this.pistes.update((existantes) => [
        ...existantes,
        {
          participant: participant.identity,
          element,
          estVideo: piste.kind === Track.Kind.Video,
        },
      ]);
    });

    salle.on(RoomEvent.TrackUnsubscribed, (piste) => {
      piste.detach().forEach((element) => element.remove());
      this.pistes.update((existantes) =>
        existantes.filter((rattachee) => rattachee.element.isConnected),
      );
    });

    salle.on(RoomEvent.Disconnected, () => {
      this.pistes.set([]);
      this.salle = null;
    });
  }

  private async quitterLaSalle(): Promise<void> {
    this.pistes().forEach((piste) => piste.element.remove());
    this.pistes.set([]);
    await this.salle?.disconnect();
    this.salle = null;
  }
}
