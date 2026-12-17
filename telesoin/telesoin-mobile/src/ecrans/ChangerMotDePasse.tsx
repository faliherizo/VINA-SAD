import { useState } from 'react';
import { ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { useContenuBorne } from '../navigation';
import { changerMonMotDePasse } from '../services/api';
import { theme } from '../theme';

/**
 * Changement du mot de passe provisoire.
 *
 * <p>Un compte ouvert par l'établissement, ou dont le mot de passe vient d'être réinitialisé, porte
 * un mot de passe que <strong>quelqu'un d'autre connaît</strong> — celui qui l'a créé. Tant qu'il
 * n'est pas changé, cette personne peut agir au nom du titulaire, et le journal l'imputerait à
 * celui-ci. L'écran est donc bloquant : il n'y a pas de « plus tard ».
 *
 * <p>Il est écrit à part de l'écran de connexion, et non ajouté au bout, parce qu'on y arrive aussi
 * après un redémarrage : quelqu'un qui referme l'application au moment où on le lui demande la
 * rouvrirait sinon avec son mot de passe provisoire, indéfiniment.
 */

interface Proprietes {
  /** Ce qu'on écrit dans le champ « ancien » : provisoire ou non, c'est celui qui a servi à entrer. */
  readonly nomAffichage: string;
  readonly onChange: () => void;
}

/** Douze caractères : la même règle que celle appliquée par le serveur, redite avant le refus. */
const LONGUEUR_MINIMALE = 12;

export function ChangerMotDePasse({ nomAffichage, onChange }: Proprietes) {
  // Bornée et centrée sur tablette ou téléphone couché (Devis 23.6).
  const borne = useContenuBorne();
  const [ancien, setAncien] = useState('');
  const [nouveau, setNouveau] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [enCours, setEnCours] = useState(false);
  const [echec, setEchec] = useState<string | null>(null);

  const identique = nouveau.length > 0 && nouveau === confirmation;
  const assezLong = nouveau.length >= LONGUEUR_MINIMALE;
  const different = nouveau !== ancien;
  const complet = ancien.length > 0 && identique && assezLong && different;

  const enregistrer = async () => {
    setEnCours(true);
    setEchec(null);
    try {
      await changerMonMotDePasse(ancien, nouveau);
      onChange();
    } catch {
      /*
       * Le formulaire reste tel quel. Le vider obligerait à tout ressaisir pour une erreur de
       * frappe sur l'ancien mot de passe — et sur un téléphone, ressaisir douze caractères
       * masqués est exactement ce qui fait renoncer.
       */
      setEchec(
        "Le changement n'a pas abouti. Vérifiez votre mot de passe actuel, puis réessayez.",
      );
    } finally {
      setEnCours(false);
    }
  };

  return (
    <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]} keyboardShouldPersistTaps="handled">
      <Text accessibilityRole="header" style={styles.titre}>
        Choisissez votre mot de passe
      </Text>
      <Text style={styles.precision}>
        Bonjour {nomAffichage}. Celui qui vous a été remis est connu de la personne qui a ouvert
        votre compte. Choisissez-en un que vous seul connaissez.
      </Text>

      <View style={styles.champBloc}>
        <Text style={styles.etiquette} nativeID="etiquette-ancien">
          Le mot de passe qui vous a été remis
        </Text>
        <TextInput
          accessibilityLabelledBy="etiquette-ancien"
          accessibilityLabel="Le mot de passe qui vous a été remis"
          style={styles.champ}
          value={ancien}
          onChangeText={setAncien}
          secureTextEntry
          autoCapitalize="none"
          autoCorrect={false}
          textContentType="password"
        />
      </View>

      <View style={styles.champBloc}>
        <Text style={styles.etiquette} nativeID="etiquette-nouveau">
          Votre nouveau mot de passe
        </Text>
        <TextInput
          accessibilityLabelledBy="etiquette-nouveau"
          accessibilityLabel="Votre nouveau mot de passe"
          style={styles.champ}
          value={nouveau}
          onChangeText={setNouveau}
          secureTextEntry
          autoCapitalize="none"
          autoCorrect={false}
          textContentType="newPassword"
        />
        {/*
          * La règle est dite avant le refus, non après.
          *
          * Un serveur qui répond « trop court » quand on a fini de taper fait recommencer ;
          * l'écrire d'avance fait choisir correctement du premier coup.
          */}
        <Text style={styles.precision}>
          Au moins {LONGUEUR_MINIMALE} caractères.
          {nouveau.length > 0 && !assezLong ? ` Il en manque ${LONGUEUR_MINIMALE - nouveau.length}.` : ''}
        </Text>
      </View>

      <View style={styles.champBloc}>
        <Text style={styles.etiquette} nativeID="etiquette-confirmation">
          Écrivez-le une seconde fois
        </Text>
        <TextInput
          accessibilityLabelledBy="etiquette-confirmation"
          accessibilityLabel="Écrivez votre nouveau mot de passe une seconde fois"
          style={styles.champ}
          value={confirmation}
          onChangeText={setConfirmation}
          secureTextEntry
          autoCapitalize="none"
          autoCorrect={false}
          textContentType="newPassword"
        />
        {confirmation.length > 0 && !identique ? (
          // Signalé pendant la saisie : découvrir la faute après l'envoi ferait tout reprendre,
          // sans savoir lequel des deux champs était le bon.
          // Annoncé poliment (WCAG 4.1.3, US-552) : il paraît pendant la frappe, sans déplacer le focus.
          <Text style={styles.echec} accessibilityLiveRegion="polite">Les deux ne sont pas identiques.</Text>
        ) : null}
      </View>

      {nouveau.length > 0 && !different ? (
        <Text style={styles.echec} accessibilityLiveRegion="polite">
          Le nouveau doit être différent de celui qui vous a été remis.
        </Text>
      ) : null}

      {echec ? (
        <Text style={styles.echec} accessibilityRole="alert">
          {echec}
        </Text>
      ) : null}

      <GrosBouton
        libelle="Enregistrer mon mot de passe"
        enCours={enCours}
        desactive={!complet}
        onPress={() => void enregistrer()}
      />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  ecran: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, gap: theme.espace4 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  champBloc: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  champ: {
    borderWidth: 1,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    padding: theme.espace4,
    fontSize: theme.tailleValeur,
    color: theme.texte,
    backgroundColor: theme.surface,
  },
  echec: { fontSize: theme.tailleTexte, color: theme.urgente },
});
