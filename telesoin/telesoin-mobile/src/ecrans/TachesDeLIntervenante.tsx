import { useCallback, useEffect, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Champ, ChoixUnique } from '../composants/Saisie';
import {
  correctionDuChamp,
  echeanceLisible,
  libelleDuGroupe,
  libellesDesTaches as libelles,
} from '../intervenant/libelles-des-taches';
import {
  ChampDeLaTache,
  PersonneDeLaTournee,
  PortDesTaches,
  TacheDeLIntervenante,
  grouperLesTaches,
  lireMesTachesOuvertes,
  ouvrirLaTache,
  preparerLaTransition,
  preparerLOuverture,
} from '../intervenant/taches';
import {
  RangementDesTaches,
  TacheAMontrer,
  envoyerLesChangementsEnAttente,
  garderLaLecture,
  lectureGardee,
  tachesAMontrer,
  transiterOuGarder,
  transitionsEnAttente,
} from '../intervenant/taches-hors-ligne';
import { Ecran } from '../navigation';
import { theme } from '../theme';

interface Proprietes {
  readonly port: PortDesTaches;
  /** Son identifiant : la file est lue à son nom, la tâche ponctuelle lui est assignée. */
  readonly moi: string;
  /** Fuseau de l'établissement, lu dans le paquet de tournée quand il y en a un. */
  readonly fuseau?: string;
  /** Les personnes de sa tournée, lues à l'ouverture du formulaire d'ajout. */
  readonly personnes: () => Promise<readonly PersonneDeLaTournee[]>;
  /** Le coffre chiffré de la tournée : dernière lecture et changements faits sans réseau (US-597). */
  readonly coffre: RangementDesTaches;
  readonly horloge?: () => Date;
}

type Lecture = 'chargement' | 'pret' | 'echec';

function heureDe(instant: Date): string {
  return `${String(instant.getHours()).padStart(2, '0')} h ${String(instant.getMinutes()).padStart(2, '0')}`;
}

/** Message du serveur quand il en donne un, sinon la phrase générique de l'écran. */
function messageDuRefus(erreur: unknown): string {
  return erreur instanceof Error && erreur.message ? erreur.message : libelles.echec;
}

/** Hors du composant : une horloge recréée à chaque rendu relancerait la lecture à chaque rendu. */
const HORLOGE_DE_L_APPAREIL = () => new Date();

/**
 * Mes tâches (M08, US-589, US-597; Devis 5.6, 5.7, 6.8; addenda 2, Q10) : la file de l'intervenante sur le téléphone.
 *
 * <p>Les états proposés sont ceux du cycle de vie que le serveur rend pour chaque tâche; l'écran n'en connaît aucun.
 * Sans réseau, l'écran montre la dernière lecture gardée au coffre et dit de quand elle date; un changement d'état y
 * attend et part au retour du réseau. Ce que le serveur refuse alors est dit, jamais renvoyé.
 */
export function TachesDeLIntervenante({ port, moi, fuseau, personnes, coffre, horloge = HORLOGE_DE_L_APPAREIL }: Proprietes) {
  const [taches, setTaches] = useState<readonly TacheAMontrer[]>([]);
  const [lecture, setLecture] = useState<Lecture>('chargement');
  const [luA, setLuA] = useState<Date | null>(null);
  const [horsLigne, setHorsLigne] = useState(false);
  const [ouverte, setOuverte] = useState<string | null>(null);
  const [ajout, setAjout] = useState(false);
  const [annonce, setAnnonce] = useState('');
  const [refuses, setRefuses] = useState<readonly string[]>([]);

  const relire = useCallback(async () => {
    const envoi = await envoyerLesChangementsEnAttente(port, coffre);
    setRefuses(envoi.refuses.map((c) => libelles.refuse(c.libelleTache, c.libelleTransition)));
    if (envoi.envoyes > 0) {
      setAnnonce(libelles.envoyes(envoi.envoyes));
    }
    const attente = await transitionsEnAttente(coffre);
    try {
      const lues: readonly TacheDeLIntervenante[] = await lireMesTachesOuvertes(port, moi);
      const maintenant = horloge();
      await garderLaLecture(coffre, { taches: lues, lueLe: maintenant.toISOString() });
      setTaches(tachesAMontrer(lues, attente));
      setLuA(maintenant);
      setHorsLigne(false);
      setLecture('pret');
    } catch {
      const gardee = await lectureGardee(coffre);
      if (!gardee) {
        setLecture('echec');
        return;
      }
      setTaches(tachesAMontrer(gardee.taches, attente));
      setLuA(new Date(gardee.lueLe));
      setHorsLigne(true);
      setLecture('pret');
    }
  }, [port, moi, coffre, horloge]);

  useEffect(() => {
    void relire();
  }, [relire]);

  const changer = async (tache: TacheAMontrer, code: string, libelleTransition: string,
    corps: Parameters<PortDesTaches['transiter']>[2]) => transiterOuGarder(port, coffre, {
    tache: tache.identifiant, libelleTache: tache.libelle, code, libelleTransition, corps,
    demandeeLe: horloge().toISOString(),
  });

  /* Ouvrir une tâche, c'est l'avoir vue (US-632) : elle cesse d'être « à voir » ici, et sur le poste. */
  const consulter = async (identifiant: string) => {
    const tache = taches.find((une) => une.identifiant === identifiant);
    if (tache && await ouvrirLaTache(port, tache)) {
      setTaches((avant) => avant.map((une) => (une.identifiant === identifiant ? { ...une, aVoir: false } : une)));
    }
  };

  const apresEnvoi = (message: string) => {
    setAnnonce(message);
    setOuverte(null);
    setAjout(false);
    void relire();
  };

  return (
    <Ecran titre={libelles.titre}>
      {luA && !horsLigne ? <Text style={styles.discret}>{libelles.aJour(heureDe(luA))}</Text> : null}
      {luA && horsLigne ? <Text style={styles.alerte} accessibilityRole="alert">{libelles.horsLigne(heureDe(luA))}</Text> : null}
      {refuses.map((phrase) => <Text key={phrase} style={styles.alerte} accessibilityRole="alert">{phrase}</Text>)}
      <Text style={styles.annonce} accessibilityLiveRegion="polite">{annonce}</Text>
      {ajout ? (
        <FormulaireDAjout port={port} moi={moi} personnes={personnes} fermer={() => setAjout(false)}
          apresEnvoi={() => apresEnvoi(libelles.creee)} />
      ) : (
        <GrosBouton libelle={libelles.ajouter} variante="efface" onPress={() => { setAnnonce(''); setAjout(true); }} />
      )}
      <Contenu lecture={lecture} taches={taches} fuseau={fuseau} ouverte={ouverte} changer={changer}
        basculer={(identifiant) => {
          setAnnonce('');
          setOuverte(ouverte === identifiant ? null : identifiant);
          void consulter(identifiant);
        }}
        reessayer={() => { setLecture('chargement'); void relire(); }}
        apresEnvoi={(gardee) => apresEnvoi(gardee ? libelles.gardee : libelles.enregistre)} />
    </Ecran>
  );
}

type Changer = (tache: TacheAMontrer, code: string, libelleTransition: string,
  corps: Parameters<PortDesTaches['transiter']>[2]) => ReturnType<typeof transiterOuGarder>;

interface ProprietesDuContenu {
  readonly lecture: Lecture;
  readonly taches: readonly TacheAMontrer[];
  readonly fuseau?: string;
  readonly ouverte: string | null;
  readonly changer: Changer;
  readonly basculer: (identifiant: string) => void;
  readonly reessayer: () => void;
  /** Vrai si le changement attend au coffre, faute de réseau. */
  readonly apresEnvoi: (gardee: boolean) => void;
}

function Contenu({ lecture, taches, fuseau, ouverte, changer, basculer, reessayer, apresEnvoi }: ProprietesDuContenu) {
  if (lecture === 'chargement') {
    return <Text style={styles.texte}>{libelles.chargement}</Text>;
  }
  if (lecture === 'echec') {
    return (
      <View style={styles.groupe}>
        <Text style={styles.alerte} accessibilityRole="alert">{libelles.echec}</Text>
        <GrosBouton libelle={libelles.reessayer} onPress={reessayer} />
      </View>
    );
  }
  if (taches.length === 0) {
    return <Text style={styles.texte}>{libelles.aucune}</Text>;
  }
  const maintenant = new Date();
  return (
    <>
      {grouperLesTaches(taches, maintenant, fuseau).map(({ groupe, taches: duGroupe }) => (
        <View key={groupe} style={styles.groupe}>
          <Text style={[styles.titreDeGroupe, groupe === 'enRetard' && styles.enRetard]} accessibilityRole="header">
            {libelleDuGroupe(groupe)} ({duGroupe.length})
          </Text>
          {duGroupe.map((tache) => (
            <CarteDeTache key={tache.identifiant} tache={tache} maintenant={maintenant} ouverte={ouverte === tache.identifiant}
              changer={changer} basculer={() => basculer(tache.identifiant)} apresEnvoi={apresEnvoi} />
          ))}
        </View>
      ))}
    </>
  );
}

interface ProprietesDeCarte {
  readonly tache: TacheAMontrer;
  readonly maintenant: Date;
  readonly ouverte: boolean;
  readonly changer: Changer;
  readonly basculer: () => void;
  readonly apresEnvoi: (gardee: boolean) => void;
}

function CarteDeTache({ tache, maintenant, ouverte, changer, basculer, apresEnvoi }: ProprietesDeCarte) {
  return (
    <View style={[styles.carte, tache.enRetard && styles.carteEnRetard]}>
      <Text style={styles.titre}>{tache.libelle}</Text>
      {tache.aVoir ? <Text style={styles.aVoir}>{libelles.aVoir}</Text> : null}
      <Text style={styles.discret}>
        {[tache.nomUsager, libelles.echeance(echeanceLisible(tache.echeance, maintenant))].filter(Boolean).join(' · ')}
      </Text>
      <Text style={styles.discret}>{libelles.etatActuel(tache.libelleEtat)}</Text>
      {tache.changementEnAttente
        ? <Text style={styles.attente}>{libelles.enAttente(tache.changementEnAttente)}</Text>
        : null}
      <GrosBouton libelle={ouverte ? libelles.fermer : libelles.changerLEtat} variante="efface"
        nomAccessible={`${ouverte ? libelles.fermer : libelles.changerLEtat} : ${tache.libelle}`} onPress={basculer} />
      {ouverte ? <ChangementDEtat tache={tache} changer={changer} apresEnvoi={apresEnvoi} /> : null}
    </View>
  );
}

interface ProprietesDuChangement {
  readonly tache: TacheAMontrer;
  readonly changer: Changer;
  readonly apresEnvoi: (gardee: boolean) => void;
}

function ChangementDEtat({ tache, changer, apresEnvoi }: ProprietesDuChangement) {
  const [code, setCode] = useState('');
  const [saisie, setSaisie] = useState({ motif: '', constat: '', duree: '' });
  const [champ, setChamp] = useState<ChampDeLaTache | null>(null);
  const [refus, setRefus] = useState('');
  const [enCours, setEnCours] = useState(false);
  if (tache.transitions.length === 0) {
    return <Text style={styles.texte}>{libelles.aucuneTransition}</Text>;
  }
  const transition = tache.transitions.find((candidate) => candidate.code === code) ?? null;
  const erreur = (nom: ChampDeLaTache) => (champ === nom ? correctionDuChamp(nom) : null);
  const enregistrer = async () => {
    if (!transition) {
      return;
    }
    const verdict = preparerLaTransition(transition, saisie);
    setChamp(verdict.valide ? null : verdict.champ);
    setRefus('');
    if (!verdict.valide) {
      return;
    }
    setEnCours(true);
    try {
      const resultat = await changer(tache, transition.code, transition.libelle, verdict.corps);
      if (resultat.issue === 'refuse') {
        setRefus(messageDuRefus(resultat.erreur));
        return;
      }
      apresEnvoi(resultat.issue === 'en-attente');
    } finally {
      setEnCours(false);
    }
  };
  return (
    <View style={styles.panneau}>
      <ChoixUnique titre={libelles.changerLEtat} options={tache.transitions.map((t) => ({ id: t.code, libelle: t.libelle }))}
        valeur={code} changer={(valeur) => { setCode(valeur); setChamp(null); }} motChoisi="choisi" />
      {transition?.motifExige ? (
        <Champ libelle={libelles.motif} valeur={saisie.motif} erreur={erreur('motif')}
          changer={(motif) => setSaisie({ ...saisie, motif })} />
      ) : null}
      {transition?.realisationExigee ? (
        <>
          <Champ libelle={libelles.constat} valeur={saisie.constat} multiligne erreur={erreur('constat')}
            changer={(constat) => setSaisie({ ...saisie, constat })} />
          <Champ libelle={libelles.duree} valeur={saisie.duree} numerique erreur={erreur('duree')}
            changer={(duree) => setSaisie({ ...saisie, duree })} />
        </>
      ) : null}
      {refus ? <Text style={styles.alerte} accessibilityRole="alert">{refus}</Text> : null}
      <GrosBouton libelle={libelles.enregistrer} desactive={!transition} enCours={enCours} onPress={() => void enregistrer()} />
    </View>
  );
}

interface ProprietesDAjout {
  readonly port: PortDesTaches;
  readonly moi: string;
  readonly personnes: () => Promise<readonly PersonneDeLaTournee[]>;
  readonly fermer: () => void;
  readonly apresEnvoi: () => void;
}

function FormulaireDAjout({ port, moi, personnes, fermer, apresEnvoi }: ProprietesDAjout) {
  const [choix, setChoix] = useState<readonly PersonneDeLaTournee[] | null>(null);
  const [saisie, setSaisie] = useState({ usager: '', libelle: '', jour: '' });
  const [champ, setChamp] = useState<ChampDeLaTache | null>(null);
  const [refus, setRefus] = useState('');
  const [enCours, setEnCours] = useState(false);

  useEffect(() => {
    void personnes().then(setChoix).catch(() => setChoix([]));
  }, [personnes]);

  const erreur = (nom: ChampDeLaTache) => (champ === nom ? correctionDuChamp(nom) : null);
  const creer = async () => {
    const verdict = preparerLOuverture(saisie, moi, new Date());
    setChamp(verdict.valide ? null : verdict.champ);
    setRefus('');
    if (!verdict.valide) {
      return;
    }
    setEnCours(true);
    try {
      await port.ouvrir(verdict.corps);
      apresEnvoi();
    } catch (refusDuServeur) {
      setRefus(messageDuRefus(refusDuServeur));
    } finally {
      setEnCours(false);
    }
  };
  if (choix !== null && choix.length === 0) {
    return (
      <View style={styles.panneau}>
        <Text style={styles.texte}>{libelles.aucunUsager}</Text>
        <GrosBouton libelle={libelles.annuler} variante="efface" onPress={fermer} />
      </View>
    );
  }
  return (
    <View style={styles.panneau}>
      <Text style={styles.titre} accessibilityRole="header">{libelles.nouvelle}</Text>
      <ChoixUnique titre={libelles.usager} options={(choix ?? []).map((p) => ({ id: p.usager, libelle: p.nom }))}
        valeur={saisie.usager} erreur={erreur('usager')} motChoisi="choisie"
        changer={(usager) => setSaisie({ ...saisie, usager })} />
      <Champ libelle={libelles.libelle} valeur={saisie.libelle} erreur={erreur('libelle')}
        changer={(libelle) => setSaisie({ ...saisie, libelle })} />
      <Champ libelle={libelles.jour} valeur={saisie.jour} erreur={erreur('echeance')}
        changer={(jour) => setSaisie({ ...saisie, jour })} />
      {refus ? <Text style={styles.alerte} accessibilityRole="alert">{refus}</Text> : null}
      <GrosBouton libelle={libelles.creer} enCours={enCours} onPress={() => void creer()} />
      <GrosBouton libelle={libelles.annuler} variante="efface" onPress={fermer} />
    </View>
  );
}

const styles = StyleSheet.create({
  groupe: { gap: theme.espace3 },
  titreDeGroupe: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  enRetard: { color: theme.urgente },
  carte: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace2,
  },
  carteEnRetard: { borderLeftWidth: 6, borderLeftColor: theme.urgente },
  panneau: {
    gap: theme.espace3,
    padding: theme.espace3,
    borderRadius: theme.rayon,
    backgroundColor: theme.fond,
  },
  titre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  discret: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  annonce: { fontSize: theme.tailleTexte - 2, color: theme.succes, fontWeight: '700' },
  alerte: { fontSize: theme.tailleTexte - 2, color: theme.critique, fontWeight: '700' },
  attente: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
  aVoir: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
});
