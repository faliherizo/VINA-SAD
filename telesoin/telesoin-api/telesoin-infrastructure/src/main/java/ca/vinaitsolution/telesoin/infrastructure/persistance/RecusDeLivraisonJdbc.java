package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reçus de livraison à relire (critère 6.5, ADR-0109, Liquibase 148). La relecture s'ajoute au journal des
 * livraisons à la suite des tentatives de l'envoi — le journal reste en ajout seul —, et le reçu relu est marqué
 * comme tel dans la même transaction. Un seul passage à la fois, sous le verrou des tâches planifiées (ADR-0049) :
 * le rang de la ligne ajoutée ne se dispute pas.
 */
@Repository
public class RecusDeLivraisonJdbc implements RecusDeLivraison {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public RecusDeLivraisonJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecuARelire> aRelire(Instant acceptesAuPlusTard, int limite) {
        return jdbc.query("select etablissement, ticket, envoi_id, jeton, accepte_le from recu_a_relire "
                        + "where relu_le is null and accepte_le <= :avant order by accepte_le, ticket "
                        + dialecte.limiter(":limite"),
                new MapSqlParameterSource("avant", utc(acceptesAuPlusTard)).addValue("limite", limite),
                this::recu);
    }

    @Override
    @Transactional
    public void consigner(ReleveDuRecu releve) {
        RecuARelire recu = releve.recu();
        MapSqlParameterSource parametres = new MapSqlParameterSource("etab", recu.etablissement().code())
                .addValue("ticket", recu.ticket()).addValue("id", recu.envoi()).addValue("le", utc(releve.le()))
                .addValue("issue", releve.issue().name())
                .addValue("detail", BoiteDEnvoiJdbc.tronquer(releve.detail()));
        jdbc.update("update recu_a_relire set relu_le = :le where etablissement = :etab and ticket = :ticket",
                parametres);
        jdbc.update("insert into livraison_de_notification (envoi_id, etablissement, numero, le, issue, detail) "
                + "select :id, :etab, coalesce(max(numero), 0) + 1, :le, :issue, :detail from "
                + "livraison_de_notification where envoi_id = :id", parametres);
    }

    private RecuARelire recu(ResultSet ligne, int rang) throws SQLException {
        return new RecuARelire(dialecte.lireUuid(ligne, "envoi_id"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new RecuAttendu(ligne.getString("ticket"), ligne.getString("jeton")),
                ligne.getObject("accepte_le", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }
}
