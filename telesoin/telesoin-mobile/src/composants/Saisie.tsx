import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import { theme } from '../theme';

export interface Option {
  readonly id: string;
  readonly libelle: string;
}

interface ProprietesDeChoix {
  readonly titre: string;
  readonly options: readonly Option[];
  readonly valeur: string;
  readonly changer: (valeur: string) => void;
  /** Ce qu'il faut corriger, écrit sous le groupe (WCAG 3.3.1). */
  readonly erreur?: string | null;
  /** Mot ajouté à l'option choisie, écrit et annoncé : l'état ne repose pas sur la puce seule. */
  readonly motChoisi: string;
}

/**
 * Groupe de boutons radio : chaque option est une cible pleine largeur de 56 points, son état est annoncé (rôle
 * `radio`, `aria-checked`) et écrit (puce pleine, mot « choisi »), jamais porté par la seule couleur.
 */
export function ChoixUnique({ titre, options, valeur, changer, erreur, motChoisi }: ProprietesDeChoix) {
  return (
    <View style={styles.bloc} accessibilityRole="radiogroup" accessibilityLabel={titre}>
      <Text style={styles.etiquette}>{titre}</Text>
      {options.map((option) => {
        const choisi = option.id === valeur;
        return (
          <Pressable
            key={option.id}
            accessibilityRole="radio"
            accessibilityState={{ checked: choisi }}
            aria-checked={choisi}
            accessibilityLabel={option.libelle}
            onPress={() => changer(option.id)}
            style={[styles.option, choisi && styles.optionChoisie]}
          >
            <Text style={styles.texte}>
              {choisi ? '◉' : '○'} {option.libelle}
              {choisi ? ` (${motChoisi})` : ''}
            </Text>
          </Pressable>
        );
      })}
      {erreur ? <Text style={styles.erreur} accessibilityRole="alert">{erreur}</Text> : null}
    </View>
  );
}

interface ProprietesDeChamp {
  readonly libelle: string;
  readonly valeur: string;
  readonly changer: (valeur: string) => void;
  readonly multiligne?: boolean;
  readonly numerique?: boolean;
  /** Mot de passe : caché à l'écran, jamais proposé à la correction automatique. */
  readonly secret?: boolean;
  readonly erreur?: string | null;
}

/** Champ de saisie : étiquette visible au-dessus, bord à 3,5:1 (1.4.11), correction écrite dessous. */
export function Champ(
  { libelle, valeur, changer, multiligne = false, numerique = false, secret = false, erreur }: ProprietesDeChamp,
) {
  return (
    <View style={styles.bloc}>
      <Text style={styles.etiquette}>{libelle}</Text>
      <TextInput
        style={[styles.champ, multiligne && styles.champLong, erreur ? styles.champEnErreur : null]}
        value={valeur}
        onChangeText={changer}
        multiline={multiligne}
        keyboardType={numerique ? 'number-pad' : 'default'}
        secureTextEntry={secret}
        autoCorrect={!secret}
        autoCapitalize={secret ? 'none' : 'sentences'}
        accessibilityLabel={libelle}
        aria-invalid={erreur ? true : undefined}
      />
      {erreur ? <Text style={styles.erreur} accessibilityRole="alert">{erreur}</Text> : null}
    </View>
  );
}

interface ProprietesDeCase {
  readonly libelle: string;
  readonly coche: boolean;
  readonly changer: (coche: boolean) => void;
  readonly erreur?: string | null;
}

/** Case à cocher : cible pleine largeur, état annoncé (`checkbox`, `aria-checked`) et écrit (☑ / ☐). */
export function CaseACocher({ libelle, coche, changer, erreur }: ProprietesDeCase) {
  return (
    <View style={styles.bloc}>
      <Pressable
        accessibilityRole="checkbox"
        accessibilityState={{ checked: coche }}
        aria-checked={coche}
        accessibilityLabel={libelle}
        onPress={() => changer(!coche)}
        style={[styles.option, coche && styles.optionChoisie]}
      >
        <Text style={styles.texte}>{coche ? '☑' : '☐'} {libelle}</Text>
      </Pressable>
      {erreur ? <Text style={styles.erreur} accessibilityRole="alert">{erreur}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  bloc: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  option: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordureControle,
    backgroundColor: theme.surface,
  },
  optionChoisie: { borderWidth: 2, borderColor: theme.accent, backgroundColor: theme.surfaceAttenuee },
  champ: {
    minHeight: theme.cibleMinimale,
    borderWidth: 1,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    paddingHorizontal: theme.espace3,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
  },
  champLong: { minHeight: theme.cibleMinimale * 2, textAlignVertical: 'top', paddingTop: theme.espace2 },
  champEnErreur: { borderWidth: 2, borderColor: theme.critique },
  erreur: { fontSize: theme.tailleTexte - 2, color: theme.critique, fontWeight: '700' },
});
