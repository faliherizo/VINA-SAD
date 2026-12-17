import { ScrollView, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import {
  libellesDeLAccompagnement as libelles,
  nomAccessibleDuChoix,
  nomDeLaPersonne,
  personnesAProposer,
  precisionDuChoix,
} from '../local/accompagnement';
import { useContenuBorne } from '../navigation';
import { UsagerAccessible } from '../services/contrats';
import { theme } from '../theme';

interface Proprietes {
  /** `null` : la liste n'a pas pu être lue (réseau absent); l'écran le dit au lieu d'une liste vide. */
  readonly personnes: readonly UsagerAccessible[] | null;
  /** La personne affichée en ce moment, si l'on vient de « Mon compte »; `null` à la connexion. */
  readonly courante: string | null;
  readonly onChoisir: (personne: UsagerAccessible) => void;
  readonly onRevenir: () => void;
  /** Libellé du retour : « Revenir au choix du profil » à la connexion, « Revenir » depuis le compte. */
  readonly libelleDuRetour?: string;
}

/**
 * « Qui accompagnez-vous ? » — le proche aidant ou le personnel d'un milieu de vie choisit la personne suivie dont il
 * ouvre le dossier (US-553, ADR-0149).
 *
 * <p>Le même écran sert à la connexion et, depuis « Mon compte », à changer de personne sans se déconnecter : un
 * proche qui accompagne son père et sa mère ne ressaisit pas son mot de passe pour passer de l'un à l'autre. La liste
 * vient du serveur (`mes-acces`) : c'est le consentement, non le rôle, qui ouvre un dossier.
 */
export function ChoisirLaPersonne({ personnes, courante, onChoisir, onRevenir, libelleDuRetour }: Proprietes) {
  const borne = useContenuBorne();
  return (
    <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]} keyboardShouldPersistTaps="handled">
      <Text accessibilityRole="header" style={styles.titre}>
        {libelles.titre}
      </Text>

      {personnes === null ? (
        <Text style={styles.precision} accessibilityRole="alert">
          {libelles.indisponible}
        </Text>
      ) : null}
      {personnes !== null && personnes.length === 0 ? (
        <Text style={styles.precision}>{libelles.aucune}</Text>
      ) : null}

      {personnesAProposer(personnes ?? [], courante).map((personne) => (
        <View key={personne.usager} style={[styles.profil, personne.usager === courante && styles.profilCourant]}>
          <View style={styles.profilTexte}>
            <Text style={styles.profilNom}>{nomDeLaPersonne(personne)}</Text>
            <Text style={styles.precision}>{precisionDuChoix(personne)}</Text>
            {personne.usager === courante ? <Text style={styles.precision}>{libelles.courante}</Text> : null}
            {/* Un consentement survit à la fin du suivi : le taire ferait attendre des mesures qui ne viendront plus. */}
            {!personne.suiviOuvert ? <Text style={styles.precision}>{libelles.suiviTermine}</Text> : null}
          </View>
          <GrosBouton
            libelle={libelles.continuer}
            nomAccessible={nomAccessibleDuChoix(personne, courante)}
            onPress={() => onChoisir(personne)}
          />
        </View>
      ))}

      <GrosBouton libelle={libelleDuRetour ?? libelles.revenir} variante="efface" onPress={onRevenir} />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  ecran: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, gap: theme.espace4 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  profil: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: theme.espace3,
    minHeight: theme.cibleMinimale,
    padding: theme.espace4,
    marginBottom: theme.espace3,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    backgroundColor: theme.surface,
  },
  // La personne affichée est écrite telle (« Affichée en ce moment ») : le trait d'accent ne la porte pas seul.
  profilCourant: { borderColor: theme.accent, borderWidth: 3 },
  profilTexte: { flex: 1, gap: theme.espace1 },
  profilNom: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
});
