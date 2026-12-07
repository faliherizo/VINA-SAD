import { Children, ReactNode } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View, ViewStyle, useWindowDimensions } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import {
  Disposition,
  LARGEUR_DU_RAIL,
  Surface,
  disposer,
  largeurDUneColonne,
  planDeLaBarre,
} from './mise-en-page/disposition';
import { theme } from './theme';

/**
 * Surface réellement offerte à l'application : la fenêtre, zone sûre déduite.
 *
 * <p>Lue à chaque rendu, jamais figée au démarrage : l'appareil tourne (Devis 23.6, WCAG 1.3.4), et
 * une dimension retenue à l'ouverture décrirait l'orientation d'avant.
 */
export function useSurface(): Surface {
  const { width, height } = useWindowDimensions();
  const marges = useSafeAreaInsets();
  return {
    largeur: width - marges.left - marges.right,
    hauteur: height - marges.top - marges.bottom,
  };
}

export function useDisposition(): Disposition {
  return disposer(useSurface());
}

/** Contenu centré, borné à la largeur de lecture (ou de deux colonnes) au-delà. */
export function useContenuBorne(): ViewStyle {
  const { largeurDuContenu } = useDisposition();
  return { width: '100%', maxWidth: largeurDuContenu, alignSelf: 'center' };
}

/**
 * Blocs côte à côte quand la largeur le permet (tablette couchée), les uns sous les autres sinon.
 *
 * <p>L'ordre de lecture ne change pas : de gauche à droite, puis de haut en bas — ce qui venait en
 * premier sur le téléphone reste en haut à gauche sur la tablette.
 */
export function Colonnes({ children }: { readonly children: ReactNode }) {
  const disposition = useDisposition();
  if (disposition.colonnes === 1) {
    return <>{children}</>;
  }
  const largeur = largeurDUneColonne(disposition);
  return (
    <View style={styles.colonnes}>
      {Children.toArray(children).map((bloc, rang) => (
        <View key={rang} style={{ width: largeur, gap: theme.espace4 }}>
          {bloc}
        </View>
      ))}
    </View>
  );
}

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
  /**
   * Les chemins du serveur qui l'ouvrent, quand il en réunit plusieurs (« Documents » : questionnaires et fiches,
   * US-594) : il s'offre si l'un d'eux est ouvert. À défaut, sa clé.
   */
  readonly ouvertPar?: readonly string[];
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
  /*
   * Couché, un téléphone n'a plus la hauteur d'une barre en bas : elle passe sur le côté droit,
   * après le contenu, comme elle venait après lui en bas — l'ordre de lecture et de tabulation
   * demeure. Aucun onglet ne disparaît : s'ils ne tiennent pas tous à leur hauteur minimale, la
   * barre défile (`disposition.ts`).
   */
  const surface = useSurface();
  const disposition = disposer(surface);
  const plan = planDeLaBarre(disposition, surface, onglets.length);
  const { tailleDuLibelle } = disposition;
  const surLeCote = disposition.barre === 'cote';

  const boutons = onglets.map((onglet) => {
    const choisi = onglet.cle === actif;
    return (
      <Pressable
        key={onglet.cle}
        accessibilityRole="tab"
        // aria-selected plutôt qu'accessibilityState : react-native-web ne rend pas ce dernier, et le web n'annonçait
        // aucun onglet choisi (WCAG 4.1.2). React Native le traduit aussi sur iOS et Android.
        aria-selected={choisi}
        accessibilityLabel={
          onglet.enAttente
            ? `${onglet.libelleComplet ?? onglet.libelle}, ${onglet.enAttente} en attente`
            : (onglet.libelleComplet ?? onglet.libelle)
        }
        style={[
          styles.onglet,
          surLeCote && { flex: 0, flexGrow: 1, minHeight: plan.hauteurDUnOnglet },
          choisi && (surLeCote ? styles.ongletActifSurLeCote : styles.ongletActif),
        ]}
        onPress={() => onChanger(onglet.cle)}
      >
        {/*
          * La pastille s'ancre sur l'icône, non sur l'onglet.
          *
          * Posée à droite de l'onglet, elle recouvrait le pictogramme : six onglets se
          * partagent la largeur, et sur un petit téléphone chacun ne fait guère plus de
          * cinquante pixels — l'écart fixe qui la tenait à l'écart sur cinq onglets ne
          * suffisait plus. Rangée juste à côté de l'icône (22 + 2 + 20 points), elle ne
          * la recouvre plus et tient dans l'onglet le plus étroit.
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
  });

  if (surLeCote) {
    return (
      <View style={styles.rail} accessibilityRole="tablist">
        <ScrollView contentContainerStyle={styles.railContenu}>{boutons}</ScrollView>
      </View>
    );
  }
  return (
    <View style={styles.barre} accessibilityRole="tablist">
      {boutons}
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
  const retenus = onglets.filter((onglet) => onglet.cle === toujours
    || (onglet.ouvertPar ?? [onglet.cle]).some((chemin) => ouverts.has(chemin)));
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

/**
 * Enveloppe d'écran : titre, défilement, et espace pour la barre d'onglets.
 *
 * <p>`sansControle` : l'écran n'offre aucun contrôle où poser le focus — « Ma santé » lue par un proche. Le défilement
 * devient alors lui-même atteignable au clavier (WCAG 2.1.1; axe : scrollable-region-focusable). Ailleurs, les
 * contrôles de l'écran y suffisent, et un arrêt de tabulation de plus n'apporterait rien.
 */
export function Ecran({ titre, children, sansControle = false }: { titre: string; children: ReactNode; sansControle?: boolean }) {
  const borne = useContenuBorne();
  return (
    <ScrollView
      style={styles.ecran}
      contentContainerStyle={[styles.contenu, borne]}
      keyboardShouldPersistTaps="handled"
      focusable={sansControle}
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
  // La pastille se range à côté de l'icône, jamais par-dessus : aucun élément n'en recouvre un autre, et l'icône
  // reste entière à toutes les largeurs (essai PA-07 de la mise en page).
  porteIcone: { flexDirection: 'row', alignItems: 'flex-start', justifyContent: 'center' },
  ongletActif: {
    borderTopWidth: 3,
    borderTopColor: theme.accent,
  },
  rail: {
    width: LARGEUR_DU_RAIL,
    borderLeftWidth: 1,
    borderLeftColor: theme.bordure,
    backgroundColor: theme.surface,
  },
  railContenu: { flexGrow: 1 },
  // Sur le côté, le trait de l'onglet choisi borde le contenu, comme il bordait le haut en bas.
  ongletActifSurLeCote: {
    borderLeftWidth: 3,
    borderLeftColor: theme.accent,
  },
  colonnes: { flexDirection: 'row', flexWrap: 'wrap', gap: theme.espace4, alignItems: 'flex-start' },
  icone: { fontSize: 22, textAlign: 'center' },
  // Douze points plutôt que treize : six libellés se partagent la largeur, et « Mes mesures »
  // doit rester lisible sur un téléphone de trois cent vingt points.
  // La taille est posée à l'affichage, selon la largeur de l'écran : voir « tailleDuLibelle ».
  libelle: { color: theme.texteAttenue, textAlign: 'center' },
  libelleActif: { color: theme.accent, fontWeight: '700' },
  pastille: {
    marginLeft: 2,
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
