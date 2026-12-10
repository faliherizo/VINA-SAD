import { ReactNode, useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Ecran } from '../navigation';
import {
  chargerLesQuestionnaires,
  repondreAuQuestionnaire,
} from '../services/api';
import { questionsPosees } from '../local/parcours';
import { QuestionADEmander, QuestionnaireAremplir } from '../services/contrats';
import { theme } from '../theme';


/** Dans « Documents » (US-594, M15), la liste prend le titre de l'onglet et, en tête, le choix de la section. */
interface ProprietesDeLaListe {
  readonly titre?: string;
  readonly entete?: ReactNode;
}

/**
 * Questionnaires à remplir.
 *
 * <p>Une question à la fois, en gros caractères : dérouler vingt questions sur un téléphone conduit
 * à en sauter, et une réponse sautée est une donnée manquante qu'on ne retrouve jamais.
 *
 * <p>Le <strong>parcours s'adapte</strong> : une question de relance apparaît dès que la réponse
 * qui l'appelle est cochée, et disparaît si l'usager se ravise. Poser à tout le monde les mêmes
 * questions est le meilleur moyen qu'un questionnaire ne soit pas rempli.
 */
export function MesQuestionnaires({ titre = 'Questionnaires', entete = null }: ProprietesDeLaListe = {}) {
  const [questionnaires, setQuestionnaires] = useState<readonly QuestionnaireAremplir[]>([]);
  const [ouvert, setOuvert] = useState<string | null>(null);
  const [reponses, setReponses] = useState<Record<string, string>>({});
  const [enEnvoi, setEnEnvoi] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [indisponible, setIndisponible] = useState(false);

  const rafraichir = useCallback(async () => {
    try {
      setQuestionnaires(await chargerLesQuestionnaires());
      setIndisponible(false);
    } catch {
      // Sans réseau, on ne peut pas inventer les questions : l'écran le dit plutôt que d'afficher
      // une liste vide, qui se lirait comme « rien à faire ».
      setIndisponible(true);
    }
  }, []);

  useEffect(() => {
    void rafraichir();
  }, [rafraichir]);

  const questionnaire = questionnaires.find((candidat) => candidat.code === ouvert) ?? null;
  const aPoser = questionnaire ? questionsPosees(questionnaire.questions, reponses) : [];

  const manquantes = aPoser.filter(
    (question) => question.obligatoire && !reponses[question.code],
  );

  const envoyer = async () => {
    if (!questionnaire || manquantes.length > 0) {
      return;
    }
    setEnEnvoi(true);
    try {
      // Seules les réponses aux questions posées sont transmises : le serveur refuse les autres,
      // et il a raison — répondre à une question masquée contredit le parcours.
      const retenues: Record<string, string> = {};
      for (const question of aPoser) {
        const valeur = reponses[question.code];
        if (valeur) {
          retenues[question.code] = valeur;
        }
      }
      await repondreAuQuestionnaire(questionnaire.code, retenues);
      setMessage('Merci, vos réponses sont transmises.');
      setOuvert(null);
      setReponses({});
      await rafraichir();
    } catch {
      setMessage("Vos réponses n'ont pas pu être envoyées. Réessayez quand le réseau sera revenu.");
    } finally {
      setEnEnvoi(false);
    }
  };

  if (questionnaire) {
    // Clé propre à l'écran poussé (US-610) : sans elle, React reprend le défilant de la liste, et l'écran s'ouvre au
    // défilement de la liste — titre et retour hors de l'écran, lecteur d'écran au milieu du contenu.
    return (
      <Ecran key={`questionnaire-${ouvert}`} titre={questionnaire.titre}>
        {aPoser.map((question) => (
          <Question
            key={question.code}
            question={question}
            valeur={reponses[question.code] ?? ''}
            onRepondre={(valeur) =>
              setReponses((precedentes) => ({ ...precedentes, [question.code]: valeur }))
            }
          />
        ))}

        {manquantes.length > 0 ? (
          <Text style={styles.precision}>
            Il reste {manquantes.length} question(s) à répondre.
          </Text>
        ) : null}

        <GrosBouton
          libelle="Envoyer mes réponses"
          onPress={() => void envoyer()}
          enCours={enEnvoi}
          desactive={manquantes.length > 0}
        />
        <GrosBouton
          libelle="Revenir"
          variante="efface"
          onPress={() => {
            setOuvert(null);
            setReponses({});
          }}
        />
      </Ecran>
    );
  }

  return (
    <Ecran titre={titre}>
      {entete}
      {/* Annoncé (US-552) : réussi ou non, l'envoi ramène à la liste, et le lecteur d'écran doit l'entendre. */}
      {message ? <Text style={styles.confirmation} accessibilityRole="alert">{message}</Text> : null}

      {indisponible ? (
        <Text style={styles.precision}>
          Les questionnaires ne sont pas disponibles hors connexion. Ils reviendront dès que le
          réseau sera là.
        </Text>
      ) : questionnaires.length === 0 ? (
        <Text style={styles.precision}>Aucun questionnaire à remplir aujourd'hui.</Text>
      ) : (
        questionnaires.map((candidat) => (
          <View key={candidat.code} style={styles.carte}>
            <Text style={styles.carteTitre}>{candidat.titre}</Text>
            <Text style={styles.precision}>{candidat.questions.length} question(s)</Text>
            <GrosBouton
              libelle="Répondre"
              nomAccessible={`Répondre au questionnaire « ${candidat.titre} »`}
              onPress={() => {
                setOuvert(candidat.code);
                setReponses({});
                setMessage(null);
              }}
            />
          </View>
        ))
      )}
    </Ecran>
  );
}

export function Question({
  question,
  valeur,
  onRepondre,
}: {
  readonly question: QuestionADEmander;
  readonly valeur: string;
  readonly onRepondre: (valeur: string) => void;
}) {
  const options =
    question.type === 'OUI_NON'
      ? [
          { code: 'OUI', libelle: 'Oui' },
          { code: 'NON', libelle: 'Non' },
        ]
      : question.choix;

  return (
    <View style={styles.carte}>
      <Text style={styles.question}>{question.libelle}</Text>
      {question.aide ? <Text style={styles.precision}>{question.aide}</Text> : null}

      {options.length > 0 ? (
        <View style={styles.choix} accessibilityRole="radiogroup">
          {options.map((option) => {
            const retenu = valeur === option.code;
            return (
              <Pressable
                key={option.code}
                accessibilityRole="radio"
                accessibilityState={{ checked: retenu }}
                accessibilityLabel={option.libelle}
                style={[styles.option, retenu && styles.optionRetenue]}
                onPress={() => onRepondre(option.code)}
              >
                <Text style={[styles.optionTexte, retenu && styles.optionTexteRetenu]}>
                  {option.libelle}
                </Text>
              </Pressable>
            );
          })}
        </View>
      ) : (
        <TextInput
          accessibilityLabel={question.libelle}
          style={styles.champ}
          value={valeur}
          onChangeText={onRepondre}
          keyboardType={question.type === 'NUMERIQUE' ? 'decimal-pad' : 'default'}
          multiline={question.type === 'TEXTE'}
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  carte: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace3,
  },
  carteTitre: { fontSize: theme.tailleTexte + 2, fontWeight: '700', color: theme.texte },
  question: { fontSize: theme.tailleTexte + 2, color: theme.texte, fontWeight: '600' },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  confirmation: { fontSize: theme.tailleTexte, color: theme.succes, fontWeight: '600' },
  choix: { gap: theme.espace2 },
  option: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace4,
    borderRadius: theme.rayon,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    backgroundColor: theme.surface,
  },
  optionRetenue: { borderColor: theme.accent, backgroundColor: theme.accent },
  optionTexte: { fontSize: theme.tailleTexte, color: theme.texte },
  optionTexteRetenu: { color: theme.texteInverse, fontWeight: '700' },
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
});
