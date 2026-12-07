import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { theme } from '../theme';
import { MesFiches } from './MesFiches';
import { MesQuestionnaires } from './MesQuestionnaires';

type Section = 'questionnaires' | 'fiches';

const TITRE = 'Mes fiches et questionnaires';

const LIBELLES: Readonly<Record<Section, string>> = {
  questionnaires: 'Questionnaires',
  fiches: 'Fiches d’information',
};

interface Proprietes {
  /** Les sections que le serveur ouvre à cette personne; au moins une, sinon l'onglet n'est pas offert. */
  readonly sections: readonly Section[];
  readonly fichesNonLues: number;
}

/**
 * Documents (M15, US-594; Devis 4.2, 4.3, 3.7) : ce que l'équipe remet, réuni sous un seul onglet pour tenir en six
 * (ADR-0149) — les questionnaires à remplir et les fiches d'information. Un seul niveau : la section se choisit en tête,
 * puis la liste est celle d'avant, inchangée.
 */
export function MesDocuments({ sections, fichesNonLues }: Proprietes) {
  const [choisie, setChoisie] = useState<Section>(sections[0] ?? 'questionnaires');
  const entete = sections.length > 1 ? (
    <View style={styles.choix} accessibilityRole="radiogroup" accessibilityLabel="Section des documents">
      {sections.map((section) => {
        const coche = section === choisie;
        const libelle = section === 'fiches' && fichesNonLues > 0
          ? `${LIBELLES[section]} (${fichesNonLues} à lire)` : LIBELLES[section];
        return (
          <Pressable key={section} accessibilityRole="radio" accessibilityState={{ checked: coche }}
            aria-checked={coche} accessibilityLabel={libelle} style={[styles.option, coche && styles.optionCochee]}
            onPress={() => setChoisie(section)}>
            <Text style={[styles.texte, coche && styles.texteCoche]}>{libelle}</Text>
          </Pressable>
        );
      })}
    </View>
  ) : null;
  return choisie === 'fiches'
    ? <MesFiches titre={TITRE} entete={entete} />
    : <MesQuestionnaires titre={TITRE} entete={entete} />;
}

const styles = StyleSheet.create({
  choix: { flexDirection: 'row', flexWrap: 'wrap', gap: theme.espace2 },
  option: {
    flexGrow: 1,
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordureControle,
    backgroundColor: theme.surface,
  },
  optionCochee: { borderWidth: 3, borderColor: theme.accent },
  texte: { fontSize: theme.tailleTexte, color: theme.texte, textAlign: 'center' },
  texteCoche: { fontWeight: '700', color: theme.accentFort },
});
