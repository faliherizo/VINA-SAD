import { useEffect, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { chargerLeModeDEmploi } from '../services/api';
import { SectionDAide } from '../services/contrats';
import { theme } from '../theme';

/** Métiers que cette application sert : les parcours des autres métiers concernent le web. */
const METIERS_DU_DOMICILE = new Set(['ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE']);

/**
 * Ce qui, du mode d'emploi, concerne l'application mobile : ses onglets, les parcours du domicile
 * et les questions courantes. Les écrans web n'y ont pas leur place — les décrire ici ferait
 * chercher dans le téléphone un écran qui n'y est pas.
 */
function sectionsDuMobile(sections: readonly SectionDAide[]): SectionDAide[] {
  return sections.filter((section) => {
    if (section.ecran !== null) {
      return section.surface === 'MOBILE';
    }
    return section.roles.length === 0 || section.roles.some((role) => METIERS_DU_DOMICILE.has(role));
  });
}

type Etat =
  | { readonly nature: 'chargement' }
  | { readonly nature: 'indisponible' }
  | { readonly nature: 'pret'; readonly sections: readonly SectionDAide[] };

/**
 * Mode d'emploi de l'application, dans l'onglet « Compte » (FONC-S10, Contrat 0.01.08 b).
 *
 * <p>Le même corpus que celui de l'interface web, servi par le serveur : seulement les modules
 * actifs de l'établissement et les onglets que la personne peut ouvrir. Pas de septième onglet —
 * la barre en compte six et c'est sa borne : l'aide vit dans le compte, toujours présent.
 *
 * <p>Pas de copie locale non plus : hors connexion, l'écran le dit. Une aide gardée sur l'appareil
 * décrirait la version d'hier.
 */
export function ModeDEmploi({ onFermer }: { readonly onFermer: () => void }) {
  const [etat, setEtat] = useState<Etat>({ nature: 'chargement' });

  useEffect(() => {
    let actif = true;
    chargerLeModeDEmploi().then(
      (sections) => actif && setEtat({ nature: 'pret', sections: sectionsDuMobile(sections) }),
      () => actif && setEtat({ nature: 'indisponible' }),
    );
    return () => {
      actif = false;
    };
  }, []);

  return (
    <View style={styles.conteneur}>
      {etat.nature === 'chargement' ? (
        <Text style={styles.precision}>Chargement du mode d'emploi…</Text>
      ) : null}
      {etat.nature === 'indisponible' ? (
        <Text style={styles.precision}>
          Le mode d'emploi n'est pas disponible hors connexion. Il reviendra avec le réseau.
        </Text>
      ) : null}
      {etat.nature === 'pret'
        ? etat.sections.map((section) => (
            <View key={`${section.module}-${section.titre}`} style={styles.section}>
              <Text style={styles.titre} accessibilityRole="header">
                {section.titre}
              </Text>
              <Text style={styles.contenu}>{section.contenu}</Text>
            </View>
          ))
        : null}
      <GrosBouton libelle="Fermer le mode d'emploi" variante="efface" onPress={onFermer} />
    </View>
  );
}

const styles = StyleSheet.create({
  conteneur: { gap: theme.espace4 },
  section: { gap: theme.espace1 },
  titre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  contenu: { fontSize: theme.tailleTexte - 2, color: theme.texte, lineHeight: theme.tailleTexte + 6 },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
});
