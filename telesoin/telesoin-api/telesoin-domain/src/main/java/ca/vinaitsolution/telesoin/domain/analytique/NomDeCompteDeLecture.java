package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Nom d'un compte PostgreSQL de lecture analytique (critère 11.3, ADR-0098) : {@code bi_}, puis des minuscules,
 * chiffres ou soulignés.
 *
 * <p>Le nom devient un identifiant de rôle de la base, que la migration crée par {@code format('%I')}; le
 * contraindre ici refuse d'avance tout nom qui demanderait à être cité, et le préfixe le distingue au premier coup
 * d'œil des rôles de l'application.
 */
public record NomDeCompteDeLecture(String valeur) {

    private static final Pattern FORME = Pattern.compile("bi_[a-z0-9_]{3,40}");
    private static final int SUFFIXE_AU_PLUS = 20;

    public NomDeCompteDeLecture {
        if (valeur == null || !FORME.matcher(valeur).matches()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.nom-compte-lecture-invalide-bi-suivi-40",
                    "Nom de compte de lecture invalide : « {{valeur}} » — « bi_ » suivi de 3 à 40 minuscules, "
                    + "chiffres ou soulignés.",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    /**
     * Le nom d'un compte de cet établissement : {@code bi_<code>_<usage>}, sans accents ni ponctuation. Le code de
     * l'établissement y figure pour qu'un rôle lu dans les journaux de la base se rattache sans recoupement.
     */
    public static NomDeCompteDeLecture pour(IdentifiantEtablissement etablissement, String usage) {
        String suffixe = simplifier(usage == null ? "" : usage);
        if (suffixe.isEmpty()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.nommez-usage-compte-exemple-powerbi",
                    "Nommez l'usage du compte, par exemple « powerbi ».");
        }
        suffixe = suffixe.substring(0, Math.min(SUFFIXE_AU_PLUS, suffixe.length()));
        String code = simplifier(etablissement.code());
        return new NomDeCompteDeLecture("bi_" + code.substring(0, Math.min(SUFFIXE_AU_PLUS, code.length())) + "_"
                + suffixe);
    }

    private static String simplifier(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    @Override
    public String toString() {
        return valeur;
    }
}
