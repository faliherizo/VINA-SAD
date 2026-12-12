import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { TourneeDeLAppareil } from '../intervenant/appareil';
import { PaquetDeTournee } from '../intervenant/contrats';
import {
  ChangementDeTournee,
  CompteursDeLaJournee,
  PortDeLaJournee,
  changementsDepuis,
  compterLesVisites,
  lireLesCompteurs,
  momentDeLEtablissement,
  nomDeLaPersonne,
  prochaineVisite,
  repereAJour,
} from '../intervenant/journee';
import { heureDite, libellesDeLaJournee as libelles, phraseDuChangement } from '../intervenant/libelles-de-la-journee';
import { ProvenanceDuPaquet, dossierDe, obtenirLaTournee } from '../intervenant/tournee';
import { Ecran } from '../navigation';
import { theme } from '../theme';

interface Proprietes {
  readonly tournee: Pick<TourneeDeLAppareil, 'coffre' | 'charger'>;
  readonly port: PortDeLaJournee;
  /** L'intervenante connectée : le compteur « Tâches » compte ses tâches à elle. */
  readonly moi: string;
  /** Change d'onglet : la journée mène à la tournée et aux tâches. */
  readonly aller: (onglet: string) => void;
  /** Ouvre les documents à signer (M07), écran atteint depuis la journée et non un onglet. */
  readonly ouvrirLesSignatures: () => void;
}

interface Journee {
  readonly paquet: PaquetDeTournee | null;
  readonly provenance: ProvenanceDuPaquet;
  readonly changements: readonly ChangementDeTournee[];
}

/**
 * Ma journée (M01, US-590; Devis 6.4, 6.5, 6.9, 5.6, 4.8, 10.1) : l'écran d'ouverture de l'intervenante.
 *
 * <p>La prochaine visite, le compte des visites et les changements viennent du paquet de tournée, lisible hors
 * réseau; les compteurs du serveur se lisent chacun pour soi, et celui qui ne répond pas le dit sans masquer les
 * autres.
 */
export function JourneeDeLIntervenante({ tournee, port, moi, aller, ouvrirLesSignatures }: Proprietes) {
  const [journee, setJournee] = useState<Journee | null>(null);
  const [compteurs, setCompteurs] = useState<CompteursDeLaJournee | null>(null);

  const lire = useCallback(async () => {
    const [obtenue, lus] = await Promise.all([obtenirLaTournee(tournee.coffre, tournee.charger), lireLesCompteurs(port, moi)]);
    setCompteurs(lus);
    if (!obtenue.paquet) {
      setJournee({ paquet: null, provenance: obtenue.provenance, changements: [] });
      return;
    }
    const { jour } = momentDeLEtablissement(new Date(), obtenue.paquet.fuseau);
    const repere = await repereAJour(tournee.coffre, obtenue.paquet, jour);
    setJournee({ ...obtenue, changements: changementsDepuis(repere, obtenue.paquet, jour) });
  }, [tournee, port, moi]);

  useEffect(() => {
    void lire();
  }, [lire]);

  if (!journee) {
    return <Ecran titre={libelles.titre}><Text style={styles.texte}>{libelles.chargement}</Text></Ecran>;
  }
  const { paquet } = journee;
  return (
    <Ecran titre={libelles.titre}>
      {journee.provenance === 'appareil' ? <Text style={styles.avertissement}>{libelles.horsLigne}</Text> : null}
      {paquet ? (
        <ProchaineVisite paquet={paquet} ouvrir={() => aller('tournee')} />
      ) : (
        <Text style={styles.alerte} accessibilityRole="alert">{libelles.aucunPaquet}</Text>
      )}
      <Compteurs paquet={paquet} compteurs={compteurs} aller={aller} ouvrirLesSignatures={ouvrirLesSignatures} />
      {paquet ? <Changements paquet={paquet} changements={journee.changements} /> : null}
    </Ecran>
  );
}

function ProchaineVisite({ paquet, ouvrir }: { readonly paquet: PaquetDeTournee; readonly ouvrir: () => void }) {
  const visite = prochaineVisite(paquet, momentDeLEtablissement(new Date(), paquet.fuseau));
  if (!visite) {
    return <View style={styles.carte}><Text style={styles.texte}>{libelles.aucuneVisite}</Text></View>;
  }
  const dossier = dossierDe(paquet, visite);
  return (
    <View style={[styles.carte, styles.carteProchaine]}>
      <Text style={styles.titreDeCarte} accessibilityRole="header">{libelles.prochaine(heureDite(visite.debut))}</Text>
      <Text style={styles.nom}>{dossier?.nom ?? libelles.personneInconnue}</Text>
      <Text style={styles.discret}>{[visite.service, dossier?.adresse].filter(Boolean).join(' · ')}</Text>
      {(dossier?.consignes ?? []).map((consigne) => (
        <Text key={consigne} style={styles.consigne}>{libelles.consigne(consigne)}</Text>
      ))}
      <GrosBouton libelle={libelles.ouvrirLaTournee} onPress={ouvrir} />
    </View>
  );
}

interface ProprietesDesCompteurs {
  readonly paquet: PaquetDeTournee | null;
  readonly compteurs: CompteursDeLaJournee | null;
  readonly aller: (onglet: string) => void;
  readonly ouvrirLesSignatures: () => void;
}

/** Chaque compteur est un bouton vers son écran (M01 ③) : tournée, tâches, documents à signer, messages. */
function Compteurs({ paquet, compteurs, aller, ouvrirLesSignatures }: ProprietesDesCompteurs) {
  const visites = paquet ? compterLesVisites(paquet, momentDeLEtablissement(new Date(), paquet.fuseau)) : null;
  const ou = <T,>(valeur: T | null | undefined, dire: (v: T) => string) =>
    (valeur === null || valeur === undefined ? libelles.indisponible : dire(valeur));
  return (
    <View style={styles.grille}>
      <Compteur titre={libelles.visites} detail={ou(visites, (v) => libelles.visitesDetail(v.total, v.aVenir))}
        ouvrir={() => aller('tournee')} />
      <Compteur titre={libelles.taches} detail={ou(compteurs?.taches, (t) => libelles.tachesDetail(t.ouvertes, t.enRetard, t.aVoir))}
        enRetard={(compteurs?.taches?.enRetard ?? 0) > 0} ouvrir={() => aller('taches-intervenante')} />
      <Compteur titre={libelles.aSigner} detail={ou(compteurs?.aSigner, libelles.aSignerDetail)}
        ouvrir={ouvrirLesSignatures} />
      <Compteur titre={libelles.messages} detail={ou(compteurs?.nonLus, libelles.messagesDetail)}
        ouvrir={() => aller('messages-equipe')} />
    </View>
  );
}

interface ProprietesDuCompteur {
  readonly titre: string;
  readonly detail: string;
  readonly enRetard?: boolean;
  readonly ouvrir?: () => void;
}

function Compteur({ titre, detail, enRetard = false, ouvrir }: ProprietesDuCompteur) {
  const contenu = (
    <>
      <Text style={styles.titreDeCarte}>{titre}{ouvrir ? ' ›' : ''}</Text>
      <Text style={styles.discret}>{detail}</Text>
    </>
  );
  const style = [styles.compteur, enRetard && styles.compteurEnRetard];
  if (!ouvrir) {
    return <View style={style} accessible accessibilityLabel={`${titre} : ${detail}`}>{contenu}</View>;
  }
  return (
    <Pressable style={({ pressed }) => [...style, pressed && styles.compteurPresse]} accessibilityRole="button"
      accessibilityLabel={`${titre} : ${detail}`} onPress={ouvrir}>
      {contenu}
    </Pressable>
  );
}

function Changements({ paquet, changements }: { paquet: PaquetDeTournee; changements: readonly ChangementDeTournee[] }) {
  return (
    <View style={styles.carte} accessibilityLiveRegion="polite">
      <Text style={styles.titreDeCarte} accessibilityRole="header">{libelles.changements}</Text>
      {changements.length === 0 ? <Text style={styles.texte}>{libelles.aucunChangement}</Text> : null}
      {changements.map((changement) => {
        const visite = paquet.visites.find((candidate) => candidate.occurrence === changement.occurrence);
        const nom = visite ? nomDeLaPersonne(paquet, visite) : null;
        return <Text key={`${changement.nature}-${changement.occurrence}`} style={styles.texte}>
          {phraseDuChangement(changement, nom)}
        </Text>;
      })}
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
    gap: theme.espace2,
  },
  carteProchaine: { borderLeftWidth: 6, borderLeftColor: theme.accent },
  titreDeCarte: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  nom: { fontSize: theme.tailleTexte + 2, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  discret: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  consigne: {
    fontSize: theme.tailleTexte - 2,
    fontWeight: '700',
    color: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
    padding: theme.espace2,
    borderRadius: theme.rayon,
  },
  grille: { gap: theme.espace3 },
  compteur: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace3,
    gap: theme.espace1,
  },
  compteurEnRetard: { borderLeftWidth: 6, borderLeftColor: theme.urgente },
  compteurPresse: { backgroundColor: theme.surfaceAttenuee },
  avertissement: {
    fontSize: theme.tailleTexte - 2,
    color: theme.texte,
    padding: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 2,
    borderColor: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
  },
  alerte: { fontSize: theme.tailleTexte - 2, color: theme.critique, fontWeight: '700' },
});
