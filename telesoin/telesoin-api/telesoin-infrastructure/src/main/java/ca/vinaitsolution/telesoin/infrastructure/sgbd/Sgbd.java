package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.util.Arrays;
import java.util.Locale;

/**
 * Système de gestion de base de données que l'API sait servir (ADR-0213).
 *
 * <p>Le nom de configuration est celui de {@code vhp.persistance.sgbd} dans {@code vhp-socle} : le jour où Télésoin
 * adopte {@code vhp-persistance}, la propriété {@code telesoin.persistance.sgbd} se renomme sans changer de valeur.
 */
public enum Sgbd {

    POSTGRESQL("postgresql", "PostgreSQL"),
    SQL_SERVER("sqlserver", "Microsoft SQL Server"),
    /** Oracle Database 23ai (US-609-i, ADR-0260) : nom que rend le pilote {@code ojdbc11}. */
    ORACLE("oracle", "Oracle");

    private final String nomDeConfiguration;
    private final String nomDuProduit;

    Sgbd(String nomDeConfiguration, String nomDuProduit) {
        this.nomDeConfiguration = nomDeConfiguration;
        this.nomDuProduit = nomDuProduit;
    }

    /** Valeur attendue dans {@code telesoin.persistance.sgbd}. */
    public String nomDeConfiguration() {
        return nomDeConfiguration;
    }

    /** Nom que le pilote JDBC rend par {@code DatabaseMetaData#getDatabaseProductName()}. */
    public String nomDuProduit() {
        return nomDuProduit;
    }

    /**
     * Le SGBD que nomme la configuration, sans égard à la casse ni aux espaces.
     *
     * @throws SgbdNonPrisEnCharge pour un nom vide ou inconnu : l'API refuse de démarrer plutôt que de parler le
     *                             mauvais dialecte
     */
    public static Sgbd depuisLaConfiguration(String valeur) {
        String nom = valeur == null ? "" : valeur.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(sgbd -> sgbd.nomDeConfiguration.equals(nom))
                .findFirst()
                .orElseThrow(() -> new SgbdNonPrisEnCharge(valeur));
    }
}
