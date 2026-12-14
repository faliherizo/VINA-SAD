import { StyleSheet, View } from 'react-native';

import { CodeQr as Symbole } from '../intervenant/remise-en-personne';

interface Proprietes {
  readonly symbole: Symbole;
  /** Côté d'un module, en points. */
  readonly module: number;
  /** Ce que le lecteur d'écran annonce : le symbole lui-même ne se lit pas. */
  readonly description: string;
}

/**
 * Le code QR dessiné par des vues, rangée par rangée : aucune bibliothèque de dessin native, aucune image écrite sur
 * l'appareil. Noir sur blanc, zone de silence comprise : le contraste maximal que les lecteurs attendent.
 */
export function CodeQr({ symbole, module, description }: Proprietes) {
  return (
    <View accessible accessibilityRole="image" accessibilityLabel={description} aria-label={description}
      style={[styles.cadre, { width: symbole.cote * module, height: symbole.cote * module }]} testID="code-qr">
      {symbole.rangees.map((rangee, indice) => (
        <View key={indice} style={[styles.rangee, { height: module }]} importantForAccessibility="no-hide-descendants">
          {rangee.map((segment, rang) => (
            <View key={rang} style={{ width: segment.longueur * module, height: module,
              backgroundColor: segment.sombre ? NOIR : BLANC }} />
          ))}
        </View>
      ))}
    </View>
  );
}

const NOIR = '#000000';
const BLANC = '#ffffff';

const styles = StyleSheet.create({
  cadre: { backgroundColor: BLANC, alignSelf: 'center' },
  rangee: { flexDirection: 'row' },
});
