import { useEffect, useState } from 'react';
import { AppState, StyleSheet, Text, View, useWindowDimensions } from 'react-native';

import { CodeQr } from '../composants/CodeQr';
import { GrosBouton } from '../composants/GrosBouton';
import { PORTAIL_EN_LIGNE } from '../intervenant/en-ligne';
import { echeanceDite, langueDeLaRemise, libellesDeLaRemise } from '../intervenant/libelles-de-la-remise';
import { RemiseMontree, effacerEnQuittant, remettreEnPersonne, tailleDuModule } from '../intervenant/remise-en-personne';
import { racineDeLaPlateforme } from '../services/api';
import { theme } from '../theme';

/**
 * « Remettre l'invitation au portail en personne » (US-644, ADR-0265), dans la fiche de la visite : l'intervenante
 * émet l'invitation de l'usager et lui montre une seule fois le code QR du lien et le code de remise. Tout vit dans
 * l'état de ce composant : rien n'est écrit sur l'appareil, et tout s'efface à « Invitation remise », en quittant la
 * fiche ou dès que l'application passe en arrière-plan. Hors ligne, l'action ne s'offre pas, et l'écran dit pourquoi.
 */

interface Proprietes {
  readonly usager: string;
  /** Dit l'état du réseau, puis chacun de ses changements; rend de quoi arrêter l'écoute. */
  readonly suivreLeReseau: (surChangement: (enLigne: boolean) => void) => () => void;
  readonly fuseau?: string;
}

const LANGUE = langueDeLaRemise(Intl.DateTimeFormat().resolvedOptions().locale);
const L = libellesDeLaRemise(LANGUE);

export function RemiseEnPersonne({ usager, suivreLeReseau, fuseau }: Proprietes) {
  const [enLigne, setEnLigne] = useState(true);
  const [enCours, setEnCours] = useState(false);
  const [montree, setMontree] = useState<RemiseMontree | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const largeur = useWindowDimensions().width;

  useEffect(() => suivreLeReseau(setEnLigne), [suivreLeReseau]);

  // L'aperçu des applications récentes ne doit pas garder le code : il s'efface dès qu'on quitte le premier plan.
  useEffect(() => {
    const abonnement = AppState.addEventListener('change', (etat) => {
      if (effacerEnQuittant(etat)) setMontree(null);
    });
    return () => abonnement.remove();
  }, []);

  const remettre = async () => {
    setEnCours(true);
    setMessage(null);
    const issue = await remettreEnPersonne({ portail: PORTAIL_EN_LIGNE, racine: racineDeLaPlateforme(), langue: LANGUE },
      usager);
    setEnCours(false);
    if ('erreur' in issue) {
      setMessage(issue.erreur);
      return;
    }
    setMontree(issue.montree);
  };

  if (montree) {
    return (
      <View style={styles.bloc} testID="remise-en-personne">
        <Text accessibilityRole="header" style={styles.titre}>{L.titre}</Text>
        <View style={styles.avis} accessibilityRole="alert">
          <Text style={styles.texteFort}>{L.uneSeuleFois}</Text>
        </View>
        {montree.reemise ? <Text style={styles.texte}>{L.reemise}</Text> : null}
        <Text style={styles.texte}>{L.consigne}</Text>
        <CodeQr symbole={montree.codeQr} module={tailleDuModule(montree.codeQr.cote, largeur - 96)}
          description={L.alternativeQr} />
        <Text style={styles.etiquette}>{L.code}</Text>
        <Text style={styles.code} selectable={false}>
          {montree.code}
        </Text>
        <Text style={styles.etiquette}>{L.lien}</Text>
        <Text style={styles.lien} selectable={false}>{montree.lien}</Text>
        <Text style={styles.texte}>{L.echeance(echeanceDite(montree.echeance, LANGUE, fuseau))}</Text>
        <GrosBouton libelle={L.remiseFaite} onPress={() => {
          setMontree(null);
          setMessage(L.retiree);
        }} />
      </View>
    );
  }

  return (
    <View style={styles.bloc} testID="remise-en-personne">
      <Text accessibilityRole="header" style={styles.titre}>{L.titre}</Text>
      <Text style={styles.texte}>{L.explication}</Text>
      {enLigne ? (
        <GrosBouton libelle={L.remettre} variante="efface" enCours={enCours} onPress={() => void remettre()} />
      ) : (
        <Text style={styles.texteFort} accessibilityLiveRegion="polite">{L.horsLigne}</Text>
      )}
      {message ? <Text style={styles.texte} accessibilityRole="alert">{message}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  bloc: {
    gap: theme.espace3,
    padding: theme.espace3,
    borderWidth: 1,
    borderColor: theme.bordure,
    borderRadius: theme.rayon,
    backgroundColor: theme.surface,
  },
  titre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte - 2, fontWeight: '700', color: theme.texte },
  avis: {
    padding: theme.espace3,
    borderWidth: 2,
    borderColor: theme.vigilance,
    borderRadius: theme.rayon,
    backgroundColor: theme.vigilanceFond,
  },
  etiquette: { fontSize: theme.tailleTexte - 4, color: theme.texteAttenue },
  code: { fontSize: theme.tailleValeur, fontWeight: '700', letterSpacing: 4, color: theme.texte },
  lien: { fontSize: theme.tailleTexte - 4, color: theme.texte, fontFamily: 'monospace' },
});
