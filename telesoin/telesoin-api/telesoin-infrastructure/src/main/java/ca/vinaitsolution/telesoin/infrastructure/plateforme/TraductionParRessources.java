package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Libellés traduits, lus dans {@code i18n/libelles*.properties}.
 *
 * <p>Le français du Canada est la langue de la plateforme (Charte de la langue française); une autre
 * langue s'ajoute par un fichier de ressources, sans toucher au code des modules.
 *
 * <p>Une autre langue se lit dans {@code i18n/libelles_<langue>.properties} (critère 1.2, ADR-0122), sans repli
 * implicite sur le français : une clé qui n'y est pas rédigée rend vide, et l'appelant choisit son repli en sachant
 * qu'il sert du français.
 */
public class TraductionParRessources implements TraductionDesLibelles {

    private static final String RESSOURCES = "i18n/libelles";

    private final ResourceBundle ressources;
    private final Map<LangueDeLibelle, Properties> autresLangues = new ConcurrentHashMap<>();

    public TraductionParRessources() {
        // Sans repli sur la langue de la JVM : sur un poste anglais, libelles_en ne doit pas tenir lieu du français.
        this.ressources = ResourceBundle.getBundle(RESSOURCES, Locale.CANADA_FRENCH,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }

    @Override
    public Optional<String> traduire(String cle) {
        return ressources.containsKey(cle) ? Optional.of(ressources.getString(cle)) : Optional.empty();
    }

    @Override
    public Optional<String> traduire(String cle, LangueDeLibelle langue) {
        if (LangueDeLibelle.FRANCAIS.equals(langue)) {
            return traduire(cle);
        }
        return Optional.ofNullable(autresLangues.computeIfAbsent(langue, TraductionParRessources::lire)
                .getProperty(cle));
    }

    /** Le fichier de la langue, vide s'il n'est pas livré; un fichier illisible est une erreur de livraison. */
    private static Properties lire(LangueDeLibelle langue) {
        Properties lus = new Properties();
        String chemin = "/" + RESSOURCES + "_" + langue.code() + ".properties";
        try (InputStream flux = TraductionParRessources.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                return lus;
            }
            try (Reader lecteur = new InputStreamReader(flux, StandardCharsets.UTF_8)) {
                lus.load(lecteur);
            }
            return lus;
        } catch (IOException erreur) {
            throw new UncheckedIOException("Libellés illisibles : " + chemin, erreur);
        }
    }
}
