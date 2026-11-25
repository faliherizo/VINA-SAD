import { Camera, Map, Marker, type StyleSpecification } from '@maplibre/maplibre-react-native';
import { StyleSheet, Text, View } from 'react-native';

import { COULEUR_DU_TRACE, DonneesDeLaCarte, styleDeLaCarte, TEXTE_DU_REPERE } from '../intervenant/carte-de-tournee';

/** Marge autour de l'emprise, en points : le départ et les pastilles ne touchent pas le bord. */
const MARGE = 32;

interface Proprietes {
  readonly donnees: DonneesDeLaCarte;
  readonly archive: string;
  readonly surEchec: () => void;
}

/**
 * Le rendu MapLibre Native de la carte de la tournée (ADR-0104) : le style décrit en entier le fond PMTiles, les voies,
 * le tracé et le départ; les numéros des visites sont des vues posées sur la carte, faute de polices hébergées. Ni
 * logo, ni bouton d'attribution vers un site tiers : l'attribution OpenStreetMap est écrite sous la carte. Chargé à la
 * demande : sans module natif (Expo Go), l'écran garde sa liste.
 */
export default function CarteMapLibre({ donnees, archive, surEchec }: Proprietes) {
  const [ouest, sud, est, nord] = donnees.emprise;
  return (
    <Map
      style={styles.carte}
      mapStyle={styleDeLaCarte(archive, donnees) as unknown as StyleSpecification}
      logo={false}
      attribution={false}
      compass={false}
      touchPitch={false}
      touchRotate={false}
      onDidFailLoadingMap={surEchec}
    >
      <Camera initialViewState={{ bounds: [ouest, sud, est, nord], padding: { top: MARGE, right: MARGE, bottom: MARGE,
        left: MARGE } }} />
      {donnees.reperes.map((repere) => (
        <Marker key={repere.occurrence} id={`visite-${repere.rang}`} lngLat={[repere.position[0], repere.position[1]]}>
          <View style={styles.pastille}>
            <Text style={styles.rang}>{repere.rang}</Text>
          </View>
        </Marker>
      ))}
    </Map>
  );
}

const styles = StyleSheet.create({
  carte: { height: 280, width: '100%' },
  pastille: {
    width: 32,
    height: 32,
    borderRadius: 16,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: COULEUR_DU_TRACE,
    borderWidth: 2,
    borderColor: TEXTE_DU_REPERE,
  },
  rang: { color: TEXTE_DU_REPERE, fontSize: 16, fontWeight: '700' },
});
