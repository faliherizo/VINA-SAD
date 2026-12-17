import { useCallback, useEffect, useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import {
  FinaliteDeLUsager,
  NatureDeDeclaration,
  choixOfferts,
  finalitesAMontrer,
  libelleDuChoix,
  libellesDeMesConsentements as libelles,
  lignesDeLHistorique,
  messageDEchec,
  nomAccessibleDuChoix,
  positionDeLUsager,
  suiteDuChargement,
} from '../local/mes-consentements';
import { useContenuBorne } from '../navigation';
import { chargerMesConsentements, declarerMonConsentement } from '../services/api';
import { theme } from '../theme';

type Etat =
  | { readonly nature: 'chargement' }
  | { readonly nature: 'masque' }
  | { readonly nature: 'indisponible' }
  | { readonly nature: 'pret'; readonly finalites: readonly FinaliteDeLUsager[] };

/** Le refus d'un choix, rattaché à sa finalité : c'est sous elle que l'usager le cherche. */
interface Echec {
  readonly finalite: string;
  readonly message: string;
}

/**
 * « Mes consentements » — l'usager se prononce lui-même, depuis son téléphone, sur chaque usage de ses renseignements
 * (Devis 16.18, ADR-0028); mêmes adresses et même sémantique que l'espace web (US-472).
 *
 * <p>Ouvert depuis « Mon compte », seul onglet toujours présent : la barre compte six onglets, c'est sa borne.
 *
 * <p>En ligne seulement, et l'écran le dit : un consentement se déclare quand on le donne. Le mettre en file pour le
 * retour du réseau laisserait agir, entre-temps, un traitement que l'usager croit avoir refusé.
 */
export function MesConsentements({ onRevenir }: { readonly onRevenir: () => void }) {
  const borne = useContenuBorne();
  const [etat, setEtat] = useState<Etat>({ nature: 'chargement' });
  const [enEnvoi, setEnEnvoi] = useState<string | null>(null);
  const [echec, setEchec] = useState<Echec | null>(null);
  const [annonce, setAnnonce] = useState<string | null>(null);

  const charger = useCallback(async () => {
    try {
      setEtat({ nature: 'pret', finalites: finalitesAMontrer(await chargerMesConsentements()) });
    } catch (erreur) {
      setEtat({ nature: suiteDuChargement(erreur) });
    }
  }, []);

  useEffect(() => {
    void charger();
  }, [charger]);

  const declarer = async (finalite: FinaliteDeLUsager, nature: NatureDeDeclaration) => {
    setEnEnvoi(finalite.identifiant);
    setEchec(null);
    setAnnonce(null);
    try {
      await declarerMonConsentement(finalite.identifiant, nature);
      setAnnonce(libelles.choixInscrit);
      await charger();
    } catch (erreur) {
      setEchec({ finalite: finalite.identifiant, message: messageDEchec(erreur) });
    } finally {
      setEnEnvoi(null);
    }
  };

  return (
    <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]} keyboardShouldPersistTaps="handled">
      <Text accessibilityRole="header" style={styles.titre}>
        {libelles.titre}
      </Text>
      <Text style={styles.texte}>{libelles.explication}</Text>
      <Text style={styles.precision}>{libelles.enLigneSeulement}</Text>

      {annonce ? (
        <Text style={styles.succes} accessibilityLiveRegion="polite" accessibilityRole="text">
          {annonce}
        </Text>
      ) : null}

      {etat.nature === 'chargement' ? <Text style={styles.precision}>{libelles.chargement}</Text> : null}
      {etat.nature === 'indisponible' ? (
        <Text style={styles.avertissement} accessibilityRole="alert">
          {libelles.indisponible}
        </Text>
      ) : null}
      {etat.nature === 'masque' ? <Text style={styles.texte}>{libelles.masque}</Text> : null}
      {etat.nature === 'pret' && etat.finalites.length === 0 ? (
        <Text style={styles.texte}>{libelles.aucuneFinalite}</Text>
      ) : null}

      {etat.nature === 'pret'
        ? etat.finalites.map((finalite) => (
            <View key={finalite.identifiant} style={styles.finalite}>
              <Text style={styles.libelle} accessibilityRole="header">
                {finalite.libelle}
              </Text>
              <Text style={styles.position}>{positionDeLUsager(finalite)}</Text>
              {finalite.traitementEnClair ? (
                <Text style={styles.precision}>
                  {libelles.dependance} : {finalite.traitementEnClair}
                </Text>
              ) : null}
              {!finalite.active ? <Text style={styles.precision}>{libelles.plusDemande}</Text> : null}

              {choixOfferts(finalite).map((nature) => (
                <GrosBouton
                  key={nature}
                  libelle={libelleDuChoix(nature)}
                  nomAccessible={nomAccessibleDuChoix(nature, finalite)}
                  variante={nature === 'ACCORD' ? 'principal' : 'efface'}
                  enCours={enEnvoi === finalite.identifiant}
                  desactive={enEnvoi !== null}
                  onPress={() => void declarer(finalite, nature)}
                />
              ))}

              {echec?.finalite === finalite.identifiant ? (
                <Text style={styles.avertissement} accessibilityRole="alert">
                  {echec.message}
                </Text>
              ) : null}

              {finalite.historique.length > 0 ? (
                <View style={styles.historique}>
                  <Text style={styles.historiqueTitre}>{libelles.historique}</Text>
                  {lignesDeLHistorique(finalite).map((ligne, rang) => (
                    <Text key={finalite.historique[rang]?.identifiant ?? rang} style={styles.precision}>
                      {ligne}
                    </Text>
                  ))}
                </View>
              ) : null}
            </View>
          ))
        : null}

      <GrosBouton libelle={libelles.revenir} variante="efface" onPress={onRevenir} />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  ecran: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, gap: theme.espace4, paddingBottom: theme.espace6 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte, color: theme.texte, lineHeight: theme.tailleTexte + 8 },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  succes: {
    fontSize: theme.tailleTexte - 1,
    color: theme.texte,
    backgroundColor: theme.succesFond,
    padding: theme.espace3,
    borderRadius: theme.rayon,
  },
  avertissement: {
    fontSize: theme.tailleTexte - 1,
    color: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
    padding: theme.espace3,
    borderRadius: theme.rayon,
  },
  finalite: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace3,
  },
  libelle: { fontSize: theme.tailleTexte + 2, fontWeight: '700', color: theme.texte },
  position: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '600' },
  historique: { gap: theme.espace1, borderTopWidth: 1, borderTopColor: theme.bordure, paddingTop: theme.espace3 },
  historiqueTitre: { fontSize: theme.tailleTexte - 2, fontWeight: '700', color: theme.texte },
});
