package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * La signature d'une version publiée ({@code signe_par}, {@code signe_a}), lue dans une ligne d'historique en ajout
 * seul (Liquibase 057; FONC-T05).
 *
 * <p>Aide neutre, partagée par les adaptateurs JDBC du paquet qui restent à porter (US-609-h7, ADR-0229) : elle vivait
 * dans l'historique JDBC des rôles, supprimé au lot h-7; l'historique des réglages (lot h-8) la lit encore.
 */
final class SignaturesDeVersionEnBase {

    private SignaturesDeVersionEnBase() {
    }

    static SignatureDeVersion lire(ResultSet ligne) throws SQLException {
        return new SignatureDeVersion(ligne.getString("signe_par"), InstantsEnBase.lire(ligne, "signe_a"));
    }
}
