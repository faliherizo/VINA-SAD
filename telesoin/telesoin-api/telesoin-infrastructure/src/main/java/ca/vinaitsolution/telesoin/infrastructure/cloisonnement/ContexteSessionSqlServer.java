package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

/**
 * SQL Server et Azure SQL : {@code SESSION_CONTEXT} aux clés {@code telesoin.etablissement} et
 * {@code telesoin.contournement}, lues par les prédicats de la Security Policy
 * {@code telesoin_cloisonnement.cloisonnement_par_etablissement} (Liquibase 270, ADR-0223).
 *
 * <p>Pas de rôle à endosser : une Security Policy s'applique à tout utilisateur, propriétaire compris. Les migrations
 * passent par le contournement {@code migration}, que les prédicats admettent. Une valeur vide est posée nulle, que
 * les prédicats n'égalent à rien : sans portée, une table cloisonnée ne rend rien.
 *
 * <p>{@code @read_only = 0} : la connexion retourne au pool, et son prochain emprunt pose une autre portée.
 */
public final class ContexteSessionSqlServer implements ContexteSession {

    private static final String POSER = """
            exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = ?, @read_only = 0;
            exec sys.sp_set_session_context @key = N'telesoin.contournement', @value = ?, @read_only = 0;
            """;

    @Override
    public Sgbd sgbd() {
        return Sgbd.SQL_SERVER;
    }

    @Override
    public void ouvrir(Connection connexion, PorteeDeLaBase portee) throws SQLException {
        try (PreparedStatement instruction = connexion.prepareStatement(POSER)) {
            lier(instruction, 1, portee.etablissement());
            lier(instruction, 2, portee.contournement());
            instruction.execute();
        }
    }

    private static void lier(PreparedStatement instruction, int position, String valeur) throws SQLException {
        if (valeur.isEmpty()) {
            instruction.setNull(position, Types.NVARCHAR);
        } else {
            instruction.setString(position, valeur);
        }
    }
}
