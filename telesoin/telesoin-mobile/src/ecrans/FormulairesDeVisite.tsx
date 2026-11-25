import { useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { ContenuDeFormulaire, FormulaireDeTournee } from '../intervenant/contrats';
import { construireFormulaire, libellesDesFormulaires } from '../intervenant/formulaires';
import { questionsPosees } from '../local/parcours';
import { theme } from '../theme';
import { Question } from './MesQuestionnaires';

/**
 * Formulaires de l'intervenant pendant la visite, remplis hors ligne puis mis en file (critères 4.9 et 6.8, ADR-0118).
 * Un formulaire que l'appareil ne sait pas rendre est nommé : la personne sait qu'il reste à remplir en ligne.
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
                <Question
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

const styles = StyleSheet.create({
  bloc: { gap: theme.espace3 },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '700' },
});
