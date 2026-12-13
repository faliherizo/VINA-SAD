import { useCallback, useEffect, useReducer, useRef, useState } from 'react';
import { PermissionsAndroid, Platform, StyleSheet, Text, View } from 'react-native';
import { AudioSession, VideoTrack } from '@livekit/react-native';
import type { VideoTrackProps } from '@livekit/react-native';
import { Room, RoomEvent, Track } from 'livekit-client';

import { GrosBouton } from './GrosBouton';
import {
  Accords,
  EtatDeLAppel,
  Evenement,
  avis,
  etatInitial,
  explication,
  libelleDeLaPhase,
  pistesAPublier,
  suivant,
} from '../local/deroulement-de-l-appel';
import type { AccesAUnAppel } from '../services/api';
import { terminerLAppel } from '../services/api';
import { cloreLAppelDuSysteme } from '../services/sonnerie-de-l-appareil';
import { theme } from '../theme';

export interface ProprietesDeLaSalle {
  readonly acces: AccesAUnAppel;
  /** La salle quittée — raccroché ici, ou clos par l'autre côté. */
  readonly surFin: () => void;
}

type TrackReference = NonNullable<VideoTrackProps['trackRef']>;

const PERMISSIONS_ANDROID = [PermissionsAndroid.PERMISSIONS.CAMERA, PermissionsAndroid.PERMISSIONS.RECORD_AUDIO];

/** Ce qui est déjà accordé. iOS ne se laisse pas interroger sans module de plus : la demande vient à la publication. */
async function accordsActuels(): Promise<Accords> {
  if (Platform.OS !== 'android') {
    return { camera: false, micro: false };
  }
  const [camera, micro] = await Promise.all(PERMISSIONS_ANDROID.map((permission) => PermissionsAndroid.check(permission)));
  return { camera: camera === true, micro: micro === true };
}

/** La demande du système, après l'explication. Sur iOS, elle se fait à l'ouverture de la caméra et du micro. */
async function demanderLesAccords(avecVideo: boolean): Promise<Accords> {
  if (Platform.OS !== 'android') {
    return { camera: avecVideo, micro: true };
  }
  const demandees = avecVideo ? PERMISSIONS_ANDROID : [PermissionsAndroid.PERMISSIONS.RECORD_AUDIO];
  const reponses = await PermissionsAndroid.requestMultiple(demandees);
  const accorde = PermissionsAndroid.RESULTS.GRANTED;
  return {
    camera: reponses[PermissionsAndroid.PERMISSIONS.CAMERA] === accorde,
    micro: reponses[PermissionsAndroid.PERMISSIONS.RECORD_AUDIO] === accorde,
  };
}

/**
 * La salle d'appel de l'usager sur l'application installée (US-634, ADR-0251) : LiveKit natif
 * (`@livekit/react-native`), avec le jeton de cinq minutes que le serveur vient de remettre.
 *
 * <p>Avant toute demande du système, l'écran dit pourquoi la caméra et le micro sont demandés et ce qui arrive si l'on
 * refuse : caméra refusée, l'appel continue en audio, et c'est dit. Le réseau qui tombe passe en « reconnexion », que
 * le lecteur d'écran annonce. L'autre côté qui raccroche ferme la salle.
 */
export function SalleDAppel({ acces, surFin }: ProprietesDeLaSalle) {
  const avecVideo = acces.appel.avecVideo;
  const [etat, envoyer] = useReducer(
    (courant: EtatDeLAppel, evenement: Evenement) => suivant(courant, evenement),
    etatInitial(avecVideo, { camera: false, micro: false }),
  );
  const [pretAPublier, setPretAPublier] = useState(false);
  const [image, setImage] = useState<TrackReference | null>(null);
  const [micro, setMicro] = useState(true);
  const salle = useRef<Room | null>(null);

  // Ce qui est déjà accordé épargne l'explication (Android) : on ne relit pas le même texte à chaque appel.
  useEffect(() => {
    let actif = true;
    void accordsActuels().then((accords) => {
      if (actif && accords.micro && (!avecVideo || accords.camera)) {
        envoyer({ type: 'permissions', accords });
        setPretAPublier(true);
      }
    });
    return () => {
      actif = false;
    };
  }, [avecVideo]);

  const continuer = useCallback(async () => {
    envoyer({ type: 'explication-lue' });
    envoyer({ type: 'permissions', accords: await demanderLesAccords(avecVideo) });
    setPretAPublier(true);
  }, [avecVideo]);

  useEffect(() => {
    if (!pretAPublier) {
      return undefined;
    }
    const room = new Room({ adaptiveStream: true });
    salle.current = room;
    let fini = false;
    const finir = () => {
      if (!fini) {
        fini = true;
        cloreLAppelDuSysteme(acces.appel.identifiant);
        surFin();
      }
    };
    const autres = () => room.remoteParticipants.size;

    room
      .on(RoomEvent.TrackSubscribed, (piste, publication, participant) => {
        if (piste.kind === Track.Kind.Video) {
          setImage({ participant, publication, source: publication.source });
        }
        envoyer({ type: 'participant-arrive' });
      })
      .on(RoomEvent.TrackUnsubscribed, (piste) => {
        if (piste.kind === Track.Kind.Video) {
          setImage(null);
        }
      })
      .on(RoomEvent.ParticipantConnected, () => envoyer({ type: 'participant-arrive' }))
      .on(RoomEvent.ParticipantDisconnected, () => {
        envoyer({ type: 'participant-parti', autres: autres() });
        if (autres() === 0) {
          void room.disconnect();
        }
      })
      // La signalisation qui tombe (reprise) comme le média (reconnexion complète) : l'écran le dit dans les deux cas.
      .on(RoomEvent.SignalReconnecting, () => envoyer({ type: 'reconnexion' }))
      .on(RoomEvent.Reconnecting, () => envoyer({ type: 'reconnexion' }))
      .on(RoomEvent.Reconnected, () => envoyer({ type: 'reconnecte', autres: autres() }))
      .on(RoomEvent.Disconnected, () => {
        envoyer({ type: 'deconnecte' });
        finir();
      });

    const iceServers = (acces.relais ?? []).map((relais) => ({
      urls: [...relais.adresses],
      username: relais.utilisateur,
      credential: relais.motDePasse,
    }));
    void (async () => {
      try {
        await AudioSession.startAudioSession();
        await room.connect(acces.adresseServeur, acces.jeton,
          iceServers.length > 0 ? { rtcConfig: { iceServers } } : undefined);
        envoyer({ type: 'connecte', autres: autres() });
        const pistes = pistesAPublier(etat);
        if (pistes.micro) {
          await room.localParticipant.setMicrophoneEnabled(true).catch(() => setMicro(false));
        }
        if (avecVideo && pistes.camera) {
          await room.localParticipant.setCameraEnabled(true).catch(() => envoyer({ type: 'camera-indisponible' }));
        }
      } catch {
        envoyer({ type: 'echec' });
      }
    })();

    return () => {
      fini = true;
      void room.disconnect();
      void AudioSession.stopAudioSession();
      salle.current = null;
    };
    // L'état des permissions est lu une fois, au moment de publier : la salle ne se rouvre pas à chaque événement.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [acces, surFin, pretAPublier, avecVideo]);

  const basculerLeMicro = () => {
    const suivantMicro = !micro;
    setMicro(suivantMicro);
    void salle.current?.localParticipant.setMicrophoneEnabled(suivantMicro);
  };

  const raccrocher = () => {
    void terminerLAppel(acces.appel.identifiant).catch(() => undefined);
    cloreLAppelDuSysteme(acces.appel.identifiant);
    if (salle.current) {
      void salle.current.disconnect();
    } else {
      surFin();
    }
  };

  return (
    <View style={styles.salle}>
      <Text style={styles.titre} accessibilityRole="header">
        {avecVideo ? 'Appel vidéo avec votre équipe' : 'Appel avec votre équipe'}
      </Text>
      <Text style={styles.etat} accessibilityLiveRegion="polite" accessibilityRole="text">
        {libelleDeLaPhase(etat.phase)}
      </Text>
      {etat.phase === 'explication' ? (
        <>
          <Text style={styles.texte}>{explication(avecVideo)}</Text>
          <GrosBouton libelle="Continuer" onPress={() => void continuer()} />
        </>
      ) : null}
      {avis(etat, avecVideo).map((texte) => (
        <Text key={texte} style={styles.avis} accessibilityLiveRegion="polite">{texte}</Text>
      ))}
      {image ? (
        <View style={styles.image} accessible accessibilityLabel="Image de votre équipe">
          <VideoTrack trackRef={image} style={styles.video} objectFit="cover" />
        </View>
      ) : null}
      {etat.phase !== 'explication' ? (
        <GrosBouton
          libelle={micro ? 'Couper mon micro' : 'Rétablir mon micro'}
          variante="efface"
          onPress={basculerLeMicro}
        />
      ) : null}
      <GrosBouton libelle="Raccrocher" onPress={raccrocher} />
    </View>
  );
}

const styles = StyleSheet.create({
  salle: {
    padding: theme.espace4,
    gap: theme.espace3,
    backgroundColor: theme.surfaceAttenuee,
    borderBottomWidth: 1,
    borderBottomColor: theme.bordure,
  },
  titre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  etat: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  avis: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '600' },
  // Bornée à la largeur de l'écran, en 4:3 : l'image ne déborde ni ne recouvre les boutons.
  image: { width: '100%', aspectRatio: 4 / 3, borderRadius: 8, overflow: 'hidden', backgroundColor: theme.texte },
  video: { flex: 1 },
});
