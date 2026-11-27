import { ActivityIndicator, Pressable, StyleSheet, Text } from 'react-native';

import { theme } from '../theme';

interface Proprietes {
  readonly libelle: string;
  readonly onPress: () => void;
  readonly variante?: 'principal' | 'efface';
  readonly enCours?: boolean;
  readonly desactive?: boolean;
  /**
   * Ce que le lecteur d'écran annonce, quand le libellé seul se répète d'un bouton à l'autre (« Continuer »,
   * « Marquer comme lu ») : l'oreille parcourt souvent la liste des boutons sans le texte qui les entoure.
   */
  readonly nomAccessible?: string;
}

/**
 * Bouton pleine largeur, haut de 56 points.
 *
 * <p>Une seule taille, volontairement : un écran destiné à une personne âgée n'a pas besoin de
 * variations de tailles, il a besoin de cibles que l'on atteint du premier coup.
 */
export function GrosBouton({
  libelle,
  onPress,
  variante = 'principal',
  enCours = false,
  desactive = false,
  nomAccessible,
}: Proprietes) {
  const inactif = desactive || enCours;

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled: inactif, busy: enCours }}
      accessibilityLabel={nomAccessible ?? libelle}
      disabled={inactif}
      onPress={onPress}
      style={({ pressed }) => [
        styles.bouton,
        variante === 'efface' ? styles.efface : styles.principal,
        inactif && styles.inactif,
        pressed && !inactif && styles.presse,
      ]}
    >
      {enCours ? (
        <ActivityIndicator color={variante === 'efface' ? theme.accent : theme.texteInverse} />
      ) : (
        <Text style={[styles.libelle, variante === 'efface' && styles.libelleEfface]}>{libelle}</Text>
      )}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  bouton: {
    minHeight: theme.cibleMinimale,
    borderRadius: theme.rayon,
    borderWidth: 2,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: theme.espace5,
  },
  principal: { backgroundColor: theme.accent, borderColor: theme.accent },
  efface: { backgroundColor: 'transparent', borderColor: theme.bordureControle },
  presse: { backgroundColor: theme.accentFort, borderColor: theme.accentFort },
  inactif: { opacity: 0.55 },
  libelle: { color: theme.texteInverse, fontSize: theme.tailleTexte, fontWeight: '700' },
  libelleEfface: { color: theme.texte },
});
