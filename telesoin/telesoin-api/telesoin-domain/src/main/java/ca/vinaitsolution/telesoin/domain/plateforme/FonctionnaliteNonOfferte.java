package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * La fonction relève d'une fonctionnalité que l'exploitation a retirée à l'établissement (US-567, ADR-0167).
 *
 * <p>Comme pour un module inactif : « introuvable » plutôt que « refusé », et les données restent intactes.
 */
public class FonctionnaliteNonOfferte extends ModuleInactif {

    /** Clé stable de l'erreur, pour que l'interface l'explique sans analyser le message. */
    public static final String CODE = "erreur.fonctionnalite-indisponible";

    private final transient CleDeFonctionnalite fonctionnalite;

    public FonctionnaliteNonOfferte(CleDeFonctionnalite fonctionnalite) {
        super(fonctionnalite.module(), "Cette fonction (« %s ») n'est pas offerte à votre établissement."
                .formatted(fonctionnalite));
        this.fonctionnalite = fonctionnalite;
    }

    public CleDeFonctionnalite fonctionnalite() {
        return fonctionnalite;
    }
}
