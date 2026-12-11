package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des exceptions d'horaire (critère 5.1, Liquibase 080). Une exception s'écrit avec ses
 * plages, puis ne reçoit que son annulation : la base, sur PostgreSQL, refuse toute autre écriture.
 */
@Repository
public class DepotExceptionsDHoraireJdbc implements DepotExceptionsDHoraire {

    private static final String COLONNES = "select identifiant, intervenant, date_visee, motif, auteur, consigne_a, "
            + "annulee_par, annulee_a, motif_annulation from horaire_exception ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotExceptionsDHoraireJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(ExceptionDHoraire exception) {
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", exception.identifiant())
                .addValue("etablissement", exception.etablissement().code());
        Optional<Annulation> annulation = exception.annulationEventuelle();
        annuler(valeurs, annulation);
        Long existe = jdbc.queryForObject("select count(*) from horaire_exception where identifiant = :identifiant "
                + "and etablissement = :etablissement", valeurs, Long.class);
        if (existe != null && existe > 0) {
            if (annulation.isPresent()) {
                jdbc.update("update horaire_exception set annulee_par = :annuleePar, annulee_a = :annuleeA, "
                        + "motif_annulation = :motifAnnulation where identifiant = :identifiant "
                        + "and etablissement = :etablissement and annulee_a is null", valeurs);
            }
            return;
        }
        jdbc.update("insert into horaire_exception (identifiant, etablissement, intervenant, date_visee, motif, auteur, "
                + "consigne_a, annulee_par, annulee_a, motif_annulation) values (:identifiant, :etablissement, "
                + ":intervenant, :date, :motif, :auteur, :consigneA, :annuleePar, :annuleeA, :motifAnnulation)",
                valeurs.addValue("intervenant", exception.intervenant()).addValue("date", exception.date())
                        .addValue("motif", exception.motif()).addValue("auteur", exception.auteur())
                        .addValue("consigneA", InstantsEnBase.versBase(exception.consigneA())));
        for (int rang = 1; rang <= exception.plages().size(); rang++) {
            PlageDuJour plage = exception.plages().get(rang - 1);
            jdbc.update("insert into horaire_exception_plage (identifiant, exception_id, etablissement, rang, debut, fin) "
                    + "values (:identifiant, :exception, :etablissement, :rang, :debut, :fin)",
                    new MapSqlParameterSource("identifiant", DepotHorairesTypesJdbc.derive(exception.identifiant(),
                            "plage", rang)).addValue("exception", exception.identifiant())
                            .addValue("etablissement", exception.etablissement().code()).addValue("rang", rang)
                            .addValue("debut", plage.debut()).addValue("fin", plage.fin()));
        }
    }

    static void annuler(MapSqlParameterSource valeurs, Optional<Annulation> annulation) {
        valeurs.addValue("annuleePar", annulation.map(Annulation::par).orElse(null))
                .addValue("annuleeA", annulation.map(annulee -> InstantsEnBase.versBase(annulee.le())).orElse(null),
                        Types.TIMESTAMP)
                .addValue("motifAnnulation", annulation.map(Annulation::motif).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExceptionDHoraire> exception(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, "where etablissement = :etablissement and identifiant = :identifiant",
                new MapSqlParameterSource("identifiant", identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExceptionDHoraire> entre(ContexteAutorisation contexte, Collection<String> intervenants, LocalDate du,
                                         LocalDate au) {
        if (intervenants.isEmpty()) {
            return List.of();
        }
        return lire(contexte, "where etablissement = :etablissement and intervenant in (:intervenants) "
                + "and date_visee between :du and :au", new MapSqlParameterSource("intervenants", intervenants)
                .addValue("du", du).addValue("au", au));
    }

    private List<ExceptionDHoraire> lire(ContexteAutorisation contexte, String filtre, MapSqlParameterSource parametres) {
        parametres.addValue("etablissement", contexte.etablissement().code());
        Map<UUID, List<PlageDuJour>> plages = new HashMap<>();
        jdbc.query("select exception_id, debut, fin from horaire_exception_plage where exception_id in (select "
                + "identifiant from horaire_exception " + filtre + ") order by exception_id, rang", parametres, ligne -> {
                    plages.computeIfAbsent(dialecte.lireUuid(ligne, "exception_id"), cle -> new ArrayList<>())
                            .add(new PlageDuJour(ligne.getObject("debut", LocalTime.class),
                                    ligne.getObject("fin", LocalTime.class)));
                });
        return jdbc.query(COLONNES + filtre + " order by date_visee, consigne_a", parametres, (ligne, rang) -> {
            UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
            return new ExceptionDHoraire(identifiant, contexte.etablissement(), ligne.getString("intervenant"),
                    ligne.getObject("date_visee", LocalDate.class), plages.getOrDefault(identifiant, List.of()),
                    ligne.getString("motif"), ligne.getString("auteur"), InstantsEnBase.lire(ligne, "consigne_a"),
                    annulation(ligne));
        });
    }

    static Annulation annulation(ResultSet ligne) throws SQLException {
        Instant le = InstantsEnBase.lireFacultatif(ligne, "annulee_a");
        return le == null ? null
                : new Annulation(ligne.getString("annulee_par"), le, ligne.getString("motif_annulation"));
    }
}
