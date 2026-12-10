package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Une version publiée des réglages d'un module pour un établissement (FONC-T05).
 *
 * <p>Les réglages en vigueur se remplacent en bloc (DYN-SA-05); chaque remplacement qui change
 * effectivement une valeur publie une version, immuable et signée, numérotée à la suite.
 *
 * @param valeurs valeurs canoniques telles qu'enregistrées, défauts compris
 */
public record VersionDeReglages(CleDeModule module, int numero, SortedMap<String, String> valeurs,
                                SignatureDeVersion signature) {

    public VersionDeReglages {
        if (module == null || signature == null) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.version-reglages-porte-module-signature",
                    "Une version de réglages porte son module et sa signature.");
        }
        if (numero < 1) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.versions-reglages-numerotent-partir",
                    "Les versions de réglages se numérotent à partir de 1.");
        }
        valeurs = Collections.unmodifiableSortedMap(new TreeMap<>(valeurs == null ? Map.of() : valeurs));
    }

    /** La première version des réglages si {@code precedente} est absente, sinon celle qui la suit. */
    public static VersionDeReglages publier(ConfigurationDeModule configuration, VersionDeReglages precedente,
                                            SignatureDeVersion signature) {
        int numero = precedente == null ? 1 : precedente.numero() + 1;
        return new VersionDeReglages(configuration.module(), numero, configuration.valeurs(), signature);
    }

    /** Vrai si cette version décrit exactement la configuration : rien à publier. */
    public boolean decrit(ConfigurationDeModule configuration) {
        return module.equals(configuration.module()) && valeurs.equals(configuration.valeurs());
    }
}
