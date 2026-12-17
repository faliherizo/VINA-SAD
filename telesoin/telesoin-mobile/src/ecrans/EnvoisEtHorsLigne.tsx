import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Champ } from '../composants/Saisie';
import { TourneeDeLAppareil } from '../intervenant/appareil';
import { PaquetDeTournee } from '../intervenant/contrats';
import {
  EtatDesEnvois,
  PortDesReconciliations,
  Reconciliation,
  etatDesEnvois,
  motifDEcartValide,
  pourQuiEtQuand,
  trancher,
} from '../intervenant/envois';
import { TraceDeSaisie } from '../intervenant/file-de-saisies';
import { bilan, libelleDeLaNature, libelleDeLEtat } from '../intervenant/libelles';
import { libellesDesEnvois as libelles, phraseDeLaDecision } from '../intervenant/libelles-des-envois';
import { Ecran } from '../navigation';
import { theme } from '../theme';

type Appareil = Pick<TourneeDeLAppareil, 'coffre' | 'file' | 'synchroniseur' | 'suivreLeReseau'>;

interface Proprietes {
  readonly tournee: Appareil;
  readonly port: PortDesReconciliations;
  readonly retour: () => void;
}

/**
 * Envois et hors ligne (M10, US-593; Devis 6.8, 6.9, 16.11) : l'état du réseau en mots, ce qui attend sur l'appareil,
 * ce qui est à trancher, et ce que l'appareil garde. Rien n'est écrasé sans décision.
 */
export function EnvoisEtHorsLigne({ tournee, port, retour }: Proprietes) {
  const [enLigne, setEnLigne] = useState(true);
  const [traces, setTraces] = useState<readonly TraceDeSaisie[]>([]);
  const [paquet, setPaquet] = useState<PaquetDeTournee | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [enCours, setEnCours] = useState(false);

  const relire = useCallback(async () => {
    setTraces(await tournee.file.etats());
    setPaquet(await tournee.coffre.lire<PaquetDeTournee>('paquet'));
  }, [tournee]);

  useEffect(() => tournee.suivreLeReseau(setEnLigne), [tournee]);
  useEffect(() => {
    void relire();
  }, [relire]);

  const reessayer = async () => {
    setEnCours(true);
    try {
      setMessage(bilan(await tournee.synchroniseur.synchroniser()));
      await relire();
    } finally {
      setEnCours(false);
    }
  };

  const etat = etatDesEnvois(traces, enLigne);
  return (
    <Ecran titre={libelles.titre}>
      <GrosBouton libelle={libelles.retour} variante="efface" onPress={retour} />
      <Text style={[styles.reseau, !enLigne && styles.horsLigne]} accessibilityLiveRegion="polite">
        {enLigne ? libelles.enLigne : libelles.horsLigne}
      </Text>
      <EnAttente etat={etat} paquet={paquet} enCours={enCours} reessayer={() => void reessayer()} message={message} />
      <ATrancher etat={etat} paquet={paquet} port={port} file={tournee.file} apres={relire} />
      {etat.refusees.length > 0 ? (
        <View style={styles.section}>
          <Text style={styles.sousTitre} accessibilityRole="header">{libelles.refusees(etat.refusees.length)}</Text>
          {etat.refusees.map((trace) => <LigneDeSaisie key={trace.identifiantClient} trace={trace} paquet={paquet} />)}
        </View>
      ) : null}
      <View style={styles.section}>
        <Text style={styles.sousTitre} accessibilityRole="header">{libelles.garde}</Text>
        <Text style={styles.texte}>{tournee.coffre.persistant ? libelles.chiffre : libelles.memoireSeule}</Text>
        {paquet ? <Text style={styles.texte}>{libelles.effacement(paquet.expireA, paquet.fuseau)}</Text> : null}
      </View>
    </Ecran>
  );
}

function LigneDeSaisie({ trace, paquet }: { readonly trace: TraceDeSaisie; readonly paquet: PaquetDeTournee | null }) {
  const qui = pourQuiEtQuand(trace, paquet);
  return (
    <View style={styles.carte} accessible accessibilityRole="text">
      <Text style={styles.texteFort}>{`${libelleDeLaNature(trace.nature)} — ${libelleDeLEtat(trace.etat)}`}</Text>
      {qui ? <Text style={styles.texte}>{qui}</Text> : null}
      {trace.motif ? <Text style={styles.texte}>{trace.motif}</Text> : null}
    </View>
  );
}

interface ProprietesDeLAttente {
  readonly etat: EtatDesEnvois;
  readonly paquet: PaquetDeTournee | null;
  readonly enCours: boolean;
  readonly reessayer: () => void;
  readonly message: string | null;
}

function EnAttente({ etat, paquet, enCours, reessayer, message }: ProprietesDeLAttente) {
  return (
    <View style={styles.section}>
      <Text style={styles.sousTitre} accessibilityRole="header">{libelles.enAttente(etat.enAttente.length)}</Text>
      {etat.enAttente.length === 0 ? <Text style={styles.texte}>{libelles.rienEnAttente}</Text> : null}
      {etat.enAttente.map((trace) => <LigneDeSaisie key={trace.identifiantClient} trace={trace} paquet={paquet} />)}
      {etat.enAttente.length > 0 ? (
        <>
          <Text style={styles.discret}>{libelles.repartDeLuiMeme}</Text>
          <GrosBouton libelle={libelles.reessayer} enCours={enCours} onPress={reessayer} />
        </>
      ) : null}
      {message ? <Text style={styles.texte} accessibilityRole="alert">{message}</Text> : null}
    </View>
  );
}

interface ProprietesDesConflits {
  readonly etat: EtatDesEnvois;
  readonly paquet: PaquetDeTournee | null;
  readonly port: PortDesReconciliations;
  readonly file: Appareil['file'];
  readonly apres: () => Promise<void>;
}

function ATrancher({ etat, paquet, port, file, apres }: ProprietesDesConflits) {
  const [ouvert, setOuvert] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  return (
    <View style={styles.section}>
      <Text style={styles.sousTitre} accessibilityRole="header">{libelles.aTrancher(etat.aTrancher.length)}</Text>
      {etat.aTrancher.length === 0 ? <Text style={styles.texte}>{libelles.rienATrancher}</Text> : (
        <Text style={styles.discret}>{libelles.pourquoiTrancher}</Text>
      )}
      {message ? <Text style={styles.texte} accessibilityRole="alert">{message}</Text> : null}
      {etat.aTrancher.map((trace) => {
        const nature = libelleDeLaNature(trace.nature);
        const estOuvert = ouvert === trace.identifiantClient;
        return (
          <View key={trace.identifiantClient} style={styles.section}>
            <LigneDeSaisie trace={trace} paquet={paquet} />
            {trace.tache ? (
              <Pressable accessibilityRole="button" accessibilityState={{ expanded: estOuvert }} aria-expanded={estOuvert}
                accessibilityLabel={estOuvert ? libelles.fermer : libelles.voir(nature)} style={styles.bouton}
                onPress={() => {
                  setMessage(null);
                  setOuvert(estOuvert ? null : trace.identifiantClient);
                }}>
                <Text style={styles.texteDuBouton}>{estOuvert ? libelles.fermer : libelles.voir(nature)}</Text>
              </Pressable>
            ) : null}
            {estOuvert && trace.tache ? (
              <Conflit trace={{ ...trace, tache: trace.tache }} port={port} file={file} decide={async (phrase) => {
                setMessage(phrase);
                setOuvert(null);
                await apres();
              }} echoue={setMessage} />
            ) : null}
          </View>
        );
      })}
    </View>
  );
}

interface ProprietesDuConflit {
  readonly trace: TraceDeSaisie & { readonly tache: string };
  readonly port: PortDesReconciliations;
  readonly file: Appareil['file'];
  readonly decide: (phrase: string) => Promise<void>;
  readonly echoue: (phrase: string) => void;
}

function Conflit({ trace, port, file, decide, echoue }: ProprietesDuConflit) {
  const [reconciliation, setReconciliation] = useState<Reconciliation | 'chargement' | 'echec'>('chargement');
  const [motif, setMotif] = useState('');
  const [motifManquant, setMotifManquant] = useState(false);
  const [enCours, setEnCours] = useState(false);

  useEffect(() => {
    port.consulter(trace.tache).then(setReconciliation, () => setReconciliation('echec'));
  }, [port, trace.tache]);

  if (reconciliation === 'chargement') {
    return null;
  }
  if (reconciliation === 'echec') {
    return <Text style={styles.alerte} accessibilityRole="alert">{libelles.conflitIllisible}</Text>;
  }
  const decider = async (decision: Parameters<typeof trancher>[3]) => {
    setEnCours(true);
    const issue = await trancher(port, file, trace, decision);
    setEnCours(false);
    if (issue === 'consignee') {
      await decide(phraseDeLaDecision(issue));
      return;
    }
    echoue(phraseDeLaDecision(issue));
  };
  const ecarter = () => {
    if (!motifDEcartValide(motif)) {
      setMotifManquant(true);
      return;
    }
    setMotifManquant(false);
    void decider({ sens: 'ecarter', motif });
  };
  return (
    <View style={styles.section}>
      {reconciliation.motifDuConflit ? <Text style={styles.texte}>{reconciliation.motifDuConflit}</Text> : null}
      <Colonne titre={libelles.votreSaisie} champs={reconciliation.saisie} />
      <Colonne titre={libelles.auServeur} champs={reconciliation.serveur} />
      {reconciliation.rejouable ? (
        <GrosBouton libelle={libelles.garder} enCours={enCours}
          onPress={() => void decider({ sens: 'garder', versionLue: reconciliation.versionActuelle })} />
      ) : <Text style={styles.texte}>{libelles.nonRejouable}</Text>}
      <Champ libelle={libelles.motifDEcart} valeur={motif} changer={setMotif} multiligne
        erreur={motifManquant ? libelles.motifManquant : null} />
      <GrosBouton libelle={libelles.ecarter} variante="efface" enCours={enCours} onPress={ecarter} />
    </View>
  );
}

function Colonne({ titre, champs }: { readonly titre: string; readonly champs: Reconciliation['saisie'] }) {
  return (
    <View style={styles.carte}>
      <Text style={styles.texteFort}>{titre}</Text>
      {champs.map((champ) => (
        <Text key={champ.libelle} style={styles.texte}>{`${champ.libelle} : ${champ.valeur ?? '—'}`}</Text>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  reseau: {
    fontSize: theme.tailleTexte - 2,
    color: theme.texte,
    padding: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
  },
  horsLigne: { borderWidth: 2, borderColor: theme.vigilance, backgroundColor: theme.vigilanceFond, fontWeight: '700' },
  section: { gap: theme.espace2 },
  sousTitre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  carte: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace3,
    gap: theme.espace1,
  },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
  discret: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  alerte: { fontSize: theme.tailleTexte - 2, color: theme.critique, fontWeight: '700' },
  bouton: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordureControle,
  },
  texteDuBouton: { fontSize: theme.tailleTexte - 2, color: theme.accent, fontWeight: '700' },
});
