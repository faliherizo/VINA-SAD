package ca.vinaitsolution.telesoin.domain.analytique;

/**
 * La tranche de lignes demandée à une vue analytique (critère 11.3, ADR-0098).
 *
 * <p>Bornée : un aperçu, une page de flux ou un export ne lit jamais une vue entière d'un trait. L'export CSV va
 * jusqu'à {@link #TAILLE_AU_PLUS} lignes et dit s'il en reste.
 */
public record PageDeLecture(long decalage, int taille) {

    public static final int TAILLE_AU_PLUS = 50_000;

    public PageDeLecture {
        if (decalage < 0) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.decalage-page-jamais-negatif",
                    "Le décalage d'une page n'est jamais négatif.");
        }
        if (taille < 1 || taille > TAILLE_AU_PLUS) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.page-compte-50-000-lignes",
                    "Une page compte de 1 à 50 000 lignes.");
        }
    }

    public static PageDeLecture premieres(int taille) {
        return new PageDeLecture(0, taille);
    }
}
