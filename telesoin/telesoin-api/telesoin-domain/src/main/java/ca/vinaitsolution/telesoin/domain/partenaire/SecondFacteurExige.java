package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Le second facteur qu'un type de prestataire exige de ses comptes (critères 8.2 et 8.3; addenda no 3, Q16;
 * ADR-0234).
 *
 * <p>Les comptes des partenaires sont gérés dans la solution, hors du service d'identités de l'établissement :
 * l'authentification multifacteur leur est <strong>obligatoire</strong>. Le réglage par type ne choisit donc que
 * <em>quel</em> second facteur, jamais s'il y en a un. Aucune valeur ne veut dire « aucun » : ce qu'on ne peut pas
 * écrire, on ne peut pas le publier par erreur. Un facteur plus fort (clé matérielle, par exemple) s'ajouterait ici
 * comme une valeur de plus, sans rouvrir la question.
 */
public enum SecondFacteurExige {

    /** Code à six chiffres d'une application d'authentification (TOTP, RFC 6238) : le facteur de la plateforme. */
    APPLICATION_D_AUTHENTIFICATION;

    /** Le facteur des types qui n'en nomment pas, et celui que la migration donne aux types qui n'en exigeaient aucun. */
    public static SecondFacteurExige parDefaut() {
        return APPLICATION_D_AUTHENTIFICATION;
    }
}
