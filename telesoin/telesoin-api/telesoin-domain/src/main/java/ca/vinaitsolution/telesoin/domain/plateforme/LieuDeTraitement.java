package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Où un moteur d'IA traite ce qu'on lui confie (Devis 20.3, 21.4) : un pays et une région, déclarés.
 *
 * <p>Déclarés, non déduits : aucune adresse ne dit de façon fiable où un service infonuagique traite une
 * requête. La déclaration engage qui la fait, et elle se vérifie contre le contrat du fournisseur; elle
 * est en tout cas exigée — un moteur distant sans lieu déclaré ne démarre pas.
 *
 * @param pays   code ISO 3166-1 alpha-2 (« CA » pour le Canada)
 * @param region région, province ou centre de données, en clair
 */
public record LieuDeTraitement(String pays, String region) {

    public static final String CANADA = "CA";

    /**
     * Région d'un moteur qui tourne dans la plateforme elle-même : il n'a pas d'autre hébergement que
     * celui de la plateforme, dont la région est fixée au contrat de chaque établissement (Contrat
     * 10.23.04, {@code ContratDeLicence.regionDHebergement}).
     */
    public static final String REGION_DE_LA_PLATEFORME =
            "hébergement de la plateforme (région du contrat de l'établissement)";

    private static final Pattern CODE_DE_PAYS = Pattern.compile("[A-Z]{2}");
    private static final int LONGUEUR_MAXIMALE = 120;

    public LieuDeTraitement {
        String code = pays == null ? "" : pays.strip().toUpperCase(Locale.ROOT);
        if (!CODE_DE_PAYS.matcher(code).matches()) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.pays-du-lieu-de-traitement-invalide",
                    "Le lieu de traitement d'un moteur d'IA déclare son pays par son code ISO "
                    + "à deux lettres (« CA » pour le Canada) : « {{pays}} » n'en est pas un.",
                    ParametreDeRefus.texte("pays", pays));
        }
        if (region == null || region.isBlank() || region.strip().length() > LONGUEUR_MAXIMALE) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.lieu-traitement-moteur-ia-declare-region-caracteres",
                    "Le lieu de traitement d'un moteur d'IA déclare sa région ({{longueurMaximale}} caractères "
                    + "au plus).",
                    ParametreDeRefus.nombre("longueurMaximale", LONGUEUR_MAXIMALE));
        }
        pays = code;
        region = region.strip();
    }

    /** Le lieu d'un moteur qui tourne dans la plateforme : celui de la plateforme. */
    public static LieuDeTraitement dansLaPlateforme() {
        return new LieuDeTraitement(CANADA, REGION_DE_LA_PLATEFORME);
    }

    public boolean estAuCanada() {
        return CANADA.equals(pays);
    }
}
