package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;

/**
 * Libellés traduits, lus dans {@code i18n/libelles*.properties}.
 *
 * <p>Le français du Canada est la langue de la plateforme (Charte de la langue française); une autre
 * langue s'ajoute par un fichier de ressources, sans toucher au code des modules.
 */
public class TraductionParRessources implements TraductionDesLibelles {

    private static final String RESSOURCES = "i18n/libelles";

    private final ResourceBundle ressources;

    public TraductionParRessources() {
        this.ressources = ResourceBundle.getBundle(RESSOURCES, Locale.CANADA_FRENCH);
    }

    @Override
    public Optional<String> traduire(String cle) {
        return ressources.containsKey(cle) ? Optional.of(ressources.getString(cle)) : Optional.empty();
    }
}
