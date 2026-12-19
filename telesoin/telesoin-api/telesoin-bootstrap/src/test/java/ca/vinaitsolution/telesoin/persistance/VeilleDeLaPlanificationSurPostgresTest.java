package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import ca.vinaitsolution.telesoin.OrdonnanceurDeLaVeilleDePlanification;
import ca.vinaitsolution.telesoin.application.planification.VeillerSurLaPlanification;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDesAnomaliesRelevees;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * La veille périodique de l'agenda sur PostgreSQL (critère 6.7; ADR-0109) : le traitement planifié relève, dans
 * chaque établissement, les interventions à venir non assignées et les chevauchements, et les dépose une seule fois
 * dans la boîte d'envoi pour les responsables de l'équipe — ceux qui la planifient —, jamais pour un autre
 * établissement; une anomalie résolue ne repousse rien.
 */
@AutoConfigureMockMvc
@DisplayName("Veille périodique de l'agenda sur PostgreSQL (critère 6.7; ADR-0109)")
class VeilleDeLaPlanificationSurPostgresTest extends SurPostgresReel {

    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private OrdonnanceurDeLaVeilleDePlanification ordonnanceur;
    @Autowired private VeillerSurLaPlanification veille;
    @Autowired private DepotAnomaliesRelevees relevees;

    /*
     * Un passage de plus, sans le verrou de l'ordonnanceur : celui-ci tient au moins une minute, et un second appel
     * de l'ordonnanceur dans l'essai serait sauté, ce qui ferait passer l'idempotence pour acquise.
     */
    private void passer() {
        cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, veille::veiller);
    }

    /** Une équipe dont le premier membre planifie (pilotage) et le second intervient. */
    private record Equipe(IdentifiantEtablissement ici, UUID identifiant, String responsable, String intervenante) {
    }

    private String compte(IdentifiantEtablissement ici, Role role) {
        String identifiant = "essai.veille." + UUID.randomUUID().toString().substring(0, 8);
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, identifiant, ici,
                "Compte d'essai", Set.of(role), empreintes.calculer("Telesoin2026!"), false), Instant.now()));
        return identifiant;
    }

    private Equipe equipe() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Equipe equipe = new Equipe(ici, UUID.randomUUID(), compte(ici, Role.ROLE_TS_PILOTAGE),
                compte(ici, Role.ROLE_TS_INTERVENANT));
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe.identifiant(), ici.code());
        // À chaque battement : l'essai n'attend pas le prochain quart d'heure.
        jdbc.update("insert into parametre_etablissement (etablissement, module_cle, cle, saisie_a, valeur, effectif_du, "
                + "auteur) values (?, 'planification', 'veilleFrequenceMinutes', ?, '5', ?, 'essai')", ici.code(),
                LocalDateTime.now(ZoneOffset.UTC), LocalDate.of(2020, 1, 1));
        for (String membre : List.of(equipe.responsable(), equipe.intervenante())) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)",
                    equipe.identifiant(), membre);
        }
        return equipe;
    }

    /** Une valeur des semences du référentiel, lue par l'API comme le ferait l'écran (elle les amorce au besoin). */
    private UUID valeur(Equipe equipe, String type, String code) throws Exception {
        String corps = mvc.perform(get("/api/referentiels/" + type).header("X-Telesoin-Utilisateur",
                        equipe.responsable()).header("X-Telesoin-Etablissement", equipe.ici().code())
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        for (JsonNode valeur : JSON.readTree(corps)) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    /** Une visite de demain à cette heure, d'une heure, sans usager; tenue par ces intervenants. */
    private UUID visite(Equipe equipe, int heure, String... intervenants) throws Exception {
        IdentifiantEtablissement ici = equipe.ici();
        LocalDate demain = LocalDate.now(FUSEAU).plusDays(1);
        Instant debut = demain.atTime(heure, 0).atZone(FUSEAU).toInstant();
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values "
                + "(?, ?, ?, null, ?, ?, ?, '12, rue des Érables', 60, '08:00', '18:00', ?, ?, ?)", intervention,
                ici.code(), equipe.identifiant(), valeur(equipe, "service-offert", "SOINS_INFIRMIERS"),
                valeur(equipe, "mode-d-intervention", "VISITE_A_DOMICILE"),
                valeur(equipe, "priorite-d-intervention", "REGULIERE"), demain, equipe.responsable(),
                LocalDateTime.now(ZoneOffset.UTC).minusDays(2));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, null, ?, ?, ?, false)", occurrence,
                intervention, ici.code(), equipe.identifiant(), demain, LocalDateTime.ofInstant(debut, ZoneOffset.UTC),
                LocalDateTime.ofInstant(debut.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        for (String intervenant : intervenants) {
            assigner(equipe, occurrence, intervenant);
        }
        return occurrence;
    }

    private void assigner(Equipe equipe, UUID occurrence, String intervenant) {
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, null, ?, ?, ?)", UUID.randomUUID(),
                occurrence, equipe.ici().code(), intervenant, equipe.responsable(),
                LocalDateTime.now(ZoneOffset.UTC).minusDays(1));
    }

    /** Déplace l'occurrence de quelques heures, comme le ferait un déplacement à l'agenda. */
    private void decaler(UUID occurrence, int heures) {
        jdbc.update("update occurrence_intervention set debut = debut + make_interval(hours => ?), "
                + "fin = fin + make_interval(hours => ?) where identifiant = ?", heures, heures, occurrence);
    }

    private List<String> deposees(IdentifiantEtablissement ici) {
        return jdbc.queryForList("select destinataire || '/' || sujet || '/' || canal from envoi_de_notification "
                + "where etablissement = ? and cle_d_idempotence like 'INTERVENTION_A_PLANIFIER:veille:%' order by 1",
                String.class, ici.code());
    }

    @Test
    @DisplayName("non assignée et chevauchement déposés une fois pour la responsable; résolue, rien; cloisonné")
    void veilleIdempotenteEtCloisonnee() throws Exception {
        Equipe ici = equipe();
        Equipe ailleurs = equipe();
        UUID libre = visite(ici, 10);
        visite(ici, 14, ici.intervenante());
        UUID chevauchante = visite(ici, 14, ici.intervenante());
        visite(ici, 16, ici.intervenante());
        visite(ailleurs, 10);

        String attendue = ici.responsable() + "/INTERVENTION_A_PLANIFIER/APPLICATION";
        String attendueAilleurs = ailleurs.responsable() + "/INTERVENTION_A_PLANIFIER/APPLICATION";
        // La tâche planifiée du contexte d'essai peut tenir le verrou (une minute au moins) : l'appel est alors
        // sauté, à bon droit. On rappelle l'ordonnanceur jusqu'à ce que son passage, ou le sien, soit visible.
        // Dans le même fil : la portée du cloisonnement est celle du fil de l'essai.
        await().pollInSameThread().atMost(Duration.ofMinutes(2)).pollInterval(Duration.ofSeconds(2)).untilAsserted(() -> {
            ordonnanceur.veiller();
            assertThat(deposees(ici.ici())).as("une par anomalie, à la seule responsable, au texte du sujet")
                    .containsExactly(attendue, attendue);
            assertThat(deposees(ailleurs.ici())).containsExactly(attendueAilleurs);
        });
        assertThat(cloisonnement.restreindreA(ailleurs.ici(), () -> jdbc.queryForObject("select count(*) from "
                + "envoi_de_notification where etablissement = ?", Integer.class, ici.ici().code())))
                .as("sécurité au niveau des lignes").isZero();

        passer();
        assertThat(deposees(ici.ici())).as("une anomalie ne s'annonce qu'une fois").hasSize(2);

        assigner(ici, libre, ici.responsable());
        passer();
        assertThat(deposees(ici.ici())).as("l'anomalie résolue ne repousse rien").hasSize(2);

        decaler(chevauchante, 4);
        passer();
        assertThat(deposees(ici.ici())).as("le chevauchement résolu ne pousse rien").hasSize(2);
        decaler(chevauchante, -4);
        passer();
        passer();
        assertThat(deposees(ici.ici())).as("revenue à l'identique, poussée de nouveau, une fois").hasSize(3);

        visite(ici, 8);
        passer();
        assertThat(deposees(ici.ici())).as("une anomalie nouvelle est poussée").hasSize(4);
        assertThat(cloisonnement.restreindreA(ailleurs.ici(), () -> jdbc.queryForObject("select count(*) from "
                + "anomalie_relevee where etablissement = ?", Integer.class, ici.ici().code())))
                .as("les anomalies relevées sont cloisonnées").isZero();
    }

    @Nested
    @DisplayName("Contrat des anomalies relevées, sur PostgreSQL (ADR-0117)")
    class Contrat extends ContratDesAnomaliesRelevees {

        private IdentifiantEtablissement chezNous;

        private IdentifiantEtablissement chezNous() {
            if (chezNous == null) {
                chezNous = nouvelEtablissement();
            }
            return chezNous;
        }

        @Override
        protected DepotAnomaliesRelevees depot() {
            return relevees;
        }

        @Override
        protected ContexteAutorisation contexte() {
            return ContexteAutorisation.systeme(chezNous());
        }

        @Override
        protected IdentifiantEquipe equipe() {
            UUID identifiant = UUID.randomUUID();
            jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                    + "values (?, ?, 'CLSC', 'Équipe', true)", identifiant, chezNous().code());
            return new IdentifiantEquipe(identifiant);
        }
    }
}
