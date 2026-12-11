package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Avis d'affectation et leur prise de connaissance (critère 6.5; ADR-0069, Liquibase 113), en ajout seul. */
@Repository
public class DepotAvisDAffectationJdbc implements DepotAvisDAffectation {

    private static final String LECTURE = "select a.identifiant, a.etablissement, a.intervenant, a.occurrence_id, "
            + "a.debut, a.nature, a.motif, a.par, a.le, p.le as pris_le from avis_d_affectation a "
            + "left join prise_de_connaissance_d_avis p on p.avis_id = a.identifiant where a.etablissement = :etab ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAvisDAffectationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    @Transactional
    public void ajouter(List<AvisDAffectation> avis) {
        for (AvisDAffectation un : avis) {
            jdbc.update("insert into avis_d_affectation (identifiant, etablissement, intervenant, occurrence_id, debut, "
                    + "nature, motif, par, le) values (:id, :etab, :intervenant, :occurrence, :debut, :nature, :motif, "
                    + ":par, :le)", new MapSqlParameterSource("id", un.identifiant())
                    .addValue("etab", un.etablissement().code()).addValue("intervenant", un.intervenant())
                    .addValue("occurrence", un.occurrence()).addValue("debut", utc(un.debut()))
                    .addValue("nature", un.nature().name()).addValue("motif", un.motif()).addValue("par", un.par())
                    .addValue("le", utc(un.le())));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvisDAffectation> deLIntervenant(ContexteAutorisation contexte, String intervenant, Instant depuis) {
        return jdbc.query(LECTURE + "and a.intervenant = :intervenant and a.le >= :depuis order by a.le desc, "
                + "a.identifiant", new MapSqlParameterSource("etab", contexte.etablissement().code())
                .addValue("intervenant", intervenant).addValue("depuis", utc(depuis)), this::lire);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AvisDAffectation> avis(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(LECTURE + "and a.identifiant = :id", new MapSqlParameterSource("etab",
                contexte.etablissement().code()).addValue("id", identifiant), this::lire)
                .stream().findFirst();
    }

    /** Une seconde prise de connaissance ne s'inscrit pas : la première date fait foi. */
    @Override
    @Transactional
    public void prendreConnaissance(ContexteAutorisation contexte, UUID identifiant, Instant le) {
        jdbc.update("insert into prise_de_connaissance_d_avis (avis_id, etablissement, le) select a.identifiant, "
                + "a.etablissement, :le from avis_d_affectation a where a.identifiant = :id and a.etablissement = :etab "
                + "and not exists (select 1 from prise_de_connaissance_d_avis p where p.avis_id = a.identifiant)",
                new MapSqlParameterSource("id", identifiant).addValue("etab", contexte.etablissement().code())
                        .addValue("le", utc(le)));
    }

    private AvisDAffectation lire(ResultSet ligne, int rang) throws SQLException {
        LocalDateTime pris = ligne.getObject("pris_le", LocalDateTime.class);
        return new AvisDAffectation(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("intervenant"),
                dialecte.lireUuid(ligne, "occurrence_id"),
                ligne.getObject("debut", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                AvisDAffectation.Nature.valueOf(ligne.getString("nature")), ligne.getString("motif"),
                ligne.getString("par"), ligne.getObject("le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                Optional.ofNullable(pris).map(lu -> lu.toInstant(ZoneOffset.UTC)));
    }
}
