import { useEffect, useState } from 'react';
import { StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import {
  chargerMesQuestionsDeRecuperation,
  definirMesQuestionsDeRecuperation,
} from '../services/api';
import { theme } from '../theme';

/**
 * Questions de récupération, rédigées par la personne elle-même.
 *
 * <p><strong>Ce n'est pas un moyen d'entrer dans son compte, et l'écran le dit avant la
 * saisie.</strong> Répondre juste ne déverrouille rien : cela atteste seulement, auprès de la
 * personne de l'établissement qui traitera la demande, que le demandeur savait ce qu'il prétendait
 * savoir. Le dire après la saisie serait un regret ; le dire avant évite qu'on prenne ces questions
 * pour un second mot de passe et qu'on y mette moins de soin.
 *
 * <p>Les questions sont écrites par l'intéressé, jamais choisies dans une liste. Une liste imposée
 * conduit à « nom de jeune fille de votre mère », dont la réponse figure dans un acte d'état civil.
 * L'écran suggère plutôt des exemples, qu'on peut effacer — une suggestion se remplace, une liste
 * ne se discute pas.
 *
 * <p>Les réponses disparaissent de l'écran dès l'enregistrement. Elles sont empreintes côté serveur
 * et ne redescendent jamais ; les laisser affichées les montrerait à qui emprunte le téléphone.
 */

/** Le domaine en exige trois : en deçà, une seule bonne réponse suffirait à gager une demande. */
const MINIMUM = 3;

/**
 * Des exemples, non une liste.
 *
 * <p>Choisis pour ce qu'ils ne sont pas : ni dans un acte d'état civil, ni sur un réseau social,
 * ni devinable par un proche. Ils sont modifiables, et c'est le point.
 */
const SUGGESTIONS = [
  'Le nom de ma première école',
  'Le plat que je cuisine le mieux',
  'La rue où habitait mon meilleur ami d’enfance',
];

export function QuestionsDeRecuperation() {
  const [definies, setDefinies] = useState<boolean | null>(null);
  const [nombre, setNombre] = useState(0);
  const [enRedaction, setEnRedaction] = useState(false);
  const [redactions, setRedactions] = useState(
    SUGGESTIONS.map((enonce) => ({ enonce, reponse: '' })),
  );
  const [enCours, setEnCours] = useState(false);
  const [echec, setEchec] = useState<string | null>(null);
  const [confirme, setConfirme] = useState(false);

  useEffect(() => {
    let vivant = true;
    void (async () => {
      try {
        const etat = await chargerMesQuestionsDeRecuperation();
        if (!vivant) {
          return;
        }
        setDefinies(etat.definies);
        setNombre(etat.nombre);
      } catch {
        // Hors réseau, on ne conclut pas à l'absence : on ne sait simplement pas, et l'écran le dit.
        if (vivant) {
          setDefinies(null);
        }
      }
    })();
    return () => {
      vivant = false;
    };
  }, []);

  const modifier = (rang: number, champ: 'enonce' | 'reponse', valeur: string) => {
    setRedactions((courantes) =>
      courantes.map((redaction, index) =>
        index === rang ? { ...redaction, [champ]: valeur } : redaction,
      ),
    );
    setEchec(null);
  };

  /**
   * Le bouton reste inactif tant que la règle du domaine ne peut pas être satisfaite.
   *
   * <p>Laisser enregistrer pour recevoir un refus fait ressaisir des réponses qu'on vient de taper
   * sur un clavier de téléphone. La règle est celle du serveur, qui tranche seul ; ce contrôle-ci
   * ne fait qu'éviter l'aller-retour.
   */
  const completes = redactions.filter(
    (redaction) => redaction.enonce.trim().length > 0 && redaction.reponse.trim().length >= 3,
  );
  const peutEnregistrer = completes.length >= MINIMUM;

  const enregistrer = async () => {
    setEnCours(true);
    setEchec(null);
    try {
      await definirMesQuestionsDeRecuperation(completes);
      // Les réponses quittent l'écran, et la mémoire de l'application avec.
      setRedactions(SUGGESTIONS.map((enonce) => ({ enonce, reponse: '' })));
      setDefinies(true);
      setNombre(completes.length);
      setEnRedaction(false);
      setConfirme(true);
    } catch (refus) {
      setEchec(refus instanceof Error ? refus.message : "Vos questions n'ont pas été enregistrées.");
    } finally {
      setEnCours(false);
    }
  };

  if (!enRedaction) {
    return (
      <View style={styles.bloc}>
        <Text style={styles.precision}>
          Si vous perdez votre mot de passe, votre établissement vous posera ces questions au
          téléphone pour s'assurer que c'est bien vous. {'\n'}
          <Text style={styles.appui}>
            Y répondre ne rouvre pas votre compte : c'est votre établissement qui le fait, après
            vous avoir reconnue.
          </Text>
        </Text>

        {definies === null ? (
          <Text style={styles.precision}>
            Cette information vient du serveur et n'est pas disponible hors connexion.
          </Text>
        ) : definies ? (
          <Text style={styles.precision}>
            {nombre} question{nombre > 1 ? 's' : ''} enregistrée{nombre > 1 ? 's' : ''}. Vos réponses
            ne sont jamais réaffichées, ici comme ailleurs.
          </Text>
        ) : (
          <Text style={styles.precision}>Vous n'en avez pas encore rédigé.</Text>
        )}

        {confirme ? (
          <Text accessibilityRole="alert" style={styles.confirmation}>
            Vos questions sont enregistrées.
          </Text>
        ) : null}

        <GrosBouton
          libelle={definies ? 'Changer mes questions' : 'Rédiger mes questions'}
          variante="efface"
          onPress={() => {
            setEnRedaction(true);
            setConfirme(false);
          }}
        />
      </View>
    );
  }

  return (
    <View style={styles.bloc}>
      <Text style={styles.precision}>
        Écrivez trois questions dont vous seule connaissez la réponse. Évitez ce qui se trouve sur
        un papier officiel ou que vos proches sauraient.
      </Text>

      {redactions.map((redaction, rang) => (
        <View key={rang} style={styles.question}>
          <Text style={styles.etiquette} nativeID={`etiquette-enonce-${rang}`}>
            Question {rang + 1}
          </Text>
          <TextInput
            accessibilityLabelledBy={`etiquette-enonce-${rang}`}
            accessibilityLabel={`Question ${rang + 1}`}
            style={styles.champ}
            value={redaction.enonce}
            onChangeText={(valeur) => modifier(rang, 'enonce', valeur)}
            autoCorrect={false}
          />

          <Text style={styles.etiquette} nativeID={`etiquette-reponse-${rang}`}>
            Votre réponse
          </Text>
          <TextInput
            accessibilityLabelledBy={`etiquette-reponse-${rang}`}
            accessibilityLabel={`Votre réponse à la question ${rang + 1}`}
            style={styles.champ}
            value={redaction.reponse}
            onChangeText={(valeur) => modifier(rang, 'reponse', valeur)}
            autoCapitalize="none"
            autoCorrect={false}
          />
          {/* La casse et les accents sont ignorés à la vérification : le dire évite qu'on se
              relise dix fois, et qu'on épuise les tentatives sur des variantes. */}
          <Text style={styles.precision}>
            Les majuscules et les accents n'ont pas d'importance.
          </Text>
        </View>
      ))}

      {echec ? (
        <Text accessibilityRole="alert" style={styles.echec}>
          {echec}
        </Text>
      ) : null}

      <GrosBouton
        libelle={enCours ? 'Enregistrement…' : 'Enregistrer mes questions'}
        onPress={() => void enregistrer()}
        desactive={enCours || !peutEnregistrer}
      />
      <GrosBouton
        libelle="Annuler"
        variante="efface"
        onPress={() => {
          setRedactions(SUGGESTIONS.map((enonce) => ({ enonce, reponse: '' })));
          setEnRedaction(false);
          setEchec(null);
        }}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  bloc: {
    gap: theme.espace3,
  },
  question: {
    gap: theme.espace1,
    paddingTop: theme.espace3,
    borderTopWidth: 1,
    borderTopColor: theme.bordure,
  },
  etiquette: {
    fontSize: theme.tailleTexte,
    fontWeight: '600',
    color: theme.texte,
  },
  champ: {
    // Cible confortable : cet écran s'adresse d'abord à des personnes âgées.
    minHeight: theme.cibleMinimale,
    paddingHorizontal: theme.espace3,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
    borderWidth: 1,
    borderColor: theme.bordure,
    borderRadius: theme.rayon,
  },
  precision: {
    fontSize: theme.tailleTexte,
    color: theme.texteAttenue,
  },
  appui: {
    fontWeight: '700',
    color: theme.texte,
  },
  confirmation: {
    fontSize: theme.tailleTexte,
    color: theme.succes,
  },
  echec: {
    fontSize: theme.tailleTexte,
    color: theme.critique,
  },
});
