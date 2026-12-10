package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Échecs du flux analytique partagés par toutes les instances de l'API, en base (Devis 17.5, critère 11.3; ADR-0210).
 *
 * <p>Une ligne par échec, sous l'empreinte du compte : deux instances qui refusent au même instant le même compte
 * ajoutent deux lignes, et chacune voit les deux. Chaque échec noté efface ceux qui sont sortis de la fenêtre, toutes
 * clés confondues : la table ne retient jamais plus que la fenêtre du frein.
 */
public class EchecsDuFluxJdbc implements EchecsDuFlux {

    private final JdbcTemplate jdbc;

    public EchecsDuFluxJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void noter(String cle, Instant moment, Instant limite) {
        jdbc.update("delete from echec_du_flux_analytique where survenu_a <= ?", enUtc(limite));
        jdbc.update("insert into echec_du_flux_analytique (cle, survenu_a) values (?, ?)", cle, enUtc(moment));
    }

    @Override
    public List<Instant> depuis(String cle, Instant limite) {
        return jdbc.query("select survenu_a from echec_du_flux_analytique where cle = ? and survenu_a > ? "
                        + "order by survenu_a",
                (ligne, rang) -> ligne.getObject(1, OffsetDateTime.class).toInstant(), cle, enUtc(limite));
    }

    @Override
    public void effacer(String cle) {
        jdbc.update("delete from echec_du_flux_analytique where cle = ?", cle);
    }

    private static OffsetDateTime enUtc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
