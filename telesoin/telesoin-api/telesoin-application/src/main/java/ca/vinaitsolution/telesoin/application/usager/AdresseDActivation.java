package ca.vinaitsolution.telesoin.application.usager;

import java.util.Optional;

/**
 * L'adresse publique de la page d'activation (US-644) : l'origine de l'interface web vue de l'usager, sans laquelle
 * un lien envoyé par courriel ou texto ne mènerait nulle part. Absente, les canaux à distance sont indisponibles; le
 * lien remis à l'écran ou par lettre se complète dans le navigateur du personnel, sur sa propre origine.
 */
public final class AdresseDActivation {

    /** L'adresse de la page d'activation; le jeton passe dans le fragment, que ni serveur ni journal ne reçoit. */
    public static final String CHEMIN = "/activation#jeton=";

    private final Optional<String> origine;

    public AdresseDActivation(String originePublique) {
        this.origine = Optional.ofNullable(originePublique).map(String::strip).filter(valeur -> !valeur.isEmpty())
                .map(valeur -> valeur.endsWith("/") ? valeur.substring(0, valeur.length() - 1) : valeur);
    }

    /** Vrai si l'origine publique est déclarée. */
    public boolean estConfiguree() {
        return origine.isPresent();
    }

    /** Le lien relatif, complété par le navigateur qui l'affiche. */
    public static String relative(String jeton) {
        return CHEMIN + jeton;
    }

    /** L'adresse de la page de connexion, pour un avis qui part à distance (US-647). */
    public String connexion() {
        return origine.orElseThrow(() -> new IllegalStateException("Aucune origine publique déclarée.")) + "/connexion";
    }

    /**
     * Le marqueur que porte le lien d'une invitation venue de la demande de l'usager (US-650) : la page d'activation
     * n'y demande aucun code de remise. Il ne décide de rien — le serveur lit l'origine sur l'invitation —, il ne fait
     * qu'éviter de demander à l'usager un code qu'il n'a jamais reçu.
     */
    public static final String MARQUEUR_DE_LA_DEMANDE = "&demande=1";

    /** Le lien complet d'une invitation venue d'une demande, pour le courriel de la fiche. */
    public String completeDeLaDemande(String jeton) {
        return complete(jeton) + MARQUEUR_DE_LA_DEMANDE;
    }

    /** Le lien complet, pour un message qui part à distance. */
    public String complete(String jeton) {
        return origine.orElseThrow(() -> new IllegalStateException("Aucune origine publique déclarée.")) + CHEMIN
                + jeton;
    }
}
