package ca.vinaitsolution.telesoin.domain.analytique;

/**
 * Mot de passe d'un compte de lecture analytique (critère 11.3, ADR-0098).
 *
 * <p>Généré, jamais choisi : il est montré une seule fois à l'exploitation, qui le remet à l'établissement, et la
 * base n'en reçoit que le vérificateur SCRAM. Sa forme écrite est masquée pour qu'aucune trace ne l'emporte.
 */
public record MotDePasseDeLecture(String valeur) {

    public static final int LONGUEUR_MINIMALE = 24;
    private static final int LONGUEUR_MAXIMALE = 200;

    public MotDePasseDeLecture {
        if (valeur == null || valeur.length() < LONGUEUR_MINIMALE || valeur.length() > LONGUEUR_MAXIMALE) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.mot-passe-lecture-compte-24-200-caracteres",
                    "Un mot de passe de lecture compte de 24 à 200 caractères.");
        }
    }

    @Override
    public String toString() {
        return "********";
    }
}
