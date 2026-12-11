package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracés des routes exécutées (critère 6.6; ADR-0207, Liquibase 247), par intervenant et par jour. Une position déjà
 * reçue au même instant est ignorée : renvoyer un lot ne double rien.
 */
@Repository
public class DepotTracesExecuteesJdbc implements DepotTracesExecutees {

    private static final Upsert AJOUTER = Upsert.dans("position_de_route_executee").colonne("etablissement", ":etab")
            .colonne("intervenant", ":intervenant").colonne("jour", ":jour").colonne("relevee_a", ":le")
            .colonne("latitude", ":latitude").colonne("longitude", ":longitude")
            .surLaCle("etablissement", "intervenant", "relevee_a").neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotTracesExecuteesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public int ajouter(ContexteAutorisation contexte, String intervenant, LocalDate jour,
                       List<PositionDeTrace> positions) {
        int ajoutees = 0;
        for (PositionDeTrace position : positions) {
            ajoutees += jdbc.update(dialecte.upsert(AJOUTER),
                    new MapSqlParameterSource("etab", contexte.etablissement().code())
                            .addValue("intervenant", intervenant).addValue("jour", jour)
                            .addValue("le", LocalDateTime.ofInstant(position.releveeA(), ZoneOffset.UTC))
                            .addValue("latitude", position.point().latitude())
                            .addValue("longitude", position.point().longitude()));
        }
        return ajoutees;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PositionDeTrace> de(ContexteAutorisation contexte, String intervenant, LocalDate jour) {
        return jdbc.query("select relevee_a, latitude, longitude from position_de_route_executee "
                        + "where etablissement = :etab and intervenant = :intervenant and jour = :jour order by relevee_a",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("intervenant", intervenant)
                        .addValue("jour", jour), DepotTracesExecuteesJdbc::lire);
    }

    @Override
    @Transactional
    public int oublierAvant(ContexteAutorisation contexte, LocalDate premierJourConserve) {
        return jdbc.update("delete from position_de_route_executee where etablissement = :etab and jour < :jour",
                new MapSqlParameterSource("etab", contexte.etablissement().code())
                        .addValue("jour", premierJourConserve));
    }

    private static PositionDeTrace lire(ResultSet ligne, int rang) throws SQLException {
        return new PositionDeTrace(ligne.getObject("relevee_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                new Coordonnees(ligne.getDouble("latitude"), ligne.getDouble("longitude")));
    }
}
