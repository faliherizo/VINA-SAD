import { useState } from 'react';
import { StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { ErreurApi, envoyerUnMessage, poserUneQuestion } from '../services/api';
import { ReponseAssistant } from '../services/contrats';
import { theme } from '../theme';

/**
 * Aide automatisée — section 10.6 de l'avis.
 *
 * <p>Elle répond à ce qu'on se demande en ouvrant l'application : quand est ma prochaine mesure,
 * que disait la fiche qu'on m'a remise. <strong>Rien de clinique.</strong> Dès que la question
 * touche l'état de la personne, l'assistant passe la main à l'équipe — et il a déjà rédigé le
 * message, pour qu'elle n'ait pas à le retaper. C'est le moment précis où quelqu'un renonce, et une
 * question sur un essoufflement qui ne part jamais est exactement celle qu'il fallait recevoir.
 *
 * <p>Aucune conversation n'est conservée : chaque question est indépendante. Un fil gardé
 * deviendrait un second dossier, hors du dossier, que personne ne relirait. Ce qui mérite d'être
 * gardé part à l'équipe par la messagerie.
 */

/** Exemples proposés : ils disent ce que l'assistant sait faire, mieux qu'une explication. */
const EXEMPLES = [
  'Quand est ma prochaine mesure ?',
  "Ai-je quelque chose à faire aujourd'hui ?",
  "Où est la fiche qu'on m'a remise ?",
];

interface Proprietes {
  readonly onFerme: () => void;
  /** Prévient le fil qu'un message vient d'y être déposé, pour qu'il se rafraîchisse. */
  readonly onMessageEnvoye: () => void;
}

export function Assistant({ onFerme, onMessageEnvoye }: Proprietes) {
  const [question, setQuestion] = useState('');
  const [reponse, setReponse] = useState<ReponseAssistant | null>(null);
  const [enCours, setEnCours] = useState(false);
  const [echec, setEchec] = useState<string | null>(null);
  const [transmis, setTransmis] = useState(false);

  const demander = async (posee: string) => {
    if (posee.trim().length === 0) {
      return;
    }
    setEnCours(true);
    setEchec(null);
    setReponse(null);
    setTransmis(false);
    try {
      setReponse(await poserUneQuestion(posee.trim()));
    } catch (erreur) {
      /*
       * L'assistant qui ne répond pas ne doit pas laisser la personne sans issue : le message
       * d'échec dit quoi faire, et l'onglet Messages reste à un geste. Un simple « erreur » la
       * laisserait recommencer indéfiniment.
       *
       * Un refus n'est pas une panne, et c'est la distinction qui compte ici. Le serveur oppose un
       * 403 tant que l'aide automatisée n'a pas été consentie — une décision que la personne prend
       * elle-même, dans l'onglet Santé. Lui annoncer une panne lui cachait la seule chose qu'elle
       * pouvait faire, et elle aurait réessayé sans fin.
       */
      const refusee = erreur instanceof ErreurApi && erreur.statut === 403;
      setEchec(
        refusee
          ? "L'aide automatisée n'est pas activée sur votre dossier. Vous pouvez l'autoriser dans "
            + "l'onglet Santé, ou écrire directement à votre équipe par l'onglet Messages."
          : "L'aide automatisée ne répond pas en ce moment. Votre équipe, elle, reste joignable par "
            + "l'onglet Messages.",
      );
    } finally {
      setEnCours(false);
    }
  };

  const transmettreALEquipe = async (message: string) => {
    setEnCours(true);
    try {
      await envoyerUnMessage(message);
      setTransmis(true);
      onMessageEnvoye();
    } catch {
      setEchec("Le message n'est pas parti. Réessayez lorsque la connexion sera revenue.");
    } finally {
      setEnCours(false);
    }
  };

  return (
    <View style={styles.bloc}>
      <Text style={styles.titre} accessibilityRole="header">
        Une question ?
      </Text>
      <Text style={styles.precision}>
        Je peux vous dire ce qui est attendu de vous et retrouver les fiches que votre équipe vous a
        remises. Pour tout ce qui touche votre santé, c'est votre équipe qui répond — je lui
        transmets votre question.
      </Text>

      <View style={styles.champBloc}>
        <Text style={styles.etiquette} nativeID="etiquette-question">
          Votre question
        </Text>
        <TextInput
          accessibilityLabelledBy="etiquette-question"
          accessibilityLabel="Votre question"
          style={styles.champ}
          value={question}
          onChangeText={setQuestion}
          multiline
          maxLength={500}
        />
      </View>

      <GrosBouton
        libelle="Poser ma question"
        enCours={enCours}
        desactive={question.trim().length === 0}
        onPress={() => void demander(question)}
      />

      {!reponse && !echec ? (
        <View style={styles.exemples}>
          <Text style={styles.exemplesTitre}>Par exemple :</Text>
          {EXEMPLES.map((exemple) => (
            <GrosBouton
              key={exemple}
              libelle={exemple}
              variante="efface"
              onPress={() => {
                setQuestion(exemple);
                void demander(exemple);
              }}
            />
          ))}
        </View>
      ) : null}

      {echec ? (
        <Text style={styles.echec} accessibilityRole="alert">
          {echec}
        </Text>
      ) : null}

      {reponse ? (
        <View style={styles.reponse} accessibilityRole="alert" accessibilityLiveRegion="polite">
          <Text style={styles.reponseTexte}>{reponse.texte}</Text>

          {reponse.sources.length > 0 ? (
            // Citer sa source n'est pas une formalité : c'est ce qui permet de vérifier, et ce qui
            // distingue une réponse tirée du dossier d'une réponse tirée d'ailleurs.
            <Text style={styles.source}>
              D'après {reponse.sources.join(', ')}.
            </Text>
          ) : null}

          {reponse.orienteVersLEquipe && reponse.messageProposeALEquipe ? (
            <View style={styles.transmission}>
              <Text style={styles.source}>
                {reponse.motifDOrientation
                  ? `Motif : ${reponse.motifDOrientation}.`
                  : ''}
              </Text>
              <Text style={styles.etiquette}>Message qui sera envoyé :</Text>
              <Text style={styles.messagePropose}>{reponse.messageProposeALEquipe}</Text>

              {transmis ? (
                <Text style={styles.confirmation}>
                  Votre message est parti. Votre équipe le lira et vous répondra dans l'onglet
                  Messages.
                </Text>
              ) : (
                <GrosBouton
                  libelle="Transmettre à mon équipe"
                  enCours={enCours}
                  onPress={() => void transmettreALEquipe(reponse.messageProposeALEquipe ?? '')}
                />
              )}
            </View>
          ) : null}

          {/* La provenance est dite à côté du texte, non dans une mention que personne ne lit. */}
          <Text style={styles.signature}>{reponse.signature}</Text>
        </View>
      ) : null}

      <GrosBouton libelle="Fermer" variante="efface" onPress={onFerme} />
    </View>
  );
}

const styles = StyleSheet.create({
  bloc: { padding: theme.espace4, gap: theme.espace4 },
  titre: { fontSize: theme.tailleTexte + 4, fontWeight: '700', color: theme.texte },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  champBloc: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  champ: {
    borderWidth: 1,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    padding: theme.espace4,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
    minHeight: 96,
    textAlignVertical: 'top',
  },
  exemples: { gap: theme.espace2 },
  exemplesTitre: { fontSize: theme.tailleTexte, color: theme.texteAttenue },
  reponse: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderLeftWidth: 4,
    borderLeftColor: theme.accent,
    padding: theme.espace4,
    gap: theme.espace3,
  },
  reponseTexte: { fontSize: theme.tailleTexte, color: theme.texte },
  source: { fontSize: theme.tailleTexte - 3, color: theme.texteAttenue },
  transmission: {
    gap: theme.espace2,
    paddingTop: theme.espace3,
    borderTopWidth: 1,
    borderTopColor: theme.bordure,
  },
  messagePropose: {
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surfaceAttenuee,
    borderRadius: theme.rayon,
    padding: theme.espace3,
  },
  confirmation: { fontSize: theme.tailleTexte, color: theme.succes },
  signature: { fontSize: theme.tailleTexte - 4, color: theme.texteDiscret },
  echec: { fontSize: theme.tailleTexte, color: theme.urgente },
});
