package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Incompatibilités de permissions d'un établissement (critère 18.8; ADR-0082, Liquibase 123). Une règle levée
 * reçoit sa levée et reste inscrite : aucune ligne ne s'efface.
 */
@Repository
public class DepotIncompatibilitesDePermissionsJdbc implements DepotIncompatibilitesDePermissions {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotIncompatibilitesDePermissionsJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncompatibiliteDePermissions> enVigueur(IdentifiantEtablissement etablissement) {
        return jdbc.query("select identifiant, etablissement, premiere, seconde, motif, declaree_par, declaree_le "
                        + "from incompatibilite_permissions where etablissement = :etab and levee_le is null "
                        + "order by premiere, seconde",
                new MapSqlParameterSource("etab", etablissement.code()), this::lire);
    }

    @Override
    @Transactional
    public void declarer(IncompatibiliteDePermissions regle) {
        jdbc.update("insert into incompatibilite_permissions (identifiant, etablissement, premiere, seconde, motif, "
                        + "declaree_par, declaree_le) values (:id, :etab, :premiere, :seconde, :motif, :par, :le)",
                new MapSqlParameterSource("id", regle.identifiant()).addValue("etab", regle.etablissement().code())
                        .addValue("premiere", regle.premiere()).addValue("seconde", regle.seconde())
                        .addValue("motif", regle.motif()).addValue("par", regle.declaration().par())
                        .addValue("le", utc(regle.declaration().le())));
    }

    @Override
    @Transactional
    public void lever(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion levee) {
        jdbc.update("update incompatibilite_permissions set levee_par = :par, levee_le = :le where identifiant = :id "
                        + "and etablissement = :etab and levee_le is null",
                new MapSqlParameterSource("id", identifiant).addValue("etab", etablissement.code())
                        .addValue("par", levee.par()).addValue("le", utc(levee.le())));
    }

    private IncompatibiliteDePermissions lire(ResultSet ligne, int rang) throws SQLException {
        return new IncompatibiliteDePermissions(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("premiere"),
                ligne.getString("seconde"), ligne.getString("motif"),
                new SignatureDeVersion(ligne.getString("declaree_par"),
                        ligne.getObject("declaree_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
