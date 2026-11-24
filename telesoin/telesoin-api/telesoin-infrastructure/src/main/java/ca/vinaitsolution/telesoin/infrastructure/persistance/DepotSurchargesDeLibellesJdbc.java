package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.Types;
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
 * Adaptateur JDBC de l'historique des surcharges de libellés (critère 1.2, ADR-0087, Liquibase 127) :
 * ajout seul, que la base garantit; aucune mise à jour.
 *
 * <p>L'ordre de lecture est celui de la saisie, l'identifiant de ligne départageant deux saisies du même
 * instant : la plus récente fait foi.
 */
@Repository
public class DepotSurchargesDeLibellesJdbc implements DepotSurchargesDeLibelles {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotSurchargesDeLibellesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurchargeDeLibelle> historique(IdentifiantEtablissement etablissement) {
        return jdbc.query("select cle, langue, valeur, auteur, saisie_a from surcharge_de_libelle "
                        + "where etablissement = :etablissement order by saisie_a, rang",
                new MapSqlParameterSource("etablissement", etablissement.code()),
                (ligne, rang) -> new SurchargeDeLibelle(new CleDeLibelle(ligne.getString("cle")),
                        new LangueDeLibelle(ligne.getString("langue")), Optional.ofNullable(ligne.getString("valeur")),
                        ligne.getString("auteur"),
                        ligne.getObject("saisie_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeLibelle surcharge) {
        jdbc.update("insert into surcharge_de_libelle (identifiant, etablissement, cle, langue, valeur, auteur, "
                        + "saisie_a) values (:identifiant, :etablissement, :cle, :langue, :valeur, :auteur, :saisie)",
                new MapSqlParameterSource("identifiant", UUID.randomUUID())
                        .addValue("etablissement", etablissement.code())
                        .addValue("cle", surcharge.cle().valeur())
                        .addValue("langue", surcharge.langue().code())
                        .addValue("valeur", surcharge.valeur().orElse(null), Types.VARCHAR)
                        .addValue("auteur", surcharge.auteur())
                        .addValue("saisie", LocalDateTime.ofInstant(surcharge.saisieA(), ZoneOffset.UTC)));
    }
}
