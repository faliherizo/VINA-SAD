package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Lieux déjà localisés (ADR-0062, Liquibase 106) : une adresse ne se géocode qu'une fois par établissement. */
@Repository
public class DepotLieuxJdbc implements DepotLieux {

    private static final Upsert RETENIR = Upsert.dans("lieu_localise").colonne("etablissement", ":etablissement")
            .colonne("adresse", ":adresse").colonne("latitude", ":latitude").colonne("longitude", ":longitude")
            .colonne("localise_le", ":le").surChaqueCle(List.of("etablissement", "adresse")).neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotLieuxJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Coordonnees> lieu(IdentifiantEtablissement etablissement, AdresseNormalisee adresse) {
        return jdbc.query("select latitude, longitude from lieu_localise where etablissement = :etablissement "
                        + "and adresse = :adresse", parametres(etablissement, adresse),
                (ligne, rang) -> new Coordonnees(ligne.getDouble("latitude"), ligne.getDouble("longitude")))
                .stream().findFirst();
    }

    @Override
    @Transactional
    public void retenir(IdentifiantEtablissement etablissement, AdresseNormalisee adresse, Coordonnees coordonnees,
                        Instant le) {
        jdbc.update(dialecte.upsert(RETENIR),
                parametres(etablissement, adresse).addValue("latitude", coordonnees.latitude())
                        .addValue("longitude", coordonnees.longitude())
                        .addValue("le", LocalDateTime.ofInstant(le, ZoneOffset.UTC)));
    }

    private static MapSqlParameterSource parametres(IdentifiantEtablissement etablissement, AdresseNormalisee adresse) {
        return new MapSqlParameterSource("etablissement", etablissement.code()).addValue("adresse", adresse.valeur());
    }
}
