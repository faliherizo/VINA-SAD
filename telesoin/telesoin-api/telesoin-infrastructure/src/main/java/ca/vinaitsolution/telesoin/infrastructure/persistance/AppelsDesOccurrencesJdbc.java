package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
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

/**
 * Les appels tenus avec un usager, lus pour le suivi du réalisé (port {@link AppelsTenus}, du côté des
 * communications), et les liens entre occurrences et appels (critère 5.8; ADR-0074, Liquibase 116), en ajout seul.
 */
@Repository
public class AppelsDesOccurrencesJdbc implements AppelsTenus, DepotLiensDAppel {

    private final NamedParameterJdbcTemplate jdbc;

    public AppelsDesOccurrencesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Optional<Instant> instant(LocalDateTime lu) {
        return Optional.ofNullable(lu).map(valeur -> valeur.toInstant(ZoneOffset.UTC));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppelTenu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, Intervalle periode) {
        return jdbc.query("select identifiant, usager_id, ouvert_a, demarre_a, termine_a, avec_video from session_appel "
                        + "where etablissement = :etab and usager_id = :usager and ouvert_a >= :du and ouvert_a < :au "
                        + "order by ouvert_a, identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("usager", usager.valeur())
                        .addValue("du", utc(periode.debut())).addValue("au", utc(periode.fin())),
                (ligne, rang) -> new AppelTenu(ligne.getObject("identifiant", UUID.class),
                        new IdentifiantUsager(ligne.getObject("usager_id", UUID.class)),
                        ligne.getObject("ouvert_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        instant(ligne.getObject("demarre_a", LocalDateTime.class)),
                        instant(ligne.getObject("termine_a", LocalDateTime.class)), ligne.getBoolean("avec_video")));
    }

    @Override
    @Transactional
    public void lier(LienDAppel lien) {
        jdbc.update("insert into lien_appel_occurrence (occurrence_id, appel_id, etablissement, relie_par, relie_le) "
                        + "values (:occurrence, :appel, :etab, :par, :le) on conflict do nothing",
                new MapSqlParameterSource("occurrence", lien.occurrence()).addValue("appel", lien.appel())
                        .addValue("etab", lien.etablissement().code()).addValue("par", lien.par())
                        .addValue("le", utc(lien.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LienDAppel> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
        return jdbc.query("select occurrence_id, appel_id, etablissement, relie_par, relie_le from lien_appel_occurrence "
                        + "where etablissement = :etab and occurrence_id = :occurrence order by relie_le, appel_id",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("occurrence", occurrence),
                (ligne, rang) -> new LienDAppel(ligne.getObject("occurrence_id", UUID.class),
                        ligne.getObject("appel_id", UUID.class),
                        new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("relie_par"),
                        ligne.getObject("relie_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
