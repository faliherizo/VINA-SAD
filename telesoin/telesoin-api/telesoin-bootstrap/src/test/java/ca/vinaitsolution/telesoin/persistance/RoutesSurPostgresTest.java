package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Plans de routes, verrous et lieux localisés sur PostgreSQL (critères 6.2, 6.6, 6.7; ADR-0062, Liquibase 106) : une
 * version se relit telle quelle, la dernière fait foi, le verrou le plus récent aussi, rien ne se réécrit.
 */
@AutoConfigureMockMvc
@DisplayName("Routes sur PostgreSQL (critères 6.2, 6.6, 6.7; Liquibase 106)")
class RoutesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotRoutes routes;
    @Autowired private DepotLieux lieux;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    @Test
    @DisplayName("une version de plan se relit telle quelle; la plus récente fait foi; elle ne se réécrit pas")
    void versions() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ici, Set.of(), Set.of());
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        LocalDate mardi = LocalDate.of(2026, 11, 24);
        Instant neufHeures = Instant.parse("2026-11-24T14:00:00Z");
        UUID visite = UUID.randomUUID();
        UUID laissee = UUID.randomUUID();
        PlanDeRoutes plan = new PlanDeRoutes(List.of(new PlanDeRoutes.Route("inf.a", List.of(new PlanDeRoutes.Etape(
                visite, neufHeures, neufHeures.plusSeconds(2700), 540, 3200)), 600, 3400)),
                List.of(new PlanDeRoutes.NonAffectee(laissee, RaisonDeNonAffectation.HORS_DES_QUARTS)));
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        VersionDePlan premiere = new VersionDePlan(UUID.randomUUID(), ici, equipe, mardi, 1,
                VersionDePlan.Origine.OPTIMISATION, "pilote", le, null, plan);
        routes.ajouter(premiere);
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, equipe, mardi, 2, VersionDePlan.Origine.REAFFECTATION,
                "pilote", le.plusSeconds(60), "Absence de inf.b", plan));

        VersionDePlan derniere = routes.derniere(pilote, equipe, mardi).orElseThrow();
        assertThat(derniere.numero()).isEqualTo(2);
        assertThat(derniere.motif()).isEqualTo("Absence de inf.b");
        assertThat(derniere.plan()).isEqualTo(plan);
        assertThat(routes.derniere(pilote, equipe, mardi.plusDays(1))).isEmpty();
        assertThatThrownBy(() -> routes.ajouter(premiere)).isNotNull();
        assertThatThrownBy(() -> jdbc.update("update version_de_plan_de_routes set par = 'x' where identifiant = ?",
                premiere.identifiant())).hasMessageContaining("ajout seul");
    }

    private static TraceDeRoute trace(Coordonnees... passages) {
        return new TraceDeRoute(Polyligne.encoder(List.of(passages)), List.of(passages));
    }

    @Test
    @DisplayName("ADR-0104, Liquibase 144 : le tracé se garde avec la version et se relit; la route d'un intervenant "
            + "est celle de la dernière version la plus récente; un tracé sans ses passages est refusé")
    void traces() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ici, Set.of(), Set.of());
        IdentifiantEquipe sad = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe renfort = new IdentifiantEquipe(UUID.randomUUID());
        LocalDate mardi = LocalDate.of(2026, 11, 24);
        Instant neufHeures = Instant.parse("2026-11-24T14:00:00Z");
        Coordonnees clsc = new Coordonnees(48.4489, -68.523);
        Coordonnees erables = new Coordonnees(48.43, -68.54);
        Coordonnees rouleau = new Coordonnees(48.443, -68.515);
        PlanDeRoutes.Etape etape = new PlanDeRoutes.Etape(UUID.randomUUID(), neufHeures, neufHeures.plusSeconds(2700),
                540, 3200);
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        TraceDeRoute ancien = trace(clsc, erables, clsc);
        TraceDeRoute actuel = trace(clsc, rouleau, erables, clsc);
        PlanDeRoutes.Route route = new PlanDeRoutes.Route("inf.t", List.of(etape), 600, 3400);
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, sad, mardi, 1, VersionDePlan.Origine.OPTIMISATION,
                "pilote", le, null, new PlanDeRoutes(List.of(route.avecTrace(ancien)), List.of())));
        PlanDeRoutes deuxieme = new PlanDeRoutes(List.of(route.avecTrace(actuel),
                new PlanDeRoutes.Route("inf.u", List.of(), 0, 0)), List.of());
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, sad, mardi, 2, VersionDePlan.Origine.RELANCE,
                "pilote", le.plusSeconds(60), null, deuxieme));

        assertThat(routes.derniere(pilote, sad, mardi).orElseThrow().plan()).isEqualTo(deuxieme);
        assertThat(routes.routeDe(pilote, "inf.t", mardi)).hasValueSatisfying(lue -> {
            assertThat(lue.trace()).contains(actuel);
            assertThat(lue.etapes()).containsExactly(etape);
        });
        assertThat(routes.routeDe(pilote, "inf.u", mardi)).hasValueSatisfying(lue -> assertThat(lue.trace()).isEmpty());
        assertThat(routes.routeDe(pilote, "inf.x", mardi)).isEmpty();
        assertThat(routes.routeDe(pilote, "inf.t", mardi.plusDays(1))).isEmpty();
        assertThat(routes.routeDe(new ContexteAutorisation("pilote", nouvelEtablissement(), Set.of(), Set.of()),
                "inf.t", mardi)).as("cloisonné par établissement").isEmpty();

        TraceDeRoute renforce = trace(clsc, rouleau, clsc);
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, renfort, mardi, 1, VersionDePlan.Origine.OPTIMISATION,
                "pilote", le.plusSeconds(120), null, new PlanDeRoutes(List.of(route.avecTrace(renforce)), List.of())));
        assertThat(routes.routeDe(pilote, "inf.t", mardi)).as("la version la plus récente, d'une équipe à l'autre")
                .hasValueSatisfying(lue -> assertThat(lue.trace()).contains(renforce));

        assertThatThrownBy(() -> jdbc.update("insert into retour_de_route (version_id, etablissement, intervenant, "
                + "retour_secondes, retour_metres, trace) select identifiant, etablissement, 'inf.v', 0, 0, '_p~iF~ps|U' "
                + "from version_de_plan_de_routes where etablissement = ? and equipe_id = ? and numero = 2",
                ici.code(), sad.valeur())).hasMessageContaining("ck_retour_de_route_trace");
    }

    @Test
    @DisplayName("le verrou le plus récent fait foi, libéré compris; un lieu localisé ne se redemande pas")
    void verrousEtLieux() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ici, Set.of(), Set.of());
        UUID visite = UUID.randomUUID();
        UUID autre = UUID.randomUUID();
        Instant le = Instant.now();
        routes.verrouiller(pilote, visite, Optional.of("inf.a"), "pilote", le);
        routes.verrouiller(pilote, visite, Optional.of("inf.b"), "pilote", le.plusSeconds(1));
        routes.verrouiller(pilote, autre, Optional.of("inf.a"), "pilote", le);
        routes.verrouiller(pilote, autre, Optional.empty(), "pilote", le.plusSeconds(1));

        assertThat(routes.verrous(pilote, List.of(visite, autre))).containsExactlyEntriesOf(java.util.Map.of(visite, "inf.b"));
        assertThat(routes.verrous(pilote, List.of())).isEmpty();

        AdresseNormalisee adresse = new AdresseNormalisee("165, rue des Gouverneurs, Rimouski");
        assertThat(lieux.lieu(ici, adresse)).isEmpty();
        lieux.retenir(ici, adresse, new Coordonnees(48.4489, -68.5230), le);
        lieux.retenir(ici, adresse, new Coordonnees(0, 0), le);
        assertThat(lieux.lieu(ici, new AdresseNormalisee("165,  RUE des gouverneurs, rimouski")))
                .contains(new Coordonnees(48.4489, -68.5230));
    }

    @Test
    @DisplayName("l'API : aucun plan rend 204; une équipe inconnue est introuvable; l'intervenante ne verrouille pas")
    void api() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) values "
                + "(?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        mvc.perform(get("/api/planification/equipes/" + equipe + "/routes").param("jour", "2026-11-24")
                .header("X-Telesoin-Utilisateur", "pilote").header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE")).andExpect(status().isNoContent());
        mvc.perform(get("/api/planification/equipes/" + UUID.randomUUID() + "/routes").param("jour", "2026-11-24")
                .header("X-Telesoin-Utilisateur", "pilote").header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE")).andExpect(status().isNotFound());
        mvc.perform(post("/api/planification/equipes/" + equipe + "/routes/verrous").contentType(MediaType.APPLICATION_JSON)
                .content("{\"occurrence\":\"" + UUID.randomUUID() + "\",\"intervenant\":\"inf.a\"}")
                .header("X-Telesoin-Utilisateur", "inf.a").header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
    }
}
