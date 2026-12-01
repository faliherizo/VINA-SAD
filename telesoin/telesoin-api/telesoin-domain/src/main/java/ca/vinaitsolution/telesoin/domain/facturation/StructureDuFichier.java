package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Comment un fichier de facture se découpe (critère 9.1, ADR-0110) : encodage, séparateur, guillemets, en-tête et
 * lignes à ignorer. Un préfixe à ignorer est un texte, jamais une expression régulière.
 */
public record StructureDuFichier(EncodageDeFacture encodage, SeparateurDeChamps separateur, boolean guillemets,
                                 boolean entete, LignesIgnorees ignorees) {

    /** Les lignes qui ne portent pas de service : en tête, en pied, et celles que leur début annonce. */
    public record LignesIgnorees(int debut, int fin, String prefixe) {

        public static final int MAXIMUM = 50;
        private static final int PREFIXE_MAXIMUM = 20;

        public LignesIgnorees {
            if (debut < 0 || fin < 0 || debut > MAXIMUM || fin > MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.facturation.0-lignes-ignorent-tete-pied",
                        "De 0 à {{maximum}} lignes s'ignorent en tête et en pied.",
                        ParametreDeRefus.texte("maximum", String.valueOf(MAXIMUM)));
            }
            prefixe = prefixe == null ? "" : prefixe.strip();
            if (prefixe.length() > PREFIXE_MAXIMUM || TexteDeFormat.aUnControle(prefixe)) {
                throw new RegleMetierViolee("refus.domaine.facturation.debut-lignes-ignorer-tient-caracteres-ligne",
                        "Le début des lignes à ignorer tient en {{prefixeMaximum}} caractères, sur une ligne.",
                        ParametreDeRefus.texte("prefixeMaximum", String.valueOf(PREFIXE_MAXIMUM)));
            }
        }

        public static LignesIgnorees aucune() {
            return new LignesIgnorees(0, 0, "");
        }

        boolean ignore(String ligne) {
            return ligne.isBlank() || !prefixe.isEmpty() && ligne.startsWith(prefixe);
        }
    }

    public StructureDuFichier {
        if (encodage == null || separateur == null || ignorees == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.format-dit-encodage-separateur-lignes-ignorer",
                    "Un format dit l'encodage, le séparateur et les lignes à ignorer du fichier.");
        }
    }
}
