import { ReactNode, useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { FiltreDesFiches, fichesSelon, filtreRetenu, libellesDesFiches, nombreALire } from '../local/fiches';
import { Ecran } from '../navigation';
import { chargerLesFiches, marquerLaFicheLue } from '../services/api';
import { FicheRemise } from '../services/contrats';
import { theme } from '../theme';

/** Dans « Documents » (US-594, M15), la liste prend le titre de l'onglet et, en tête, le choix de la section. */
interface ProprietesDeLaListe {
  readonly titre?: string;
  readonly entete?: ReactNode;
}

/**
 * Fiches d'information remises par l'équipe.
 *
 * <p>L'accusé de lecture n'est pas un contrôle : c'est ce qui permet à l'intervenante de savoir si
 * l'enseignement a été reçu avant de le refaire au téléphone. L'écran le dit, faute de quoi le
 * bouton se lit comme une surveillance.
 *
 * <p>Le contenu est présenté tel qu'il a été publié, sans mise en forme enrichie : une fiche qui
 * s'affiche différemment sur le téléphone et sur le web n'est plus la même fiche, et la version
 * présentée est consignée au dossier.
 */
export function MesFiches({ titre = 'Mes fiches', entete = null }: ProprietesDeLaListe = {}) {
  const [fiches, setFiches] = useState<readonly FicheRemise[]>([]);
  const [ouverte, setOuverte] = useState<string | null>(null);
  const [indisponible, setIndisponible] = useState(false);
  /** L'accusé de lecture n'est pas parti (US-552) : le taire laisserait croire l'enseignement reçu. */
  const [accuseEnEchec, setAccuseEnEchec] = useState(false);
  /** Le filtre choisi par la personne; tant qu'elle n'a rien choisi, celui qu'impose ce qui reste à lire. */
  const [filtreChoisi, setFiltreChoisi] = useState<FiltreDesFiches | null>(null);

  const rafraichir = useCallback(async () => {
    try {
      setFiches(await chargerLesFiches());
      setIndisponible(false);
    } catch {
      setIndisponible(true);
    }
  }, []);

  useEffect(() => {
    void rafraichir();
  }, [rafraichir]);

  const fiche = fiches.find((candidate) => candidate.identifiant === ouverte) ?? null;

  if (fiche) {
    // Clé propre à l'écran poussé (US-610) : sans elle, React reprend le défilant de la liste, et l'écran s'ouvre au
    // défilement de la liste — titre et retour hors de l'écran, lecteur d'écran au milieu du contenu.
    return (
      <Ecran key={`fiche-${fiche.identifiant}`} titre={fiche.titre}>
        <Text style={styles.contenu}>{fiche.contenu}</Text>

        {!fiche.lueA ? (
          <>
            <Text style={styles.precision}>
              Indiquer que vous l'avez lue évite qu'on vous la réexplique au téléphone.
            </Text>
            <GrosBouton
              libelle="J'ai lu cette fiche"
              onPress={() => {
                setAccuseEnEchec(false);
                void marquerLaFicheLue(fiche.identifiant).then(rafraichir).catch(() => setAccuseEnEchec(true));
              }}
            />
            {accuseEnEchec ? (
              <Text style={styles.echec} accessibilityRole="alert">
                Votre accusé de lecture n'a pas pu partir. Touchez « J'ai lu cette fiche » de nouveau quand le
                réseau sera revenu.
              </Text>
            ) : null}
          </>
        ) : (
          <Text style={styles.precision}>Vous avez indiqué avoir lu cette fiche.</Text>
        )}

        <GrosBouton
          libelle="Revenir"
          variante="efface"
          onPress={() => {
            setAccuseEnEchec(false);
            setOuverte(null);
          }}
        />
      </Ecran>
    );
  }

  return (
    <Ecran titre={titre}>
      {entete}
      {indisponible ? (
        <Text style={styles.precision}>
          Les fiches ne sont pas disponibles hors connexion. Elles reviendront avec le réseau.
        </Text>
      ) : fiches.length === 0 ? (
        <Text style={styles.precision}>
          Votre équipe ne vous a pas encore remis de fiche d'information.
        </Text>
      ) : (
        <Filtres fiches={fiches} filtre={filtreRetenu(fiches, filtreChoisi)} choisir={setFiltreChoisi} />
      )}
      {indisponible || fiches.length === 0 ? null : (
        fichesSelon(fiches, filtreRetenu(fiches, filtreChoisi)).map((candidate) => (
          <View key={candidate.identifiant} style={styles.carte}>
            <Text style={styles.titre}>{candidate.titre}</Text>
            {candidate.resume ? (
              <Text style={styles.precision}>{candidate.resume}</Text>
            ) : null}
            <Text style={styles.precision}>
              {candidate.lueA ? 'Déjà lue' : 'Nouvelle'} · remise le{' '}
              {new Date(candidate.remiseA).toLocaleDateString('fr-CA')}
            </Text>
            <GrosBouton
              libelle="Lire"
              nomAccessible={`Lire la fiche « ${candidate.titre} »`}
              onPress={() => setOuverte(candidate.identifiant)}
            />
          </View>
        ))
      )}
      {!indisponible && fiches.length > 0 && fichesSelon(fiches, filtreRetenu(fiches, filtreChoisi)).length === 0 ? (
        <Text style={styles.precision}>{libellesDesFiches.aucuneALire}</Text>
      ) : null}
    </Ecran>
  );
}

function Filtres({ fiches, filtre, choisir }: {
  readonly fiches: readonly FicheRemise[];
  readonly filtre: FiltreDesFiches;
  readonly choisir: (filtre: FiltreDesFiches) => void;
}) {
  const options: readonly [FiltreDesFiches, string][] = [
    ['a-lire', libellesDesFiches.aLire(nombreALire(fiches))],
    ['toutes', libellesDesFiches.toutes(fiches.length)],
  ];
  return (
    <View style={styles.filtres} accessibilityRole="radiogroup" accessibilityLabel={libellesDesFiches.filtre}>
      {options.map(([valeur, libelle]) => {
        const coche = valeur === filtre;
        return (
          <Pressable key={valeur} accessibilityRole="radio" accessibilityState={{ checked: coche }} aria-checked={coche}
            accessibilityLabel={libelle} style={[styles.filtre, coche && styles.filtreCoche]}
            onPress={() => choisir(valeur)}>
            <Text style={[styles.texteDuFiltre, coche && styles.texteDuFiltreCoche]}>{libelle}</Text>
          </Pressable>
        );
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
    gap: theme.espace3,
  },
  titre: { fontSize: theme.tailleTexte + 2, fontWeight: '700', color: theme.texte },
  contenu: { fontSize: theme.tailleTexte, color: theme.texte, lineHeight: 26 },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  echec: { fontSize: theme.tailleTexte - 2, color: theme.vigilance, fontWeight: '700' },
  filtres: { flexDirection: 'row', flexWrap: 'wrap', gap: theme.espace2 },
  filtre: {
    flexGrow: 1,
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordureControle,
    backgroundColor: theme.surface,
  },
  filtreCoche: { borderWidth: 3, borderColor: theme.accent },
  texteDuFiltre: { fontSize: theme.tailleTexte, color: theme.texte, textAlign: 'center' },
  texteDuFiltreCoche: { fontWeight: '700', color: theme.accentFort },
});
