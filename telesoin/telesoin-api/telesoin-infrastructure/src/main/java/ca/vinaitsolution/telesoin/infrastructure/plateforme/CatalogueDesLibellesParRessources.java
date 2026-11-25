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

    private final ClassLoader chargeur;

    public CatalogueDesLibellesParRessources() {
        this(CatalogueDesLibellesParRessources.class.getClassLoader());
    }

    CatalogueDesLibellesParRessources(ClassLoader chargeur) {
        this.chargeur = chargeur;
    }

    public CatalogueDesLibelles charger() {
        Map<LangueDeLibelle, Map<CleDeLibelle, String>> parLangue = new LinkedHashMap<>();
        for (String langue : LANGUES) {
            parLangue.put(new LangueDeLibelle(langue), lire(GABARIT.formatted(langue)));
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
