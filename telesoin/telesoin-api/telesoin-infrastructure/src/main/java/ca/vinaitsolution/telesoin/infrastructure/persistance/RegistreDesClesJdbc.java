package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Registre du cycle de vie des clés (Devis 16.10, ADR-0060, Liquibase 104), en ajout seul. */
@Repository
public class RegistreDesClesJdbc implements RegistreDesCles {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public RegistreDesClesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(EvenementDeCle evenement) {
        jdbc.update("insert into registre_des_cles (identifiant, etablissement, nature, version_de_cle, par, le, motif) "
                        + "values (:identifiant, :etablissement, :nature, :version, :par, :le, :motif)",
                new MapSqlParameterSource("identifiant", dialecte.versBase(evenement.identifiant()))
                        .addValue("etablissement", evenement.etablissement().code())
                        .addValue("nature", evenement.nature().name())
                        .addValue("version", evenement.versionDeCle())
                        .addValue("par", evenement.par())
                        .addValue("le", LocalDateTime.ofInstant(evenement.le(), ZoneOffset.UTC))
                        .addValue("motif", evenement.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvenementDeCle> historique(IdentifiantEtablissement etablissement) {
        return jdbc.query("select identifiant, nature, version_de_cle, par, le, motif from registre_des_cles "
                        + "where etablissement = :etablissement order by le, identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()),
                (ligne, rang) -> new EvenementDeCle(dialecte.lireUuid(ligne, "identifiant"), etablissement,
                        NatureDEvenementDeCle.valueOf(ligne.getString("nature")), ligne.getString("version_de_cle"),
                        ligne.getString("par"), ligne.getObject("le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        ligne.getString("motif")));
    }
}
