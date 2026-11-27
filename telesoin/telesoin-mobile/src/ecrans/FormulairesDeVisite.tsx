import { useState } from 'react';
import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import {
  ContenuDeFormulaire, FormulaireDeTournee, QuestionDeTournee, SectionDeTournee,
} from '../intervenant/contrats';
import {
  ajouterUneLigne, basculerUnChoix, codesChoisis, construireFormulaire, etatSurCetAppareil, evaluerLaVisite,
  exigeLeLangage, libellesDesFormulaires, questionsDeLaSection, retirerLaDerniereLigne,
} from '../intervenant/formulaires';
import { Evaluation } from '../intervenant/langage/evaluation';
import { questionsPosees } from '../local/parcours';
import { theme } from '../theme';
import { Question } from './MesQuestionnaires';

/**
 * Formulaires de l'intervenant pendant la visite, remplis hors ligne puis mis en file (critères 4.9 et 6.8, ADR-0118).
 * Un formulaire que l'appareil ne sait pas rendre est nommé : la personne sait qu'il reste à remplir en ligne, ou que
 * l'application est à mettre à jour. Dates et choix multiples se saisissent ici depuis ADR-0129; calculs affichés en
 * direct, sections répétées, conditions et validations croisées depuis ADR-0140, évalués par le langage de l'appareil.
 */
interface Proprietes {
  readonly formulaires: readonly FormulaireDeTournee[];
  /** Date du jour de l'établissement, en jours depuis le 1970-01-01 : ce que lit `aujourdhui()`. */
  readonly aujourdhui: number;
  readonly mettreEnFile: (contenu: ContenuDeFormulaire) => Promise<void>;
}

type Reponses = Readonly<Record<string, string>>;

export function FormulairesDeVisite({ formulaires, aujourdhui, mettreEnFile }: Proprietes) {
  const [ouvert, setOuvert] = useState<string | null>(null);
  const [reponses, setReponses] = useState<Reponses>({});
  const [erreur, setErreur] = useState<string | null>(null);
  const [enCours, setEnCours] = useState(false);

  const basculer = (code: string | null) => {
    setOuvert(code);
    setReponses({});
    setErreur(null);
  };

  const envoyer = async (formulaire: FormulaireDeTournee) => {
    const construit = construireFormulaire(formulaire, reponses, aujourdhui);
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
          <EnTeteDuFormulaire formulaire={formulaire}
            onPress={() => basculer(ouvert === formulaire.code ? null : formulaire.code)} />
          {ouvert === formulaire.code ? (
            <>
              {exigeLeLangage(formulaire) ? (
                <QuestionsEvaluees formulaire={formulaire} reponses={reponses} aujourdhui={aujourdhui}
                  onChanger={setReponses} />
              ) : questionsPosees(formulaire.questions, reponses).map((question) => (
                <QuestionDeLaVisite key={question.code} question={question} valeur={reponses[question.code] ?? ''}
                  onRepondre={(valeur) => setReponses((actuelles) => ({ ...actuelles, [question.code]: valeur }))} />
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

function EnTeteDuFormulaire({ formulaire, onPress }: { readonly formulaire: FormulaireDeTournee; readonly onPress: () => void }) {
  const etat = etatSurCetAppareil(formulaire);
  if (etat === 'remplissable') {
    return <GrosBouton libelle={formulaire.titre} variante="efface" onPress={onPress} />;
  }
  const motif = etat === 'aMettreAJour' ? libellesDesFormulaires.aMettreAJour : libellesDesFormulaires.enLigneSeulement;
  return <Text style={styles.texte}>{`${formulaire.titre} — ${motif}`}</Text>;
}

interface ProprietesEvaluees {
  readonly formulaire: FormulaireDeTournee;
  readonly reponses: Reponses;
  readonly aujourdhui: number;
  readonly onChanger: (changer: (actuelles: Reponses) => Reponses) => void;
}

/** Un bloc à rendre : une question hors groupe répétable, ou tout un groupe. */
type Bloc = { readonly question: QuestionDeTournee } | { readonly groupe: SectionDeTournee };

function blocsDe(formulaire: FormulaireDeTournee): readonly Bloc[] {
  const groupes = new Map((formulaire.sections ?? []).filter((section) => section.repetable)
    .map((section) => [section.code, section]));
  const blocs: Bloc[] = [];
  for (const question of formulaire.questions) {
    const groupe = question.section ? groupes.get(question.section) : undefined;
    if (!groupe) {
      blocs.push({ question });
    } else if (!blocs.some((bloc) => 'groupe' in bloc && bloc.groupe.code === groupe.code)) {
      blocs.push({ groupe });
    }
  }
  return blocs;
}

/** Un formulaire à expressions : réévalué à chaque frappe, comme le serveur le fera au rejeu. */
function QuestionsEvaluees({ formulaire, reponses, aujourdhui, onChanger }: ProprietesEvaluees) {
  const evaluation = evaluerLaVisite(formulaire, reponses, aujourdhui);
  const repondre = (cle: string) => (valeur: string) => onChanger((actuelles) => ({ ...actuelles, [cle]: valeur }));
  return (
    <>
      {blocsDe(formulaire).map((bloc) => ('groupe' in bloc ? (
        <GroupeRepetable key={bloc.groupe.code} formulaire={formulaire} groupe={bloc.groupe} reponses={reponses}
          evaluation={evaluation} repondre={repondre} onChanger={onChanger} />
      ) : (
        <QuestionEvaluee key={bloc.question.code} question={bloc.question} cle={bloc.question.code}
          reponses={reponses} evaluation={evaluation} repondre={repondre} />
      )))}
    </>
  );
}

interface ProprietesDuGroupe {
  readonly formulaire: FormulaireDeTournee;
  readonly groupe: SectionDeTournee;
  readonly reponses: Reponses;
  readonly evaluation: Evaluation;
  readonly repondre: (cle: string) => (valeur: string) => void;
  readonly onChanger: ProprietesEvaluees['onChanger'];
}

function GroupeRepetable({ formulaire, groupe, reponses, evaluation, repondre, onChanger }: ProprietesDuGroupe) {
  const lignes = evaluation.occurrences[groupe.code] ?? 0;
  const rangs = Array.from({ length: lignes }, (_, index) => index + 1);
  return (
    <View style={styles.carte}>
      <Text accessibilityRole="header" style={styles.texteFort}>{groupe.libelle}</Text>
      {rangs.map((rang) => (
        <View key={rang} style={styles.bloc}>
          <Text style={styles.texteFort}>{libellesDesFormulaires.ligne(rang)}</Text>
          {questionsDeLaSection(formulaire, groupe.code).map((question) => (
            <QuestionEvaluee key={question.code} question={question} cle={`${question.code}[${rang}]`}
              reponses={reponses} evaluation={evaluation} repondre={repondre} />
          ))}
        </View>
      ))}
      {lignes < groupe.maximum ? <GrosBouton libelle={libellesDesFormulaires.ajouterUneLigne} variante="efface"
        onPress={() => onChanger((actuelles) => ajouterUneLigne(formulaire, groupe, actuelles, lignes))} /> : null}
      {lignes > 0 ? <GrosBouton libelle={libellesDesFormulaires.retirerLaLigne} variante="efface"
        onPress={() => onChanger((actuelles) => retirerLaDerniereLigne(formulaire, groupe, actuelles, lignes))} />
        : null}
    </View>
  );
}

interface ProprietesDeLaQuestionEvaluee {
  readonly question: QuestionDeTournee;
  readonly cle: string;
  readonly reponses: Reponses;
  readonly evaluation: Evaluation;
  readonly repondre: (cle: string) => (valeur: string) => void;
}

/** Une question posée, avec ce que l'évaluation en dit sous elle : validation croisée fausse, réponse illisible. */
function QuestionEvaluee({ question, cle, reponses, evaluation, repondre }: ProprietesDeLaQuestionEvaluee) {
  if (!evaluation.posees.includes(cle)) {
    return null;
  }
  const messages = evaluation.anomalies.filter((anomalie) => anomalie.cle === cle
    && (anomalie.nature === 'VALIDATION' || anomalie.nature === 'IRRECEVABLE')).map((anomalie) => anomalie.message);
  return (
    <View style={styles.bloc}>
      <QuestionDeLaVisite question={question} valeur={reponses[cle] ?? ''} onRepondre={repondre(cle)}
        valeurCalculee={evaluation.calculs[cle]} />
      {messages.length > 0 ? (
        <Text style={styles.avertissement} accessibilityLiveRegion="polite">{messages.join(' ')}</Text>
      ) : null}
    </View>
  );
}

interface ProprietesDeQuestion {
  readonly question: QuestionDeTournee;
  readonly valeur: string;
  readonly onRepondre: (valeur: string) => void;
  /** La valeur écrite d'une question calculée; vide quand le calcul est encore inconnu. */
  readonly valeurCalculee?: string;
}

/** Une question de la visite : calcul, date et choix multiple ici, les autres par le rendu commun. */
function QuestionDeLaVisite({ question, valeur, onRepondre, valeurCalculee }: ProprietesDeQuestion) {
  if (question.type === 'CALCUL') {
    return (
      <View style={styles.carte} accessible accessibilityLabel={`${question.libelle} : ${valeurCalculee
        || libellesDesFormulaires.calculInconnu}`}>
        <Text style={styles.texteFort}>{question.libelle}</Text>
        <Text style={styles.valeurCalculee} accessibilityLiveRegion="polite">
          {valeurCalculee || libellesDesFormulaires.calculInconnu}
        </Text>
        <Text style={styles.texte}>{question.aide ?? libellesDesFormulaires.calcule}</Text>
      </View>
    );
  }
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
  valeurCalculee: { fontSize: theme.tailleValeur, color: theme.texte, fontWeight: '700' },
  avertissement: {
    fontSize: theme.tailleTexte - 2,
    color: theme.texte,
    backgroundColor: theme.vigilanceFond,
    borderLeftWidth: 4,
    borderLeftColor: theme.vigilance,
    padding: theme.espace3,
  },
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
