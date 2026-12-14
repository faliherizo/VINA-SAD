import { useRef, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from './GrosBouton';
import { CONFIRMATIONS_EN_LIGNE, SIGNATURES_SUR_PLACE_EN_LIGNE } from '../intervenant/en-ligne';
import {
  AvisVinaSign,
  EtatDeLaSession,
  SignatureOuverte,
  abandonnerLaSignature,
  annonceDeLEtat,
  confirmerApresLaSignature,
  etatApresAvis,
  libellesDeLaSignatureSurPlace as libelles,
} from '../intervenant/signature-sur-place';
import { theme } from '../theme';
import { SessionVinaSign } from './SessionVinaSign';

/**
 * La session de signature sur place (critère 7.6, ADR-0209, ADR-0262), à la place du formulaire : l'intervenant
 * remet l'appareil à qui signe. À l'avis « signé » — ou sur « La personne a signé : confirmer », si l'avis ne vient
 * pas —, la confirmation part avec l'enveloppe, que le serveur relit chez VinaSign; un refus, une erreur ou la
 * fermeture abandonnent l'enveloppe, et rien n'est confirmé.
 */
export function FenetreDeSignatureSurPlace({ occurrence, ouverte, signataire, terminer }: {
  readonly occurrence: string;
  readonly ouverte: SignatureOuverte;
  readonly signataire: string;
  readonly terminer: (resultat: { readonly confirme: boolean; readonly message: string }) => void;
}) {
  const [etat, setEtat] = useState<EtatDeLaSession>('session');
  const [enCours, setEnCours] = useState(false);
  // Un seul aboutissement : l'avis « signé » et le bouton ne confirment pas deux fois.
  const fini = useRef(false);

  const confirmer = async () => {
    if (fini.current) {
      return;
    }
    fini.current = true;
    setEtat('signee');
    setEnCours(true);
    terminer(await confirmerApresLaSignature(CONFIRMATIONS_EN_LIGNE, occurrence, ouverte));
  };

  const abandonner = async () => {
    if (fini.current) {
      return;
    }
    fini.current = true;
    terminer({ confirme: false, message: await abandonnerLaSignature(SIGNATURES_SUR_PLACE_EN_LIGNE, occurrence,
      ouverte) });
  };

  const recevoir = (avis: AvisVinaSign) => {
    const suivant = etatApresAvis(avis);
    if (suivant === 'signee') {
      void confirmer();
    } else if (suivant === 'fermee') {
      void abandonner();
    } else {
      setEtat(suivant);
    }
  };

  const annonce = annonceDeLEtat(etat);
  return (
    <View style={styles.bloc}>
      <Text accessibilityRole="header" style={styles.titre}>{libelles.titre}</Text>
      <Text style={styles.texte}>{libelles.consigne(signataire)}</Text>
      {annonce ? <Text style={styles.texteFort} accessibilityRole="alert">{annonce}</Text> : null}
      {etat === 'session' ? <SessionVinaSign session={ouverte.session} titre={libelles.vue} surAvis={recevoir} /> : null}
      {etat === 'session' ? (
        <GrosBouton libelle={libelles.terminer} enCours={enCours} onPress={() => void confirmer()} />
      ) : null}
      <GrosBouton libelle={libelles.fermer} variante="efface" desactive={enCours}
        onPress={() => void abandonner()} />
    </View>
  );
}

const styles = StyleSheet.create({
  bloc: { gap: theme.espace3 },
  titre: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '700' },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
});
