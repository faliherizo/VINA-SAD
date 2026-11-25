import { StyleSheet, Text } from 'react-native';

import { DonneesDeLaCarte } from '../intervenant/carte-de-tournee';
import { libelles } from '../intervenant/libelles';
import { theme } from '../theme';

interface Proprietes {
  readonly donnees: DonneesDeLaCarte;
  readonly archive: string;
}

/**
 * Sur le web (export servant aux essais de mise en page), MapLibre Native n'existe pas : la carte de la tournée se
 * retire et le dit, comme sur un appareil sans module natif; la liste des visites demeure (ADR-0104).
 */
export function CarteDeTournee(_proprietes: Proprietes) {
  return <Text style={styles.texte} accessibilityRole="alert">{libelles.carteEchec}</Text>;
}

const styles = StyleSheet.create({
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
});
