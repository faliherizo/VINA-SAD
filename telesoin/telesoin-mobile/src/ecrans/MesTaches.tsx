import { useCallback, useEffect, useState } from 'react';
import {
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { useContenuBorne } from '../navigation';
import { chargerLEspace, chargerLesRappels, transmettreUneMesure, viderLaFile } from '../services/api';
import { Espace, Rappel, Tache } from '../services/contrats';
import { FILE_DES_MESURES } from '../services/file-envoi';
import { lireLaMesure } from '../local/valeur-de-mesure';
import { theme } from '../theme';

/**
 * Écran unique de l'application : ce que l'usager a à faire aujourd'hui.
 *
 * <p>Mêmes principes que l'espace usager du web — une action à la fois, gros caractères, vocabulaire
 * non technique, aucune donnée anxiogène — augmentés de ce qui n'existe que sur l'appareil : la file
 * d'attente hors connexion, annoncée en clair plutôt que masquée.
 */
export function MesTaches() {
  const [espace, setEspace] = useState<Espace | null>(null);
  const [rappels, setRappels] = useState<readonly Rappel[]>([]);
  const [enChargement, setEnChargement] = useState(true);
  const [horsLigne, setHorsLigne] = useState(false);
  const [enAttente, setEnAttente] = useState(0);
  const [tacheOuverte, setTacheOuverte] = useState<string | null>(null);
  const [valeur, setValeur] = useState('');
  const [enEnvoi, setEnEnvoi] = useState(false);
  const [confirmation, setConfirmation] = useState<string | null>(null);
  /** Ce qu'il faut corriger dans la valeur inscrite (US-552); la saisie reste dans le champ. */
  const [erreurDeValeur, setErreurDeValeur] = useState<string | null>(null);

  const rafraichir = useCallback(async () => {
    setEnChargement(true);
    try {
      await viderLaFile();
      setEspace(await chargerLEspace());
      /*
       * Les rappels sont lus à part, et leur échec n'empêche pas l'écran.
       *
       * Ils enrichissent la page sans la porter : si le serveur ne les rend pas, l'usagère voit
       * quand même ses mesures à prendre. Faire tomber l'écran entier pour un bandeau serait
       * échanger l'essentiel contre l'accessoire.
       */
      try {
        setRappels(await chargerLesRappels());
      } catch {
        setRappels([]);
      }
      setHorsLigne(false);
    } catch {
      // Sans réseau, l'écran conserve ce qu'il affichait : l'usager peut continuer à saisir.
      setHorsLigne(true);
    } finally {
      setEnAttente((await FILE_DES_MESURES.lire()).length);
      setEnChargement(false);
    }
  }, []);

  useEffect(() => {
    void rafraichir();
  }, [rafraichir]);

  const envoyer = async (tache: Tache) => {
    const lecture = lireLaMesure(valeur);
    if ('erreur' in lecture) {
      setErreurDeValeur(lecture.erreur);
      return;
    }
    setErreurDeValeur(null);
    setEnEnvoi(true);
    const transmise = await transmettreUneMesure(tache.parametre, lecture.valeur);
    setEnEnvoi(false);
    setTacheOuverte(null);
    setValeur('');
    setConfirmation(
      transmise
        ? 'Merci, votre mesure est transmise.'
        : "Merci. Votre mesure est enregistrée et partira dès que le réseau reviendra.",
    );
    await rafraichir();
  };

  // Bornée et centrée sur tablette ou téléphone couché (Devis 23.6).
  const borne = useContenuBorne();

  return (
    <ScrollView
      style={styles.page}
      contentContainerStyle={[styles.contenu, borne]}
      keyboardShouldPersistTaps="handled"
      refreshControl={<RefreshControl refreshing={enChargement} onRefresh={rafraichir} />}
    >
      <Text style={styles.titre} accessibilityRole="header">
        Bonjour
      </Text>

      {horsLigne && (
        <View style={styles.avis} accessibilityRole="alert">
          <Text style={styles.avisTexte}>
            Pas de réseau pour le moment. Vous pouvez tout de même inscrire vos mesures.
          </Text>
        </View>
      )}

      {enAttente > 0 && (
        <View style={styles.avis}>
          <Text style={styles.avisTexte}>
            {enAttente === 1
              ? '1 mesure attend d’être transmise.'
              : `${enAttente} mesures attendent d’être transmises.`}
          </Text>
        </View>
      )}

      {confirmation && (
        <View style={styles.confirmation} accessibilityRole="alert">
          <Text style={styles.confirmationTexte}>{confirmation}</Text>
        </View>
      )}

      {/*
        * Les rappels avant la liste des mesures, non après.
        *
        * Ils portent le message écrit par le serveur — « c'est bientôt l'heure », « nous n'avons
        * pas reçu » —, formulé selon l'horaire de l'établissement. Une personne qui ouvre
        * l'application veut d'abord savoir ce qu'on attend d'elle maintenant ; la liste complète
        * répond ensuite au « et quoi d'autre ».
        */}
      {rappels.map((rappel) => (
        <View
          key={rappel.occurrence}
          style={[styles.rappelBloc, rappel.enRetard && styles.rappelBlocRetard]}
          accessibilityRole="alert"
        >
          <Text style={styles.rappelTexte}>{rappel.message}</Text>
        </View>
      ))}

      {espace?.toutEstFait && (
        <Text style={styles.texte}>Vous n’avez rien à faire pour le moment. Merci, et à bientôt.</Text>
      )}

      {espace?.taches.map((tache) => (
        <View key={tache.identifiant} style={[styles.bloc, tache.enRetard && styles.blocRetard]}>
          <Text style={styles.sousTitre} accessibilityRole="header">
            {tache.libelle}
          </Text>

          {tache.enRetard && (
            <Text style={styles.rappel}>
              Cette mesure était attendue. Vous pouvez la prendre maintenant.
            </Text>
          )}

          {tacheOuverte === tache.identifiant ? (
            <View style={styles.saisie}>
              <Text style={styles.etiquette} nativeID={`etiquette-${tache.identifiant}`}>
                {etiquetteDeSaisie(tache)}
              </Text>
              <TextInput
                style={styles.champ}
                keyboardType="decimal-pad"
                value={valeur}
                onChangeText={setValeur}
                accessibilityLabelledBy={`etiquette-${tache.identifiant}`}
                // Le même texte que l'étiquette visible (WCAG 2.5.3) : iOS ne lit pas accessibilityLabelledBy.
                accessibilityLabel={etiquetteDeSaisie(tache)}
                accessibilityHint={erreurDeValeur ?? undefined}
              />
              {erreurDeValeur ? (
                // Écrit sous le champ et annoncé : ce qu'il faut corriger, non un simple « erreur ».
                <Text style={styles.erreur} accessibilityRole="alert">
                  {erreurDeValeur}
                </Text>
              ) : null}
              <GrosBouton libelle="Envoyer" enCours={enEnvoi} onPress={() => void envoyer(tache)} />
              <View style={styles.espaceur} />
              <GrosBouton
                libelle="Annuler"
                variante="efface"
                onPress={() => {
                  setTacheOuverte(null);
                  setValeur('');
                  setErreurDeValeur(null);
                }}
              />
            </View>
          ) : (
            <GrosBouton
              libelle="Saisir ma mesure"
              onPress={() => {
                setConfirmation(null);
                setValeur('');
                setErreurDeValeur(null);
                setTacheOuverte(tache.identifiant);
              }}
            />
          )}
        </View>
      ))}

      {espace && espace.dernieresMesures.length > 0 && (
        <View style={styles.bloc}>
          <Text style={styles.sousTitre} accessibilityRole="header">
            Ce que vous avez déjà transmis
          </Text>
          {espace.dernieresMesures.map((mesure) => (
            <Text key={`${mesure.priseA}-${mesure.parametre}`} style={styles.historique}>
              {mesure.libelle} : {mesure.valeur} {mesure.unite}
            </Text>
          ))}
        </View>
      )}

      <Text style={styles.secours}>
        En cas d’urgence, composez le 911. Cette application ne remplace pas un appel à votre équipe
        de soins.
      </Text>
    </ScrollView>
  );
}

/** L'étiquette du champ, la même à l'écran et pour les lecteurs d'écran. */
function etiquetteDeSaisie(tache: Tache): string {
  return `Inscrivez votre ${tache.libelle.toLowerCase()}${tache.unite ? ` en ${tache.unite}` : ''}`;
}

const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, paddingBottom: theme.espace6 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte, marginBottom: theme.espace3 },
  sousTitre: { fontSize: 22, fontWeight: '700', color: theme.texte, marginBottom: theme.espace3 },
  texte: { fontSize: theme.tailleTexte, color: theme.texteAttenue, marginBottom: theme.espace4 },
  bloc: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    marginBottom: theme.espace4,
  },
  blocRetard: { borderColor: theme.vigilance, borderWidth: 2 },
  rappelBloc: {
    backgroundColor: theme.surfaceAttenuee,
    borderRadius: theme.rayon,
    borderLeftWidth: 4,
    borderLeftColor: theme.accent,
    padding: theme.espace4,
    marginBottom: theme.espace3,
  },
  rappelBlocRetard: { borderLeftColor: theme.vigilance },
  rappelTexte: { fontSize: theme.tailleTexte, color: theme.texte },
  rappel: { fontSize: theme.tailleTexte, color: theme.vigilance, marginBottom: theme.espace3 },
  avis: {
    backgroundColor: theme.vigilanceFond,
    borderRadius: theme.rayon,
    padding: theme.espace3,
    marginBottom: theme.espace3,
  },
  avisTexte: { fontSize: 16, color: theme.vigilance },
  confirmation: {
    backgroundColor: '#dff1ea',
    borderRadius: theme.rayon,
    padding: theme.espace3,
    marginBottom: theme.espace3,
  },
  confirmationTexte: { fontSize: 16, color: theme.succes },
  saisie: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, color: theme.texte, marginBottom: theme.espace1 },
  champ: {
    minHeight: theme.cibleMinimale,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    fontSize: theme.tailleValeur,
    textAlign: 'center',
    color: theme.texte,
    backgroundColor: theme.surface,
    marginBottom: theme.espace2,
  },
  espaceur: { height: theme.espace2 },
  erreur: { fontSize: theme.tailleTexte, color: theme.vigilance, fontWeight: '700' },
  historique: { fontSize: 16, color: theme.texteAttenue, marginBottom: theme.espace1 },
  secours: {
    fontSize: 15,
    color: theme.texteDiscret,
    textAlign: 'center',
    marginTop: theme.espace4,
  },
});
