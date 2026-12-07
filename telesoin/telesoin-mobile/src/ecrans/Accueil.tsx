import { useEffect, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import {
  ProchaineVisite,
  libellesDeLAccueil as libelles,
  lignesAFaire,
  phraseDeLAnnulation,
  phraseDesMessages,
  quandDeLaVisite,
  quiDeLaVisite,
  quoiDeLaVisite,
  visitesALAccueil,
} from '../local/accueil';
import { Ecran } from '../navigation';
import { chargerLEspace, chargerMesProchainesVisites } from '../services/api';
import { Tache } from '../services/contrats';
import { theme } from '../theme';

interface Proprietes {
  /** Ouvre un onglet de la barre : « taches » (mesures), « messages ». */
  readonly aller: (onglet: string) => void;
  readonly messagesNonLus: number;
  /** Les onglets que la barre offre : un raccourci vers un onglet fermé n'est pas montré. */
  readonly offerts: ReadonlySet<string>;
}

/** Le jour civil de l'appareil, « AAAA-MM-JJ ». */
function aujourdhui(): string {
  const maintenant = new Date();
  const mois = String(maintenant.getMonth() + 1).padStart(2, '0');
  const jour = String(maintenant.getDate()).padStart(2, '0');
  return `${maintenant.getFullYear()}-${mois}-${jour}`;
}

/**
 * Accueil de la personne suivie et du proche (M11, US-594; Devis 5.8, 4.3, 10.1) : la prochaine visite, ce qui est
 * attendu aujourd'hui, les messages, et le rappel que l'application ne sert pas aux urgences.
 */
export function Accueil({ aller, messagesNonLus, offerts }: Proprietes) {
  const [visites, setVisites] = useState<readonly ProchaineVisite[] | 'illisibles' | null>(null);
  const [taches, setTaches] = useState<readonly Tache[] | null>(null);

  useEffect(() => {
    // Une réponse qui n'a pas la forme du contrat se dit illisible plutôt que de blanchir l'écran d'ouverture.
    chargerMesProchainesVisites().then((lues) => setVisites(Array.isArray(lues) ? lues : 'illisibles'),
      () => setVisites('illisibles'));
    chargerLEspace().then((espace) => setTaches(Array.isArray(espace.taches) ? espace.taches : null),
      () => setTaches(null));
  }, []);

  return (
    <Ecran titre={libelles.titre}>
      <Visites visites={visites} />
      {offerts.has('taches') ? <AFaire taches={taches} envoyer={() => aller('taches')} /> : null}
      {offerts.has('messages') ? (
        <View style={styles.carte}>
          <Text style={styles.sousTitre} accessibilityRole="header">{libelles.messages}</Text>
          <Text style={styles.texte}>{phraseDesMessages(messagesNonLus)}</Text>
          <GrosBouton libelle={libelles.lireEtRepondre} variante="efface" onPress={() => aller('messages')} />
        </View>
      ) : null}
      <Text style={styles.urgence}>{libelles.urgence}</Text>
    </Ecran>
  );
}

function Visites({ visites }: { readonly visites: readonly ProchaineVisite[] | 'illisibles' | null }) {
  const [toutes, setToutes] = useState(false);
  if (visites === null) {
    return null;
  }
  if (visites === 'illisibles') {
    return (
      <View style={styles.carte}>
        <Text style={styles.sousTitre} accessibilityRole="header">{libelles.prochaineVisite}</Text>
        <Text style={styles.texte} accessibilityRole="alert">{libelles.visitesIllisibles}</Text>
      </View>
    );
  }
  const jour = aujourdhui();
  const { prochaine, annuleesAvant, suivantes } = visitesALAccueil(visites);
  return (
    <View style={styles.carte} accessibilityLiveRegion="polite">
      <Text style={styles.sousTitre} accessibilityRole="header">{libelles.prochaineVisite}</Text>
      {annuleesAvant.map((annulee) => (
        <Text key={annulee.identifiant} style={styles.annulee}>{phraseDeLAnnulation(annulee, jour)}</Text>
      ))}
      {prochaine ? <Visite visite={prochaine} jour={jour} principale /> : (
        <Text style={styles.texte}>{libelles.aucuneVisite}</Text>
      )}
      {prochaine ? <Text style={styles.discret}>{libelles.approximative}</Text> : null}
      {suivantes.length > 0 ? (
        <GrosBouton libelle={toutes ? libelles.masquerMesVisites : libelles.toutesMesVisites(suivantes.length + 1)}
          variante="efface" onPress={() => setToutes(!toutes)} />
      ) : null}
      {toutes ? suivantes.map((suivante) => <Visite key={suivante.identifiant} visite={suivante} jour={jour} />) : null}
    </View>
  );
}

function Visite({ visite, jour, principale = false }: {
  readonly visite: ProchaineVisite;
  readonly jour: string;
  readonly principale?: boolean;
}) {
  return (
    <View style={principale ? styles.principale : styles.suivante} accessible accessibilityRole="text">
      <Text style={principale ? styles.quand : styles.texteFort}>{quandDeLaVisite(visite, jour)}</Text>
      <Text style={styles.texte}>{quiDeLaVisite(visite)}</Text>
      <Text style={styles.texte}>{quoiDeLaVisite(visite)}</Text>
      {visite.deplacee ? <Text style={styles.vigilance}>{libelles.heureChangee}</Text> : null}
    </View>
  );
}

function AFaire({ taches, envoyer }: { readonly taches: readonly Tache[] | null; readonly envoyer: () => void }) {
  if (taches === null) {
    return null;
  }
  const lignes = lignesAFaire(taches);
  return (
    <View style={styles.carte}>
      <Text style={styles.sousTitre} accessibilityRole="header">{libelles.aFaire}</Text>
      {lignes.length === 0 ? <Text style={styles.texte}>{libelles.rienAFaire}</Text> : null}
      {lignes.map((ligne) => <Text key={ligne} style={styles.texte}>{`• ${ligne}`}</Text>)}
      {lignes.length > 0 ? <GrosBouton libelle={libelles.envoyerUneMesure} onPress={envoyer} /> : null}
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
  principale: { gap: theme.espace1 },
  suivante: { gap: theme.espace1, borderTopWidth: 1, borderTopColor: theme.bordure, paddingTop: theme.espace2 },
  sousTitre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  quand: { fontSize: theme.tailleTitre - 4, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '700' },
  discret: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  annulee: { fontSize: theme.tailleTexte, color: theme.critique, fontWeight: '700' },
  vigilance: { fontSize: theme.tailleTexte, color: theme.vigilance, fontWeight: '700' },
  urgence: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
});
