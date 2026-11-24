package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Appareils mobiles enregistrés pour les notifications poussées (ADR-0095, Liquibase 136). */
@Repository
public class DepotJetonsDAppareilJdbc implements DepotJetonsDAppareil {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotJetonsDAppareilJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(JetonDAppareil jeton) {
        jdbc.update("insert into jeton_d_appareil (etablissement, jeton, utilisateur, plateforme, enregistre_le) values "
                + "(:etab, :jeton, :utilisateur, :plateforme, :le) on conflict (etablissement, jeton) do update set "
                + "utilisateur = excluded.utilisateur, plateforme = excluded.plateforme, "
                + "enregistre_le = excluded.enregistre_le", new MapSqlParameterSource("etab",
                jeton.etablissement().code()).addValue("jeton", jeton.jeton())
                .addValue("utilisateur", jeton.utilisateur()).addValue("plateforme", jeton.plateforme().name())
                .addValue("le", LocalDateTime.ofInstant(jeton.enregistreLe(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<JetonDAppareil> deLUtilisateur(IdentifiantEtablissement etablissement, String utilisateur) {
        return jdbc.query("select etablissement, jeton, utilisateur, plateforme, enregistre_le from jeton_d_appareil "
                        + "where etablissement = :etab and utilisateur = :utilisateur order by enregistre_le, jeton",
                new MapSqlParameterSource("etab", etablissement.code()).addValue("utilisateur", utilisateur),
                (ligne, rang) -> new JetonDAppareil(new IdentifiantEtablissement(ligne.getString("etablissement")),
                        ligne.getString("utilisateur"), ligne.getString("jeton"),
                        JetonDAppareil.Plateforme.valueOf(ligne.getString("plateforme")),
                        ligne.getObject("enregistre_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, String jeton) {
        jdbc.update("delete from jeton_d_appareil where etablissement = :etab and jeton = :jeton",
                new MapSqlParameterSource("etab", etablissement.code()).addValue("jeton", jeton));
    }
}
