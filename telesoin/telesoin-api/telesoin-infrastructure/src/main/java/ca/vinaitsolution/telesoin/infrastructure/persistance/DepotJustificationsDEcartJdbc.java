package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Motifs des écarts de route (critère 6.6; ADR-0070, Liquibase 114), en ajout seul. */
@Repository
public class DepotJustificationsDEcartJdbc implements DepotJustificationsDEcart {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotJustificationsDEcartJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(JustificationDEcart justification) {
        jdbc.update("insert into justification_d_ecart_de_route (identifiant, etablissement, occurrence_id, "
                + "motif_valeur_id, precision_motif, justifie_par, justifie_a) values (:id, :etab, :occurrence, :motif, "
                + ":precision, :par, :le)", new MapSqlParameterSource("id", justification.identifiant())
                .addValue("etab", justification.etablissement().code())
                .addValue("occurrence", justification.occurrence()).addValue("motif", justification.motif().valeur())
                .addValue("precision", justification.precision()).addValue("par", justification.par())
                .addValue("le", LocalDateTime.ofInstant(justification.le(), ZoneOffset.UTC)));
    }

    /** Lues de la plus ancienne à la plus récente : la dernière lue de chaque visite l'emporte. */
    @Override
    @Transactional(readOnly = true)
    public Map<UUID, JustificationDEcart> desOccurrences(ContexteAutorisation contexte,
                                                        Collection<UUID> occurrences) {
        Map<UUID, JustificationDEcart> lues = new HashMap<>();
        if (occurrences.isEmpty()) {
            return lues;
        }
        jdbc.query("select identifiant, etablissement, occurrence_id, motif_valeur_id, precision_motif, justifie_par, "
                        + "justifie_a from justification_d_ecart_de_route where etablissement = :etab "
                        + "and occurrence_id in (:occurrences) order by justifie_a, identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("occurrences", occurrences),
                this::lire).forEach(une -> lues.put(une.occurrence(), une));
        return lues;
    }

    private JustificationDEcart lire(ResultSet ligne, int rang) throws SQLException {
        return new JustificationDEcart(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                dialecte.lireUuid(ligne, "occurrence_id"),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "motif_valeur_id")),
                ligne.getString("precision_motif"), ligne.getString("justifie_par"),
                ligne.getObject("justifie_a", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }
}
