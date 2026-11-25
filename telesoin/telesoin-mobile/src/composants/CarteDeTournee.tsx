import { Component, lazy, type ReactNode, Suspense, useState } from 'react';
import { StyleSheet, Text, TurboModuleRegistry, View } from 'react-native';

import { DonneesDeLaCarte } from '../intervenant/carte-de-tournee';
import { libelles } from '../intervenant/libelles';
import { theme } from '../theme';

const CarteMapLibre = lazy(() => import('./CarteMapLibre'));

/** Vrai si le module natif de MapLibre est dans l'application installée (absent d'Expo Go). */
function mapLibreEstInstalle(): boolean {
  return TurboModuleRegistry.get('MLRNMapViewModule') != null;
}

interface Proprietes {
  readonly donnees: DonneesDeLaCarte;
  readonly archive: string;
}

/**
 * La carte de la route du jour (critère 6.4, ADR-0104) : la carte, sa légende et l'attribution. La carte est un
 * complément visuel; elle se présente aux lecteurs d'écran par un résumé, et la liste des visites, plus bas, reste
 * l'alternative complète. Si la carte ne peut pas s'afficher — module natif absent, archive illisible —, elle le dit
 * et la liste demeure.
 */
export function CarteDeTournee({ donnees, archive }: Proprietes) {
  const [echec, setEchec] = useState(false);
  if (echec || !mapLibreEstInstalle()) {
    return <Text style={styles.texte} accessibilityRole="alert">{libelles.carteEchec}</Text>;
  }
  return (
    <View style={styles.bloc}>
      <View accessible accessibilityRole="image" accessibilityLabel={libelles.carteResume}
            importantForAccessibility="yes">
        <View importantForAccessibility="no-hide-descendants" accessibilityElementsHidden style={styles.cadre}>
          <GardeDeLaCarte surEchec={() => setEchec(true)}>
            <Suspense fallback={<View style={styles.attente} />}>
              <CarteMapLibre donnees={donnees} archive={archive} surEchec={() => setEchec(true)} />
            </Suspense>
          </GardeDeLaCarte>
        </View>
      </View>
      <Text style={styles.aide}>{donnees.surLeReseau ? libelles.legendeParLesRues : libelles.legendeEnLigneDroite}</Text>
      <Text style={styles.aide}>{libelles.attribution}</Text>
    </View>
  );
}

/** Une carte qui échoue au chargement ou au rendu ne fait pas tomber l'écran : elle se retire. */
class GardeDeLaCarte extends Component<{ readonly surEchec: () => void; readonly children: ReactNode },
  { readonly echouee: boolean }> {
  override state = { echouee: false };

  static getDerivedStateFromError(): { echouee: boolean } {
    return { echouee: true };
  }

  override componentDidCatch(): void {
    this.props.surEchec();
  }

  override render(): ReactNode {
    return this.state.echouee ? null : this.props.children;
  }
}

const styles = StyleSheet.create({
  bloc: { gap: theme.espace2 },
  cadre: { borderRadius: theme.rayon, overflow: 'hidden', borderWidth: 1, borderColor: theme.bordure },
  attente: { height: 280, backgroundColor: theme.surfaceAttenuee },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  aide: { fontSize: theme.tailleTexte - 4, color: theme.texteAttenue },
});
