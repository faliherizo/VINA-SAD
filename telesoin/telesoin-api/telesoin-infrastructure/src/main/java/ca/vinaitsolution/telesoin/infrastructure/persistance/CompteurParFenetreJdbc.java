package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Compteur de quotas partagé par toutes les instances de l'API, en base (Devis 17.5, 19.2; ADR-0049).
 *
 * <p>Une seule instruction, atomique : la ligne de la fenêtre est créée à la première requête et
 * incrémentée aux suivantes, sous le verrou de ligne que PostgreSQL pose sur le conflit. Deux
 * instances qui comptent au même instant pour le même client obtiennent 1 et 2, jamais 1 et 1.
 *
 * <p>PostgreSQL seulement ({@code on conflict … returning}) : c'est la base de production, et le
 * poste de développement sur H2 retient le compteur en mémoire.
 */
public class CompteurParFenetreJdbc implements CompteurParFenetre {

    private static final String INCREMENTER = """
            insert into compteur_de_debit (cle, debut_fenetre, fin_fenetre, nombre) values (?, ?, ?, 1)
            on conflict (cle, debut_fenetre) do update set nombre = compteur_de_debit.nombre + 1
            returning nombre
            """;

    private final JdbcTemplate jdbc;

    public CompteurParFenetreJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long incrementer(String cle, FenetreDeQuota fenetre) {
        return jdbc.queryForObject(INCREMENTER, Long.class, cle, enUtc(fenetre.debut()), enUtc(fenetre.fin()));
    }

    @Override
    public int oublierLesFenetresCloses(Instant avant) {
        return jdbc.update("delete from compteur_de_debit where fin_fenetre <= ?", enUtc(avant));
    }

    private static OffsetDateTime enUtc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
