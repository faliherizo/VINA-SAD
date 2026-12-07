import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Champ } from '../composants/Saisie';
import {
  DiscussionDEquipe,
  FilDEchange,
  PortDesEchanges,
  RangementDesReponses,
  envoyerLesReponsesEnAttente,
  envoyerOuGarder,
  preparerLeMessage,
  rangerLesDiscussions,
  reponsesEnAttente,
} from '../intervenant/echanges';
import {
  correctionDuMessage,
  enTeteDuMessage,
  libellesDesEchanges as libelles,
  phraseDeLEnvoi,
  phraseDuBilan,
  resumeDeLaDiscussion,
} from '../intervenant/libelles-des-echanges';
import { Ecran } from '../navigation';
import { theme } from '../theme';

interface Proprietes {
  readonly port: PortDesEchanges;
  /** Le coffre de la tournée : la réponse écrite sans réseau y attend, chiffrée. */
  readonly coffre: RangementDesReponses;
  readonly horloge?: () => Date;
}

type Liste = readonly DiscussionDEquipe[] | 'chargement' | 'echec';

/**
 * Messages de l'équipe (M09, US-592; Devis 10.1, 6.5) : les fils de la personne, non lus en tête, et la réponse. Sans
 * réseau, la réponse attend au coffre et l'écran le dit; elle part à la prochaine ouverture avec réseau.
 */
export function MessagesDeLEquipe({ port, coffre, horloge = () => new Date() }: Proprietes) {
  const [liste, setListe] = useState<Liste>('chargement');
  const [ouvert, setOuvert] = useState<DiscussionDEquipe | null>(null);
  const [bilan, setBilan] = useState<string | null>(null);
  const [enAttente, setEnAttente] = useState(0);

  const charger = useCallback(async () => {
    setListe('chargement');
    const envoi = await envoyerLesReponsesEnAttente(port, coffre);
    setBilan(phraseDuBilan(envoi));
    setEnAttente(envoi.enAttente);
    try {
      setListe(rangerLesDiscussions((await port.discussions()).discussions));
    } catch {
      setListe('echec');
    }
  }, [port, coffre]);

  useEffect(() => {
    void charger();
  }, [charger]);

  const temoin = enAttente > 0
    ? <Text style={styles.avertissement} accessibilityRole="alert">{libelles.enAttente(enAttente)}</Text>
    : null;

  if (ouvert) {
    return (
      <Ecran titre={ouvert.nom}>
        <GrosBouton libelle={libelles.retour} variante="efface" onPress={() => {
          setOuvert(null);
          void charger();
        }} />
        {temoin}
        <Fil discussion={ouvert} port={port} coffre={coffre} horloge={horloge}
          mettreEnAttente={async () => setEnAttente((await reponsesEnAttente(coffre)).length)} />
      </Ecran>
    );
  }
  return (
    <Ecran titre={libelles.titre}>
      <Text style={styles.rappel}>{libelles.rappel}</Text>
      {temoin}
      {bilan ? <Text style={styles.texte} accessibilityRole="alert">{bilan}</Text> : null}
      {liste === 'chargement' ? <Text style={styles.texte}>{libelles.chargement}</Text> : null}
      {liste === 'echec' ? (
        <View style={styles.carte}>
          <Text style={styles.alerte} accessibilityRole="alert">{libelles.echec}</Text>
          <GrosBouton libelle={libelles.reessayer} onPress={() => void charger()} />
        </View>
      ) : null}
      {Array.isArray(liste) && liste.length === 0 ? <Text style={styles.texte}>{libelles.aucun}</Text> : null}
      {Array.isArray(liste) ? liste.map((discussion) => (
        <Pressable
          key={discussion.identifiant}
          accessibilityRole="button"
          accessibilityLabel={libelles.ouvrir(discussion.nom, discussion.nonLus)}
          onPress={() => setOuvert(discussion)}
          style={({ pressed }) => [styles.carte, discussion.nonLus > 0 && styles.nonLu, pressed && styles.presse]}
        >
          <Text style={styles.titreDeCarte}>{discussion.nom}</Text>
          <Text style={styles.discret}>{resumeDeLaDiscussion(discussion, horloge())}</Text>
        </Pressable>
      )) : null}
    </Ecran>
  );
}

interface ProprietesDuFil {
  readonly discussion: DiscussionDEquipe;
  readonly port: PortDesEchanges;
  readonly coffre: RangementDesReponses;
  readonly horloge: () => Date;
  readonly mettreEnAttente: () => Promise<void>;
}

function Fil({ discussion, port, coffre, horloge, mettreEnAttente }: ProprietesDuFil) {
  const [fil, setFil] = useState<FilDEchange | 'chargement' | 'echec'>('chargement');
  const [reponse, setReponse] = useState('');
  const [correction, setCorrection] = useState<string | null>(null);
  const [issue, setIssue] = useState<string | null>(null);
  const [enCours, setEnCours] = useState(false);

  const lire = useCallback(async () => {
    try {
      setFil(await port.fil(discussion.identifiant));
      // Lu une fois affiché : un échec ici ne doit pas empêcher de lire.
      await port.marquerLu(discussion.identifiant).catch(() => undefined);
    } catch {
      setFil('echec');
    }
  }, [port, discussion.identifiant]);

  useEffect(() => {
    void lire();
  }, [lire]);

  const envoyer = async () => {
    setIssue(null);
    const verdict = preparerLeMessage(reponse);
    if (!verdict.valide) {
      setCorrection(correctionDuMessage[verdict.raison]);
      return;
    }
    setCorrection(null);
    setEnCours(true);
    const resultat = await envoyerOuGarder(port, coffre, {
      fil: discussion.identifiant, texte: verdict.texte, ecriteLe: horloge().toISOString(),
    });
    setEnCours(false);
    setIssue(phraseDeLEnvoi(resultat));
    if (resultat === 'refuse') {
      return;
    }
    setReponse('');
    if (resultat === 'envoye') {
      await lire();
    } else {
      await mettreEnAttente();
    }
  };

  if (fil === 'chargement') {
    return <Text style={styles.texte}>{libelles.chargement}</Text>;
  }
  if (fil === 'echec') {
    return (
      <View style={styles.carte}>
        <Text style={styles.alerte} accessibilityRole="alert">{libelles.echec}</Text>
        <GrosBouton libelle={libelles.reessayer} onPress={() => void lire()} />
      </View>
    );
  }
  return (
    <View style={styles.fil}>
      {fil.messages.length === 0 ? <Text style={styles.texte}>{libelles.aucunMessage}</Text> : null}
      {fil.messages.map((message) => (
        <View key={message.identifiant} style={[styles.message, message.auteur === fil.moi && styles.messageAMoi]}>
          <Text style={styles.etiquette}>{enTeteDuMessage(message, fil.moi, horloge())}</Text>
          {message.destination?.nomPriveA ? (
            <Text style={styles.discret}>{libelles.prive(message.destination.nomPriveA)}</Text>
          ) : null}
          <Text style={styles.texte}>{message.modification?.supprime ? libelles.supprime : message.texte}</Text>
        </View>
      ))}
      {fil.droits.ecrire && !fil.archive ? (
        <View style={styles.fil}>
          <Champ libelle={libelles.reponse} valeur={reponse} changer={setReponse} multiligne erreur={correction} />
          {issue ? <Text style={styles.texte} accessibilityRole="alert">{issue}</Text> : null}
          <GrosBouton libelle={libelles.envoyer} enCours={enCours} onPress={() => void envoyer()} />
        </View>
      ) : <Text style={styles.texte}>{libelles.lectureSeule}</Text>}
    </View>
  );
}

const styles = StyleSheet.create({
  rappel: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  carte: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace3,
    gap: theme.espace1,
    minHeight: theme.cibleMinimale,
  },
  nonLu: { borderLeftWidth: 6, borderLeftColor: theme.accent },
  presse: { backgroundColor: theme.surfaceAttenuee },
  titreDeCarte: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  etiquette: { fontSize: theme.tailleTexte - 2, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  discret: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  alerte: { fontSize: theme.tailleTexte - 2, color: theme.critique, fontWeight: '700' },
  avertissement: {
    fontSize: theme.tailleTexte - 2,
    color: theme.texte,
    padding: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 2,
    borderColor: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
  },
  fil: { gap: theme.espace3 },
  message: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace3,
    gap: theme.espace1,
  },
  messageAMoi: { backgroundColor: theme.surfaceAttenuee },
});
