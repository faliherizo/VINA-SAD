import { StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from './GrosBouton';
import type { AccesAUnAppel } from '../services/api';
import { theme } from '../theme';

export interface ProprietesDeLaSalle {
  readonly acces: AccesAUnAppel;
  /** La salle quittée — raccroché ici, ou clos par l'autre côté. */
  readonly surFin: () => void;
}

/**
 * Sur l'application installée, le module média natif n'est pas embarqué (US-633) : la sonnerie n'y offre pas
 * « Répondre », et cette salle ne s'ouvre pas. Si elle s'ouvrait quand même, elle le dirait plutôt que de montrer un
 * écran noir où personne ne parle.
 */
export function SalleDAppel({ surFin }: ProprietesDeLaSalle) {
  return (
    <View style={styles.salle} accessibilityRole="alert">
      <Text style={styles.texte}>
        Répondez depuis votre tablette ou votre ordinateur : cet appareil ne prend pas encore les appels.
      </Text>
      <GrosBouton libelle="Fermer" onPress={surFin} />
    </View>
  );
}

const styles = StyleSheet.create({
  salle: { padding: theme.espace4, gap: theme.espace3, backgroundColor: theme.surfaceAttenuee },
  texte: { fontSize: theme.tailleTexte, color: theme.texte },
});
