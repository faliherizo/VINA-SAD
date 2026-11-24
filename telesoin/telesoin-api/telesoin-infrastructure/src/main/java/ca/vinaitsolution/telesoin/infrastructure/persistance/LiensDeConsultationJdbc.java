package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Les liens entre occurrences et consultations consignées (critère 5.8; ADR-0076, Liquibase 118), en ajout seul. */
@Repository
public class LiensDeConsultationJdbc implements DepotLiensDeConsultation {

    private final NamedParameterJdbcTemplate jdbc;

    public LiensDeConsultationJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void lier(LienDeConsultation lien) {
        jdbc.update("insert into lien_consultation_occurrence (occurrence_id, consultation_id, etablissement, relie_par, "
                        + "relie_le) values (:occurrence, :consultation, :etab, :par, :le) on conflict do nothing",
                new MapSqlParameterSource("occurrence", lien.occurrence()).addValue("consultation", lien.consultation())
                        .addValue("etab", lien.etablissement().code()).addValue("par", lien.par())
                        .addValue("le", LocalDateTime.ofInstant(lien.le(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LienDeConsultation> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
        return jdbc.query("select occurrence_id, consultation_id, etablissement, relie_par, relie_le "
                        + "from lien_consultation_occurrence where etablissement = :etab and occurrence_id = :occurrence "
                        + "order by relie_le, consultation_id",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("occurrence", occurrence),
                (ligne, rang) -> new LienDeConsultation(ligne.getObject("occurrence_id", UUID.class),
                        ligne.getObject("consultation_id", UUID.class),
                        new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("relie_par"),
                        ligne.getObject("relie_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
