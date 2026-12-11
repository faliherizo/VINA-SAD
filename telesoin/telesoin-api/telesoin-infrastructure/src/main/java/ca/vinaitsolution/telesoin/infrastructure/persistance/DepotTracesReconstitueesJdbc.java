package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracés reconstitués et journal de leur reprise (critère 6.3, ADR-0144, Liquibase 196), en ajout seul : la version du
 * plan, ses étapes et son retour ne sont jamais réécrits.
 */
@Repository
public class DepotTracesReconstitueesJdbc implements DepotTracesReconstituees {

    private static final Upsert CONSIGNER = Upsert.dans("trace_reconstituee").colonne("version_id", ":version")
            .colonne("etablissement", ":etablissement").colonne("intervenant", ":intervenant").colonne("issue", ":issue")
            .colonne("trace", ":trace").colonne("passages", ":passages").colonne("reconstitue_le", ":le")
            .surLaCle("version_id", "intervenant").neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotTracesReconstitueesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    /** Une route sans tracé, avant ses étapes. */
    private record Retour(UUID version, IdentifiantEquipe equipe, LocalDate jour, String intervenant, long secondes,
                          long metres) {
    }

    @Override
    @Transactional(readOnly = true)
    public List<RouteSansTrace> sansTrace(ContexteAutorisation contexte, TailleDeLot lot) {
        List<Retour> retours = jdbc.query("select r.version_id, v.equipe_id, v.jour, r.intervenant, r.retour_secondes, "
                + "r.retour_metres from retour_de_route r join version_de_plan_de_routes v on v.identifiant = r.version_id "
                + "where r.etablissement = :etablissement and r.trace is null and not exists (select 1 from "
                + "trace_reconstituee t where t.version_id = r.version_id and t.intervenant = r.intervenant) "
                + "order by v.jour, v.le, r.version_id, r.intervenant " + dialecte.limiter(":lot"),
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("lot", lot.valeur()),
                (ligne, rang) -> new Retour(dialecte.lireUuid(ligne, "version_id"),
                        new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")),
                        ligne.getObject("jour", LocalDate.class), ligne.getString("intervenant"),
                        ligne.getLong("retour_secondes"), ligne.getLong("retour_metres")));
        if (retours.isEmpty()) {
            return List.of();
        }
        Map<String, List<PlanDeRoutes.Etape>> etapes = new HashMap<>();
        jdbc.query("select version_id, intervenant, occurrence_id, arrivee, depart, trajet_secondes, distance_metres "
                + "from etape_de_route where version_id in (:versions) order by version_id, intervenant, rang",
                new MapSqlParameterSource("versions", retours.stream().map(Retour::version).distinct().toList()),
                ligne -> {
                    etapes.computeIfAbsent(dialecte.lireUuid(ligne, "version_id") + "/"
                            + ligne.getString("intervenant"), cle -> new ArrayList<>()).add(new PlanDeRoutes.Etape(
                            dialecte.lireUuid(ligne, "occurrence_id"),
                            ligne.getObject("arrivee", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                            ligne.getObject("depart", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                            ligne.getLong("trajet_secondes"), ligne.getLong("distance_metres")));
                });
        return retours.stream().map(retour -> new RouteSansTrace(retour.version(), retour.equipe(), retour.jour(),
                new PlanDeRoutes.Route(retour.intervenant(), etapes.getOrDefault(retour.version() + "/"
                        + retour.intervenant(), List.of()), retour.secondes(), retour.metres()))).toList();
    }

    @Override
    @Transactional
    public boolean consigner(ContexteAutorisation contexte, ReconstitutionDeTrace reconstitution) {
        // Une reprise concurrente a pu consigner la même route : la première fait foi, la seconde n'écrit rien.
        return jdbc.update(dialecte.upsert(CONSIGNER),
                new MapSqlParameterSource("version", reconstitution.version())
                        .addValue("etablissement", contexte.etablissement().code())
                        .addValue("intervenant", reconstitution.intervenant())
                        .addValue("issue", reconstitution.issue().name())
                        .addValue("trace", reconstitution.trace().map(TraceDeRoute::polyligne).orElse(null))
                        .addValue("passages", reconstitution.trace().map(TraceDeRoute::passagesEncodes).orElse(null))
                        .addValue("le", utc(reconstitution.le()))) == 1;
    }

    @Override
    @Transactional
    public void journaliser(BilanDeReprise bilan) {
        jdbc.update("insert into reprise_des_traces (identifiant, etablissement, declencheur, par, debut, fin, statut, "
                + "reconstituees, sans_chemin, lieux_inconnus) values (:identifiant, :etablissement, :declencheur, :par, "
                + ":debut, :fin, :statut, :reconstituees, :sansChemin, :lieuxInconnus)",
                new MapSqlParameterSource("identifiant", bilan.identifiant())
                        .addValue("etablissement", bilan.etablissement().code())
                        .addValue("declencheur", bilan.declencheur().name()).addValue("par", bilan.par())
                        .addValue("debut", utc(bilan.debut())).addValue("fin", utc(bilan.fin()))
                        .addValue("statut", bilan.statut().name())
                        .addValue("reconstituees", bilan.compte().reconstituees())
                        .addValue("sansChemin", bilan.compte().sansChemin())
                        .addValue("lieuxInconnus", bilan.compte().lieuxInconnus()));
    }
}
