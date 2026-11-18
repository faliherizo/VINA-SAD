import { ReactNode } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View, useWindowDimensions } from 'react-native';

import { theme } from './theme';

/** Un onglet de l'application : son écran, son libellé, et le compte qu'il porte. */
export interface Onglet {
  readonly cle: string;
  /** Ce qui est écrit sous le pictogramme : court, parce que six onglets se partagent la largeur. */
  readonly libelle: string;
  /**
   * Ce que le lecteur d'écran annonce, quand le libellé court serait ambigu.
   *
   * <p>« Fiches » suffit à l'œil, qui voit le livre et les cinq autres onglets ; il ne suffit pas à
   * l'oreille, qui n'entend qu'un mot. Raccourcir l'affichage ne doit pas raccourcir ce qui est dit.
   */
  readonly libelleComplet?: string;
  readonly icone: string;
  readonly enAttente?: number;
  readonly rendu: () => ReactNode;
}

interface Proprietes {
  readonly onglets: readonly Onglet[];
  readonly actif: string;
  readonly onChanger: (cle: string) => void;
}

/**
 * Barre d'onglets, en bas de l'écran.
 *
 * <p>Écrite ici plutôt qu'empruntée à une bibliothèque de navigation : l'application compte six
 * écrans sans imbrication ni historique profond, et une bibliothèque de navigation apporterait des
 * transitions, une pile et des dépendances natives dont rien n'a besoin. Le jour où un écran devra
 * s'empiler sur un autre, elle deviendra justifiée.
 *
 * <p>En bas, non en haut : c'est là que le pouce arrive sans déplacer la main, et l'application
 * s'adresse d'abord à des personnes âgées, souvent assises, tenant le téléphone d'une seule main.
 */
export function BarreDOnglets({ onglets, actif, onChanger }: Proprietes) {
  /*
   * Le libellé rétrécit sur les écrans les plus étroits — un compromis, assumé.
   *
   * À trois cent vingt points, six onglets laissent quarante-neuf points par libellé : à douze,
   * « Questions » se coupait en « Questi… ». Entre une étiquette petite et une étiquette
   * incomplète, on choisit la petite : l'application s'adresse d'abord à des personnes qui ne
   * devineront pas la fin du mot, et « Mes fi… » ne se distingue pas de « Mes me… ».
   *
   * Ce que le compromis ne coûte pas : le nom complet demeure annoncé aux lecteurs d'écran, la
   * taille suit l'agrandissement système comme partout ailleurs, et la cible tactile ne bouge
   * pas — c'est l'onglet entier, haut de cinquante-six points. Au-delà de trois cent soixante,
   * la question ne se pose plus et le libellé retrouve sa taille.
   *
   * <p><strong>Six est la borne, et elle est atteinte.</strong> L'assistant conversationnel devait
   * en faire un septième : chaque onglet tombait à quarante-deux points, et « Mesures »,
   * « Questions » et « Messages » se coupaient — l'essai de mise en page l'a refusé. Il vit donc
   * dans la messagerie, où sa porte de sortie mène de toute façon. La prochaine fonction n'aura
   * pas davantage son onglet : elle trouvera l'écran auquel elle appartient.
   */
  const { width } = useWindowDimensions();
  const tailleDuLibelle = width < 360 ? 10 : 12;

  return (
    <View style={styles.barre} accessibilityRole="tablist">
      {onglets.map((onglet) => {
        const choisi = onglet.cle === actif;
        return (
          <Pressable
            key={onglet.cle}
            accessibilityRole="tab"
            accessibilityState={{ selected: choisi }}
            accessibilityLabel={
              onglet.enAttente
                ? `${onglet.libelleComplet ?? onglet.libelle}, ${onglet.enAttente} en attente`
                : (onglet.libelleComplet ?? onglet.libelle)
            }
            style={[styles.onglet, choisi && styles.ongletActif]}
            onPress={() => onChanger(onglet.cle)}
          >
            {/*
              * La pastille s'ancre sur l'icône, non sur l'onglet.
              *
              * Posée à droite de l'onglet, elle recouvrait le pictogramme : six onglets se
              * partagent la largeur, et sur un petit téléphone chacun ne fait guère plus de
              * cinquante pixels — l'écart fixe qui la tenait à l'écart sur cinq onglets ne
              * suffisait plus. Rattachée à l'icône, elle se place toujours au même endroit
              * relativement à elle, quelle que soit la largeur.
              */}
            <View style={styles.porteIcone}>
              <Text style={styles.icone}>{onglet.icone}</Text>
              {onglet.enAttente ? (
                // Le compte est écrit, non seulement coloré : un daltonien doit le lire.
                <View style={styles.pastille}>
                  <Text style={styles.pastilleTexte} numberOfLines={1}>
                    {onglet.enAttente > 99 ? '99+' : onglet.enAttente}
                  </Text>
                </View>
              ) : null}
            </View>
            <Text
              style={[styles.libelle, { fontSize: tailleDuLibelle }, choisi && styles.libelleActif]}
              numberOfLines={1}
            >
              {onglet.libelle}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
}

/**
 * Onglets dont le module est offert à l'établissement (US-105, FONC-T06).
 *
 * <p>« Mon compte » reste toujours : il relève du socle, et c'est par lui qu'on se déconnecte — une
 * barre qui le perdrait enfermerait la personne dans l'application. C'est aussi ce qui garantit que
 * la barre n'est jamais vide.
 */
export function ongletsOfferts<T extends Onglet>(
  onglets: readonly [T, ...T[]],
  ouverts: ReadonlySet<string> | null,
  toujours: string,
): readonly [T, ...T[]] {
  if (ouverts === null) {
    return onglets;
  }
  const retenus = onglets.filter((onglet) => onglet.cle === toujours || ouverts.has(onglet.cle));
  return retenus.length > 0 ? (retenus as unknown as readonly [T, ...T[]]) : onglets;
}

/**
 * Faut-il montrer une partie d'écran qui relève de ce module (FONC-T06) ?
 *
 * <p>`undefined` : l'offre est en route — on attend (`null`), car montrer la partie lancerait
 * l'appel qu'il s'agit d'éviter. `null` : l'offre est inconnue — tout se montre, comme avant.
 * Sinon, la partie n'existe que si son module est offert : absente, non grisée, comme l'onglet.
 */
export function moduleAMontrer(
  offerts: ReadonlySet<string> | null | undefined,
  module: string,
): boolean | null {
  if (offerts === undefined) {
    return null;
  }
  return offerts === null || offerts.has(module);
}

/** Enveloppe d'écran : titre, défilement, et espace pour la barre d'onglets. */
export function Ecran({ titre, children }: { titre: string; children: ReactNode }) {
  return (
    <ScrollView
      style={styles.ecran}
      contentContainerStyle={styles.contenu}
      keyboardShouldPersistTaps="handled"
    >
      <Text accessibilityRole="header" style={styles.titre}>
        {titre}
      </Text>
      {children}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  barre: {
    flexDirection: 'row',
    borderTopWidth: 1,
    borderTopColor: theme.bordure,
    backgroundColor: theme.surface,
  },
  onglet: {
    // Six onglets se partagent la largeur à parts égales. React Native, contrairement à CSS,
    // laisse déjà « flex: 1 » descendre sous la largeur du contenu : rien à ajouter pour cela.
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: theme.espace2,
    /* Deux points de chaque côté : sans eux, « Questions » et « Messages » se touchent d'un onglet
       à l'autre et se lisent comme un seul mot. C'est aussi pourquoi le libellé descend à dix
       points et demi sous trois cent soixante — la place doit venir de quelque part. */
    paddingHorizontal: 2,
    // Cible confortable : la barre est le seul chemin entre les écrans.
    minHeight: theme.cibleMinimale,
  },
  porteIcone: { position: 'relative' },
  ongletActif: {
    borderTopWidth: 3,
    borderTopColor: theme.accent,
  },
  icone: { fontSize: 22, textAlign: 'center' },
  // Douze points plutôt que treize : six libellés se partagent la largeur, et « Mes mesures »
  // doit rester lisible sur un téléphone de trois cent vingt points.
  // La taille est posée à l'affichage, selon la largeur de l'écran : voir « tailleDuLibelle ».
  libelle: { color: theme.texteAttenue, textAlign: 'center' },
  libelleActif: { color: theme.accent, fontWeight: '700' },
  pastille: {
    position: 'absolute',
    top: -6,
    left: '65%',
    minWidth: 20,
    paddingHorizontal: 5,
    borderRadius: 10,
    backgroundColor: theme.vigilance,
  },
  pastilleTexte: { color: theme.texteInverse, fontSize: 12, textAlign: 'center', fontWeight: '700' },
  ecran: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, gap: theme.espace4, paddingBottom: theme.espace6 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte },
});
