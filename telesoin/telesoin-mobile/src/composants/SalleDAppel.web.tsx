import { useEffect, useRef, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { Room, RoomEvent, Track } from 'livekit-client';
import type { RemoteTrack } from 'livekit-client';

import { GrosBouton } from './GrosBouton';
import type { ProprietesDeLaSalle } from './SalleDAppel';
import { terminerLAppel } from '../services/api';
import { theme } from '../theme';

type Etat = 'connexion' | 'en-attente' | 'en-cours' | 'reconnexion' | 'echec';

/**
 * La salle d'appel de l'usager, dans le navigateur (US-633) : le serveur média se joint par WebRTC, avec le jeton de
 * cinq minutes que le serveur vient de remettre.
 *
 * <p>Micro toujours, caméra si l'appel est vidéo et que l'appareil en a une — sans caméra, l'appel continue en audio,
 * et c'est dit. L'autre côté qui raccroche ferme la salle : rester seul devant un écran figé ferait croire à une
 * coupure du réseau.
 */
export function SalleDAppel({ acces, surFin }: ProprietesDeLaSalle) {
  const pistes = useRef<HTMLDivElement | null>(null);
  const salle = useRef<Room | null>(null);
  const [etat, setEtat] = useState<Etat>('connexion');
  const [micro, setMicro] = useState(true);
  const [sansCamera, setSansCamera] = useState(false);

  useEffect(() => {
    const room = new Room({ adaptiveStream: true });
    salle.current = room;
    let fini = false;
    const finir = () => {
      if (!fini) {
        fini = true;
        surFin();
      }
    };

    room
      .on(RoomEvent.TrackSubscribed, (piste: RemoteTrack) => {
        const element = piste.attach();
        element.setAttribute('data-piste', piste.kind);
        if (piste.kind === Track.Kind.Video) {
          element.setAttribute('aria-label', 'Image de votre équipe');
          // Jamais plus large que l'écran : sur un téléphone de 360 points, la page défilerait de côté.
          element.style.width = '100%';
          element.style.height = 'auto';
        }
        pistes.current?.appendChild(element);
        setEtat('en-cours');
      })
      .on(RoomEvent.ParticipantConnected, () => setEtat('en-cours'))
      .on(RoomEvent.TrackUnsubscribed, (piste: RemoteTrack) => {
        piste.detach().forEach((element) => element.remove());
      })
      .on(RoomEvent.ParticipantDisconnected, () => {
        if (room.remoteParticipants.size === 0) {
          void room.disconnect();
        }
      })
      // Le réseau du téléphone qui tombe un instant : la salle se reprend d'elle-même, et l'écran le dit.
      .on(RoomEvent.Reconnecting, () => setEtat('reconnexion'))
      .on(RoomEvent.Reconnected, () => setEtat(room.remoteParticipants.size > 0 ? 'en-cours' : 'en-attente'))
      .on(RoomEvent.Disconnected, finir);

    const iceServers = (acces.relais ?? []).map((relais) => ({
      urls: [...relais.adresses],
      username: relais.utilisateur,
      credential: relais.motDePasse,
    }));
    void (async () => {
      try {
        await room.connect(acces.adresseServeur, acces.jeton,
          iceServers.length > 0 ? { rtcConfig: { iceServers } } : undefined);
        setEtat(room.remoteParticipants.size > 0 ? 'en-cours' : 'en-attente');
        await room.localParticipant.setMicrophoneEnabled(true);
        if (acces.appel.avecVideo) {
          await room.localParticipant.setCameraEnabled(true).catch(() => setSansCamera(true));
        }
      } catch {
        setEtat('echec');
      }
    })();

    return () => {
      fini = true;
      void room.disconnect();
      salle.current = null;
    };
  }, [acces, surFin]);

  const basculerLeMicro = () => {
    const suivant = !micro;
    setMicro(suivant);
    void salle.current?.localParticipant.setMicrophoneEnabled(suivant);
  };

  const raccrocher = () => {
    void terminerLAppel(acces.appel.identifiant).catch(() => undefined);
    void salle.current?.disconnect();
  };

  return (
    <View style={styles.salle}>
      <Text style={styles.titre} accessibilityRole="header">Appel avec votre équipe</Text>
      <Text style={styles.etat} accessibilityLiveRegion="polite">{LIBELLES_DE_L_ETAT[etat]}</Text>
      {sansCamera ? (
        <Text style={styles.etat}>Caméra indisponible : l'appel continue en audio.</Text>
      ) : null}
      <div ref={pistes} style={{ display: 'flex', flexWrap: 'wrap', gap: 8, maxWidth: '100%' }} />
      <GrosBouton
        libelle={micro ? 'Couper mon micro' : 'Rétablir mon micro'}
        variante="efface"
        onPress={basculerLeMicro}
      />
      <GrosBouton libelle="Raccrocher" onPress={raccrocher} />
    </View>
  );
}

const LIBELLES_DE_L_ETAT: Record<Etat, string> = {
  connexion: 'Connexion à l’appel…',
  'en-attente': 'En attente de votre équipe…',
  'en-cours': 'Appel en cours',
  reconnexion: 'Reconnexion…',
  echec: 'L’appel n’a pas pu s’établir. Votre équipe vous rappellera.',
};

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
});
