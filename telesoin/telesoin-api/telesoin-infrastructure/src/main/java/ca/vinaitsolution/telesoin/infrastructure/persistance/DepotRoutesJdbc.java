package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Plans de routes versionnés et verrous du répartiteur (critères 6.2, 6.6; ADR-0062, Liquibase 106), en ajout seul. */
@Repository
public class DepotRoutesJdbc implements DepotRoutes {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotRoutesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(LocalDateTime lu) {
        return lu.toInstant(ZoneOffset.UTC);
    }

    @Override
    @Transactional
    public void ajouter(VersionDePlan version) {
        String etablissement = version.etablissement().code();
        jdbc.update("insert into version_de_plan_de_routes (identifiant, etablissement, equipe_id, jour, numero, origine, "
                + "par, le, motif) values (:version, :etablissement, :equipe, :jour, :numero, :origine, :par, :le, "
                + ":motif)", new MapSqlParameterSource("version", version.identifiant())
                .addValue("etablissement", etablissement).addValue("equipe", version.equipe().valeur())
                .addValue("jour", version.jour()).addValue("numero", version.numero())
                .addValue("origine", version.origine().name()).addValue("par", version.par())
                .addValue("le", utc(version.le())).addValue("motif", version.motif()));
        for (PlanDeRoutes.Route route : version.plan().routes()) {
            int rang = 0;
            for (PlanDeRoutes.Etape etape : route.etapes()) {
                jdbc.update("insert into etape_de_route (version_id, etablissement, intervenant, rang, occurrence_id, "
                        + "arrivee, depart, trajet_secondes, distance_metres) values (:version, :etablissement, "
                        + ":intervenant, :rang, :occurrence, :arrivee, :depart, :trajet, :distance)",
                        new MapSqlParameterSource("version", version.identifiant()).addValue("etablissement", etablissement)
                                .addValue("intervenant", route.intervenant()).addValue("rang", ++rang)
                                .addValue("occurrence", etape.occurrence()).addValue("arrivee", utc(etape.arrivee()))
                                .addValue("depart", utc(etape.depart())).addValue("trajet", etape.trajetSecondes())
                                .addValue("distance", etape.distanceMetres()));
            }
            jdbc.update("insert into retour_de_route (version_id, etablissement, intervenant, retour_secondes, "
                    + "retour_metres) values (:version, :etablissement, :intervenant, :secondes, :metres)",
                    new MapSqlParameterSource("version", version.identifiant()).addValue("etablissement", etablissement)
                            .addValue("intervenant", route.intervenant()).addValue("secondes", route.retourSecondes())
                            .addValue("metres", route.retourMetres()));
        }
        for (PlanDeRoutes.NonAffectee laissee : version.plan().nonAffectees()) {
            jdbc.update("insert into intervention_non_affectee (version_id, etablissement, occurrence_id, raison) "
                    + "values (:version, :etablissement, :occurrence, :raison)",
                    new MapSqlParameterSource("version", version.identifiant()).addValue("etablissement", etablissement)
                            .addValue("occurrence", laissee.occurrence()).addValue("raison", laissee.raison().name()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionDePlan> derniere(ContexteAutorisation contexte, IdentifiantEquipe equipe, LocalDate jour) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("equipe", equipe.valeur()).addValue("jour", jour);
        List<Map<String, Object>> versions = jdbc.queryForList("select identifiant, numero, origine, par, le, motif "
                + "from version_de_plan_de_routes where etablissement = :etablissement and equipe_id = :equipe "
                + "and jour = :jour order by numero desc limit 1", parametres);
        if (versions.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> lue = versions.getFirst();
        UUID identifiant = (UUID) lue.get("identifiant");
        MapSqlParameterSource parVersion = new MapSqlParameterSource("version", identifiant);
        Map<String, List<PlanDeRoutes.Etape>> etapes = new LinkedHashMap<>();
        jdbc.query("select intervenant, occurrence_id, arrivee, depart, trajet_secondes, distance_metres from "
                + "etape_de_route where version_id = :version order by intervenant, rang", parVersion, ligne -> {
                    etapes.computeIfAbsent(ligne.getString("intervenant"), cle -> new ArrayList<>()).add(
                            new PlanDeRoutes.Etape(ligne.getObject("occurrence_id", UUID.class),
                                    instant(ligne.getObject("arrivee", LocalDateTime.class)),
                                    instant(ligne.getObject("depart", LocalDateTime.class)),
                                    ligne.getLong("trajet_secondes"), ligne.getLong("distance_metres")));
                });
        List<PlanDeRoutes.Route> routes = new ArrayList<>();
        jdbc.query("select intervenant, retour_secondes, retour_metres from retour_de_route where version_id = :version "
                + "order by intervenant", parVersion, ligne -> {
                    String intervenant = ligne.getString("intervenant");
                    routes.add(new PlanDeRoutes.Route(intervenant, etapes.getOrDefault(intervenant, List.of()),
                            ligne.getLong("retour_secondes"), ligne.getLong("retour_metres")));
                });
        List<PlanDeRoutes.NonAffectee> nonAffectees = jdbc.query("select occurrence_id, raison from "
                + "intervention_non_affectee where version_id = :version order by occurrence_id", parVersion,
                (ligne, rang) -> new PlanDeRoutes.NonAffectee(ligne.getObject("occurrence_id", UUID.class),
                        RaisonDeNonAffectation.valueOf(ligne.getString("raison"))));
        return Optional.of(new VersionDePlan(identifiant, contexte.etablissement(), equipe, jour,
                ((Number) lue.get("numero")).intValue(), VersionDePlan.Origine.valueOf((String) lue.get("origine")),
                (String) lue.get("par"), instant(((java.sql.Timestamp) lue.get("le")).toLocalDateTime()),
                (String) lue.get("motif"), new PlanDeRoutes(routes, nonAffectees)));
    }

    @Override
    @Transactional
    public void verrouiller(ContexteAutorisation contexte, UUID occurrence, Optional<String> intervenant, String par,
                            Instant le) {
        jdbc.update("insert into verrou_de_route (identifiant, etablissement, occurrence_id, intervenant, par, le) "
                + "values (:identifiant, :etablissement, :occurrence, :intervenant, :par, :le)",
                new MapSqlParameterSource("identifiant", UUID.randomUUID())
                        .addValue("etablissement", contexte.etablissement().code()).addValue("occurrence", occurrence)
                        .addValue("intervenant", intervenant.orElse(null)).addValue("par", par).addValue("le", utc(le)));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> verrous(ContexteAutorisation contexte, Collection<UUID> occurrences) {
        if (occurrences.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> verrous = new HashMap<>();
        jdbc.query("select distinct on (occurrence_id) occurrence_id, intervenant from verrou_de_route "
                + "where etablissement = :etablissement and occurrence_id in (:occurrences) "
                + "order by occurrence_id, le desc, identifiant", new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()).addValue("occurrences", occurrences), ligne -> {
                    String intervenant = ligne.getString("intervenant");
                    if (intervenant != null) {
                        verrous.put(ligne.getObject("occurrence_id", UUID.class), intervenant);
                    }
                });
        return verrous;
    }
}
