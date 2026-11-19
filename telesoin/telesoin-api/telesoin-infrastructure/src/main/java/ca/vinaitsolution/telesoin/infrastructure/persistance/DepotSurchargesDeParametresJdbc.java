package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC de l'historique des surcharges locales (ADR-0024) : ajout seul, aucune mise à jour.
 *
 * <p>Les instants sont écrits et lus en UTC, comme Hibernate le fait pour les autres tables
 * ({@code hibernate.jdbc.time_zone}) : deux historiques voisins ne doivent pas se lire à deux heures.
 */
@Repository
public class DepotSurchargesDeParametresJdbc implements DepotSurchargesDeParametres {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotSurchargesDeParametresJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurchargeDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
        return jdbc.query("select niveau, code_lieu, cle, valeur, effectif_du, auteur, saisie_a from parametre_localise "
                        + "where etablissement = :etablissement and module_cle = :module",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("module", module.valeur()),
                (ligne, rang) -> new SurchargeDeParametre(
                        new CibleDeSurcharge(ligne.getString("niveau"), ligne.getString("code_lieu")), module,
                        ligne.getString("cle"), Optional.ofNullable(ligne.getString("valeur")),
                        ligne.getObject("effectif_du", LocalDate.class), ligne.getString("auteur"),
                        ligne.getObject("saisie_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeParametre surcharge) {
        jdbc.update("insert into parametre_localise (etablissement, niveau, code_lieu, module_cle, cle, saisie_a, "
                        + "valeur, effectif_du, auteur) values (:etablissement, :niveau, :lieu, :module, :cle, :saisie, "
                        + ":valeur, :effectif, :auteur)",
                new MapSqlParameterSource("etablissement", etablissement.code())
                        .addValue("niveau", surcharge.cible().niveau())
                        .addValue("lieu", surcharge.cible().code())
                        .addValue("module", surcharge.module().valeur())
                        .addValue("cle", surcharge.cle())
                        .addValue("saisie", LocalDateTime.ofInstant(surcharge.saisieA(), ZoneOffset.UTC))
                        .addValue("valeur", surcharge.valeur().orElse(null), java.sql.Types.VARCHAR)
                        .addValue("effectif", surcharge.effectifDu())
                        .addValue("auteur", surcharge.auteur()));
    }
}
