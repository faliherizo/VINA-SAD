import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';

import { Temoin, etatDesEnvois, temoinDes } from '../intervenant/envois';
import { FileDeSaisies } from '../intervenant/file-de-saisies';
import { libellesDesEnvois as libelles } from '../intervenant/libelles-des-envois';
import { theme } from '../theme';

/** Relecture de la file : l'état d'une saisie change sans que l'écran courant le sache (synchronisation de fond). */
const PERIODE_DE_RELECTURE_MS = 5_000;

interface Proprietes {
  readonly file: Pick<FileDeSaisies, 'etats'>;
  readonly suivreLeReseau: (surChangement: (enLigne: boolean) => void) => () => void;
  readonly ouvrir: () => void;
}

/**
 * Le témoin des envois (M10 ①, US-593; Devis 6.9) : sur chaque écran de l'intervenante, une ligne qui dit ce que
 * l'appareil n'a pas encore remis au serveur, et qui ouvre « Envois et hors ligne ». Son état est écrit; la bordure
 * n'en est que le renfort.
 */
export function TemoinDesEnvois({ file, suivreLeReseau, ouvrir }: Proprietes) {
  const [enLigne, setEnLigne] = useState(true);
  const [temoin, setTemoin] = useState<Temoin>({ texte: '…', ton: 'calme' });

  const relire = useCallback(async (reseau: boolean) => {
    try {
      setTemoin(temoinDes(etatDesEnvois(await file.etats(), reseau)));
    } catch {
      // Un coffre illisible un instant ne doit pas faire tomber l'écran : le témoin garde son dernier état.
    }
  }, [file]);

  useEffect(() => suivreLeReseau(setEnLigne), [suivreLeReseau]);

  useEffect(() => {
    void relire(enLigne);
    const minuterie = setInterval(() => void relire(enLigne), PERIODE_DE_RELECTURE_MS);
    return () => clearInterval(minuterie);
  }, [relire, enLigne]);

  const libelle = libelles.temoin(temoin.texte);
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={libelle}
      accessibilityLiveRegion="polite"
      onPress={ouvrir}
      style={({ pressed }) => [styles.temoin, styles[temoin.ton], pressed && styles.presse]}
    >
      <Text style={styles.texte}>{temoin.ton === 'calme' ? '✓ ' : '⚠ '}{libelle}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  temoin: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderBottomWidth: 1,
    borderBottomColor: theme.bordure,
    backgroundColor: theme.surface,
  },
  calme: {},
  attente: { borderLeftWidth: 6, borderLeftColor: theme.vigilance, backgroundColor: theme.vigilanceFond },
  decision: { borderLeftWidth: 6, borderLeftColor: theme.critique, backgroundColor: theme.vigilanceFond },
  presse: { opacity: 0.85 },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
});
