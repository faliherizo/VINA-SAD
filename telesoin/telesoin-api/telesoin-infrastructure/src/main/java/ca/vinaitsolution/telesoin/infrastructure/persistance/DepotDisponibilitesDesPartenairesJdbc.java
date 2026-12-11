package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Disponibilités déclarées par les partenaires (critère 8.4; ADR-0077, Liquibase 119), en ajout seul. */
@Repository
public class DepotDisponibilitesDesPartenairesJdbc implements DepotDisponibilitesDesPartenaires {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotDisponibilitesDesPartenairesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(DisponibiliteDuPartenaire une) {
        jdbc.update("insert into disponibilite_partenaire (identifiant, etablissement, partenaire_id, du, au, places, "
                        + "precision_texte, declaree_par, declaree_le) values (:id, :etab, :partenaire, :du, :au, :places, "
                        + ":precision, :par, :le)",
                new MapSqlParameterSource("id", une.identifiant()).addValue("etab", une.etablissement().code())
                        .addValue("partenaire", une.partenaire()).addValue("du", une.du()).addValue("au", une.au())
                        .addValue("places", une.places()).addValue("precision", une.precision())
                        .addValue("par", une.par()).addValue("le", LocalDateTime.ofInstant(une.le(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DisponibiliteDuPartenaire> depuis(ContexteAutorisation contexte, UUID partenaire, LocalDate jour) {
        return jdbc.query("select identifiant, etablissement, partenaire_id, du, au, places, precision_texte, "
                        + "declaree_par, declaree_le from disponibilite_partenaire where etablissement = :etab "
                        + "and partenaire_id = :partenaire and au >= :jour order by declaree_le desc, identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("partenaire", partenaire)
                        .addValue("jour", jour),
                (ligne, rang) -> new DisponibiliteDuPartenaire(dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        dialecte.lireUuid(ligne, "partenaire_id"), ligne.getObject("du", LocalDate.class),
                        ligne.getObject("au", LocalDate.class), ligne.getInt("places"),
                        ligne.getString("precision_texte"), ligne.getString("declaree_par"),
                        ligne.getObject("declaree_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
