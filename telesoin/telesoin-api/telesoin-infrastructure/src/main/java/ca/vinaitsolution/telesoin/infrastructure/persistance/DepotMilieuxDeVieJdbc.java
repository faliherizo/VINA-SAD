package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des milieux de vie déclarés (addenda 1, Q15; Liquibase 210; ADR-0172). Une déclaration s'insère et
 * ne se réécrit jamais : la base, sur PostgreSQL, refuse toute mise à jour ou suppression hors destruction sur
 * instruction.
 */
@Repository
public class DepotMilieuxDeVieJdbc implements DepotMilieuxDeVie {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotMilieuxDeVieJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void declarer(MilieuDeVie milieu) {
        MilieuDeVie.Lieu lieu = milieu.lieu();
        jdbc.update("insert into milieu_de_vie (identifiant, etablissement, usager_id, type_valeur_id, ressource_id, "
                + "precision_milieu, adresse, depuis, declare_par, declare_le) values (:identifiant, :etablissement, "
                + ":usager, :type, :ressource, :precision, :adresse, :depuis, :par, :le)",
                new MapSqlParameterSource("identifiant", milieu.identifiant())
                        .addValue("etablissement", milieu.etablissement().code())
                        .addValue("usager", milieu.usager().valeur()).addValue("type", lieu.type().valeur())
                        .addValue("ressource", dialecte.versBase(lieu.ressource().orElse(null)), dialecte.typeUuid())
                        .addValue("precision", lieu.precision().orElse(null), Types.VARCHAR)
                        .addValue("adresse", lieu.adresse()).addValue("depuis", milieu.depuis())
                        .addValue("par", milieu.declaration().par())
                        .addValue("le", LocalDateTime.ofInstant(milieu.declaration().le(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MilieuDeVie> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query("select identifiant, usager_id, type_valeur_id, ressource_id, precision_milieu, adresse, "
                + "depuis, declare_par, declare_le from milieu_de_vie where etablissement = :etablissement "
                + "and usager_id = :usager order by depuis, declare_le, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()), lecture(contexte.etablissement()));
    }

    private RowMapper<MilieuDeVie> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> new MilieuDeVie(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), etablissement,
                new MilieuDeVie.Lieu(new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "ressource_id")),
                        Optional.ofNullable(ligne.getString("precision_milieu")), ligne.getString("adresse")),
                ligne.getObject("depuis", LocalDate.class),
                new MilieuDeVie.Declaration(ligne.getString("declare_par"),
                        ligne.getObject("declare_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
