package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Langue d'un libellé, par son code ISO 639-1 ({@code fr}, {@code en}) — critère 1.2, ADR-0087.
 *
 * <p>Les langues offertes ne sont pas énumérées dans le code : ce sont celles dont un fichier de
 * référence est livré, et le {@link CatalogueDesLibelles} refuse les autres.
 */
public record LangueDeLibelle(String code) implements Comparable<LangueDeLibelle> {

    /* Déclarée avant FRANCAIS : l'initialisation statique suit l'ordre du texte. */
    private static final Pattern FORME = Pattern.compile("[a-z]{2}");

    /** Le français, langue de la plateforme (Charte de la langue française, Contrat 10.03). */
    public static final LangueDeLibelle FRANCAIS = new LangueDeLibelle("fr");

    public LangueDeLibelle {
        code = code == null ? null : code.trim().toLowerCase(Locale.ROOT);
        if (code == null || !FORME.matcher(code).matches()) {
            throw new LibelleInvalide("refus.domaine.libelle.code-langue-deux-lettres-fr",
                    "« {{code}} » n'est pas un code de langue à deux lettres (fr, en).",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    /**
     * La langue d'une étiquette IETF ({@code fr-CA}, {@code en-US,en;q=0.9}) : ses deux premières lettres,
     * le français à défaut d'une étiquette lisible.
     */
    public static LangueDeLibelle depuisEtiquette(String etiquette) {
        if (etiquette == null || etiquette.length() < 2) {
            return FRANCAIS;
        }
        String prefixe = etiquette.trim().substring(0, 2).toLowerCase(Locale.ROOT);
        return FORME.matcher(prefixe).matches() ? new LangueDeLibelle(prefixe) : FRANCAIS;
    }

    @Override
    public int compareTo(LangueDeLibelle autre) {
        return code.compareTo(autre.code);
    }

    @Override
    public String toString() {
        return code;
    }
}
