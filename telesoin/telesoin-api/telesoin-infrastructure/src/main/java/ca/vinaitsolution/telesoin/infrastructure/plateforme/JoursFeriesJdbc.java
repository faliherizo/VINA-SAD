package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * Jours fériés du contrat (Liquibase 244; ADR-0192), communs à la plateforme : ni établissement, ni cloisonnement.
 *
 * <p>Le même adaptateur sert l'administration de la liste et sa lecture par les calendriers du soutien et des travaux.
 * Ceux-ci la consultent jour par jour en comptant un délai : la liste est donc relevée en mémoire et relue au plus tard
 * après {@code validite}. Une inscription ou un retrait la fait relire aussitôt sur l'instance qui l'a reçu; les autres
 * instances la relisent à l'échéance (ADR-0191 : la base est le seul état partagé).
 */
public class JoursFeriesJdbc implements DepotJoursFeries, JoursFeries {

    private static final String JOURS = "select jour, libelle, libelle_en, inscrit_par, inscrit_a from jour_ferie ";

    private final JdbcClient jdbc;
    private final Clock horloge;
    private final Duration validite;
    private volatile Releve releve;

    private record Releve(Set<LocalDate> dates, Instant valableJusquA) {
    }

    public JoursFeriesJdbc(JdbcClient jdbc, Clock horloge, Duration validite) {
        this.jdbc = jdbc;
        this.horloge = horloge;
        this.validite = validite;
    }

    @Override
    public Set<LocalDate> dates() {
        Releve courant = releve;
        Instant maintenant = horloge.instant();
        if (courant == null || !maintenant.isBefore(courant.valableJusquA())) {
            Set<LocalDate> dates = jdbc.sql("select jour from jour_ferie").query(LocalDate.class).list().stream()
                    .collect(Collectors.toUnmodifiableSet());
            courant = new Releve(dates, maintenant.plus(validite));
            releve = courant;
        }
        return courant.dates();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JourFerie> tous() {
        return jdbc.sql(JOURS + "order by jour").query((ligne, rang) -> versDomaine(ligne)).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<JourFerie> le(LocalDate jour) {
        return jdbc.sql(JOURS + "where jour = :jour").param("jour", jour)
                .query((ligne, rang) -> versDomaine(ligne)).optional();
    }

    @Override
    @Transactional
    public void inscrire(JourFerie jourFerie) {
        jdbc.sql("insert into jour_ferie (jour, libelle, libelle_en, inscrit_par, inscrit_a) "
                        + "values (:jour, :libelle, :libelleEn, :par, :a)")
                .param("jour", jourFerie.jour())
                .param("libelle", jourFerie.libelle())
                .param("libelleEn", jourFerie.libelleEnAnglais())
                .param("par", jourFerie.inscription().par())
                .param("a", LocalDateTime.ofInstant(jourFerie.inscription().a(), ZoneOffset.UTC))
                .update();
        releve = null;
    }

    @Override
    @Transactional
    public void retirer(LocalDate jour) {
        jdbc.sql("delete from jour_ferie where jour = :jour").param("jour", jour).update();
        releve = null;
    }

    private static JourFerie versDomaine(ResultSet ligne) throws SQLException {
        return new JourFerie(ligne.getObject("jour", LocalDate.class), ligne.getString("libelle"),
                ligne.getString("libelle_en"), new JourFerie.Inscription(ligne.getString("inscrit_par"),
                ligne.getObject("inscrit_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
