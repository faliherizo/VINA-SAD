import { useState } from 'react';
import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { ContenuDeFormulaire, FormulaireDeTournee, QuestionDeTournee } from '../intervenant/contrats';
import { basculerUnChoix, codesChoisis, construireFormulaire, libellesDesFormulaires } from '../intervenant/formulaires';
import { questionsPosees } from '../local/parcours';
import { theme } from '../theme';
import { Question } from './MesQuestionnaires';

/**
 * Formulaires de l'intervenant pendant la visite, remplis hors ligne puis mis en file (critères 4.9 et 6.8, ADR-0118).
 * Un formulaire que l'appareil ne sait pas rendre est nommé : la personne sait qu'il reste à remplir en ligne. Dates et
 * choix multiples se saisissent ici depuis ADR-0129; les autres types sont rendus comme dans l'espace de l'usager.
 */
interface Proprietes {
  readonly formulaires: readonly FormulaireDeTournee[];
  readonly mettreEnFile: (contenu: ContenuDeFormulaire) => Promise<void>;
}

export function FormulairesDeVisite({ formulaires, mettreEnFile }: Proprietes) {
  const [ouvert, setOuvert] = useState<string | null>(null);
  const [reponses, setReponses] = useState<Record<string, string>>({});
  const [erreur, setErreur] = useState<string | null>(null);
  const [enCours, setEnCours] = useState(false);

  const basculer = (code: string | null) => {
    setOuvert(code);
    setReponses({});
    setErreur(null);
  };

  const envoyer = async (formulaire: FormulaireDeTournee) => {
    const construit = construireFormulaire(formulaire, reponses);
    if ('erreur' in construit) {
      setErreur(construit.erreur);
      return;
    }
    setEnCours(true);
    try {
      await mettreEnFile(construit.contenu);
      basculer(null);
    } catch (echec) {
      setErreur(echec instanceof Error ? echec.message : String(echec));
    } finally {
      setEnCours(false);
    }
  };

  return (
    <View style={styles.bloc}>
      <Text accessibilityRole="header" style={styles.texteFort}>{libellesDesFormulaires.titre}</Text>
      {formulaires.length === 0 ? <Text style={styles.texte}>{libellesDesFormulaires.aucun}</Text> : null}
      {formulaires.map((formulaire) => (
        <View key={formulaire.code} style={styles.bloc}>
          {formulaire.remplissable ? (
            <GrosBouton
              libelle={formulaire.titre}
              variante="efface"
              onPress={() => basculer(ouvert === formulaire.code ? null : formulaire.code)}
            />
          ) : <Text style={styles.texte}>{`${formulaire.titre} — ${libellesDesFormulaires.enLigneSeulement}`}</Text>}
          {ouvert === formulaire.code ? (
            <>
              {questionsPosees(formulaire.questions, reponses).map((question) => (
                <QuestionDeLaVisite
                  key={question.code}
                  question={question}
                  valeur={reponses[question.code] ?? ''}
                  onRepondre={(valeur) => setReponses((actuelles) => ({ ...actuelles, [question.code]: valeur }))}
                />
              ))}
              <GrosBouton libelle={libellesDesFormulaires.mettreEnFile} enCours={enCours}
                onPress={() => void envoyer(formulaire)} />
              {erreur ? <Text style={styles.texteFort} accessibilityRole="alert">{erreur}</Text> : null}
            </>
          ) : null}
        </View>
      ))}
    </View>
  );
}

interface ProprietesDeQuestion {
  readonly question: QuestionDeTournee;
  readonly valeur: string;
  readonly onRepondre: (valeur: string) => void;
}

/** Une question de la visite : date et choix multiple ici, les autres par le rendu commun. */
function QuestionDeLaVisite({ question, valeur, onRepondre }: ProprietesDeQuestion) {
  if (question.type === 'DATE') {
    return (
      <View style={styles.carte}>
        <Text style={styles.texteFort}>{question.libelle}</Text>
        <Text style={styles.texte}>{question.aide ?? libellesDesFormulaires.formatDeDate}</Text>
        <TextInput
          accessibilityLabel={question.libelle}
          accessibilityHint={libellesDesFormulaires.formatDeDate}
          style={styles.champ}
          value={valeur}
          onChangeText={onRepondre}
          keyboardType="numbers-and-punctuation"
          autoCorrect={false}
          maxLength={10}
        />
      </View>
    );
  }
  if (question.type === 'CHOIX_MULTIPLE') {
    const coches = new Set(codesChoisis(valeur));
    return (
      <View style={styles.carte}>
        <Text style={styles.texteFort}>{question.libelle}</Text>
        <Text style={styles.texte}>{question.aide ?? libellesDesFormulaires.plusieursChoix}</Text>
        {question.choix.map((option) => (
          <Pressable
            key={option.code}
            accessibilityRole="checkbox"
            accessibilityState={{ checked: coches.has(option.code) }}
            accessibilityLabel={option.libelle}
            style={[styles.option, coches.has(option.code) && styles.optionCochee]}
            onPress={() => onRepondre(basculerUnChoix(valeur, option.code, question.choix))}
          >
            <Text style={[styles.texte, coches.has(option.code) && styles.texteCoche]}>
              {`${coches.has(option.code) ? '☑' : '☐'} ${option.libelle}`}
            </Text>
          </Pressable>
        ))}
      </View>
    );
  }
  return <Question question={{ ...question, type: question.type }} valeur={valeur} onRepondre={onRepondre} />;
}

const styles = StyleSheet.create({
  bloc: { gap: theme.espace3 },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '700' },
  carte: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace3,
  },
  champ: {
    minHeight: theme.cibleMinimale,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    paddingHorizontal: theme.espace4,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
  },
  option: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace4,
    borderRadius: theme.rayon,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    backgroundColor: theme.surface,
  },
  optionCochee: { borderColor: theme.accent, backgroundColor: theme.accent },
  texteCoche: { color: theme.texteInverse, fontWeight: '700' },
});
