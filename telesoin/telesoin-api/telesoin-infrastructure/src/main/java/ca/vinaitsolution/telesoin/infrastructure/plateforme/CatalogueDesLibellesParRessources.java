package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Les libellés livrés de l'interface (critère 1.2, ADR-0087), lus dans
 * {@code i18n/interface_<langue>.properties}, en UTF-8.
 *
 * <p>Une langue s'ajoute par un fichier et par son code ici; le catalogue refuse un fichier qui déclare
 * une clé inconnue du français ou dont les paramètres en diffèrent, et sert le français pour une clé
 * qu'il ne traduit pas (ADR-0108).
 */
public final class CatalogueDesLibellesParRessources {

    static final List<String> LANGUES = List.of("fr", "en");
    private static final String GABARIT = "i18n/interface_%s.properties";
    /** Les refus rédigés par le gestionnaire des erreurs (ADR-0121), mêmes règles que les libellés. */
    private static final String GABARIT_DES_REFUS = "i18n/refus_%s.properties";

    /** Les libellés des valeurs codées que le serveur expose (ADR-0123), mêmes règles que les libellés. */
    private static final String GABARIT_DES_VALEURS = "i18n/valeurs_%s.properties";

    private final ClassLoader chargeur;
    private final String gabarit;

    public CatalogueDesLibellesParRessources() {
        this(CatalogueDesLibellesParRessources.class.getClassLoader());
    }

    CatalogueDesLibellesParRessources(ClassLoader chargeur) {
        this(chargeur, GABARIT);
    }

    private CatalogueDesLibellesParRessources(ClassLoader chargeur, String gabarit) {
        this.chargeur = chargeur;
        this.gabarit = gabarit;
    }

    /** Les refus du serveur, par langue (ADR-0121) : un fichier incohérent empêche le démarrage. */
    public static CatalogueDesLibellesParRessources desRefus() {
        return new CatalogueDesLibellesParRessources(CatalogueDesLibellesParRessources.class.getClassLoader(),
                GABARIT_DES_REFUS);
    }

    /** Les libellés des valeurs codées exposées par le serveur, par langue (ADR-0123). */
    public static CatalogueDesLibellesParRessources desValeurs() {
        return new CatalogueDesLibellesParRessources(CatalogueDesLibellesParRessources.class.getClassLoader(),
                GABARIT_DES_VALEURS);
    }

    public CatalogueDesLibelles charger() {
        Map<LangueDeLibelle, Map<CleDeLibelle, String>> parLangue = new LinkedHashMap<>();
        for (String langue : LANGUES) {
            parLangue.put(new LangueDeLibelle(langue), lire(gabarit.formatted(langue)));
        }
        return CatalogueDesLibelles.constituer(parLangue);
    }

    Map<CleDeLibelle, String> lire(String ressource) {
        try (InputStream flux = chargeur.getResourceAsStream(ressource)) {
            if (flux == null) {
                throw new IllegalStateException("Fichier de libellés introuvable : " + ressource);
            }
            Properties proprietes = new Properties();
            proprietes.load(new InputStreamReader(flux, StandardCharsets.UTF_8));
            Map<CleDeLibelle, String> valeurs = new LinkedHashMap<>();
            proprietes.stringPropertyNames().forEach(cle -> valeurs.put(new CleDeLibelle(cle), proprietes.getProperty(cle)));
            return valeurs;
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
    }
}
