package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.plateforme.ContratDuDepotDesJoursFeries;
import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.infrastructure.persistance.JoursFeriesJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.JoursFeriesRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Devis 14.1 et 14.8 (ADR-0192) — les jours fériés du contrat sur la vraie base, à travers HTTP : la liste de départ
 * de Liquibase 244, l'inscription et le retrait par l'exploitation, les refus, le journal, et la relecture de la liste
 * par les calendriers.
 *
 * <p>La base est partagée par les essais : chaque essai inscrit des jours d'une année lointaine tirée au hasard, que
 * nul délai de soutien ni préavis de travaux n'atteint, et les retire.
 */
@AutoConfigureMockMvc
@DisplayName("Jours fériés du contrat sur PostgreSQL (ADR-0192)")
class JoursFeriesSurPostgresTest extends SurPostgresReel {

    private static final String JOURS = "/api/exploitation/jours-feries";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate base;
    @Autowired private JoursFeriesRepository jours;
    @Autowired private JoursFeriesJpa joursFeries;

    private static MockHttpServletRequestBuilder sous(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", "personne." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return sous(requete, "ROLE_TS_SUPER_ADMIN");
    }

    private static LocalDate jourLointain() {
        return LocalDate.of(ThreadLocalRandom.current().nextInt(2200, 9000), 12, 26);
    }

    private static String demande(LocalDate jour, String libelle) {
        return """
                {"jour":"%s","libelle":"%s","libelleEnAnglais":"Boxing Day"}""".formatted(jour, libelle);
    }

    @Test
    @DisplayName("la liste de départ porte les jours fériés du Québec de 2026 et 2027, signés de Liquibase")
    void listeDeDepart() throws Exception {
        mvc.perform(exploitation(get(JOURS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jours[?(@.jour == '2027-06-24')].libelle").value("Fête nationale du Québec"))
                .andExpect(jsonPath("$.jours[?(@.jour == '2027-06-24')].libelleEnAnglais")
                        .value("Quebec National Holiday"))
                .andExpect(jsonPath("$.jours[?(@.jour == '2026-01-01')].inscritPar").value("liquibase"))
                .andExpect(jsonPath("$.jours[?(@.jour == '2026-01-01')].retirable").value(false))
                .andExpect(jsonPath("$.aujourdHui").isNotEmpty());
        assertThat(base.queryForObject("select count(*) from jour_ferie where inscrit_par = 'liquibase'", Long.class))
                .isEqualTo(16);
    }

    @Test
    @DisplayName("l'exploitation inscrit puis retire un jour; chaque acte est journalisé, et les calendriers le voient")
    void inscrireEtRetirer() throws Exception {
        LocalDate jour = jourLointain();
        mvc.perform(exploitation(post(JOURS)).content(demande(jour, "Lendemain de Noël")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jour").value(jour.toString()))
                .andExpect(jsonPath("$.inscritPar").value("personne.role_ts_super_admin"))
                .andExpect(jsonPath("$.retirable").value(true));
        assertThat(joursFeries.contient(jour)).as("relue aussitôt sur cette instance").isTrue();
        mvc.perform(exploitation(get(JOURS)))
                .andExpect(jsonPath("$.couvertJusquAu").isNotEmpty());

        mvc.perform(exploitation(delete(JOURS + "/" + jour))).andExpect(status().isNoContent());

        assertThat(joursFeries.contient(jour)).isFalse();
        for (String acte : new String[] {"INSCRIRE_UN_JOUR_FERIE", "RETIRER_UN_JOUR_FERIE"}) {
            assertThat(base.queryForObject("select count(*) from journal_utilisation where acte = ? "
                    + "and auteur = 'personne.role_ts_super_admin' and reussi", Long.class, acte)).isPositive();
        }
    }

    @Test
    @DisplayName("refus : un jour en double ou passé (422), une saisie incomplète (400), un jour absent (404)")
    void refus() throws Exception {
        LocalDate jour = jourLointain();
        mvc.perform(exploitation(post(JOURS)).content(demande(jour, "Lendemain de Noël")))
                .andExpect(status().isCreated());
        try {
            mvc.perform(exploitation(post(JOURS)).content(demande(jour, "Autre")))
                    .andExpect(status().isUnprocessableEntity());
            mvc.perform(exploitation(post(JOURS)).content(demande(LocalDate.of(2026, 1, 2), "Passé")))
                    .andExpect(status().isUnprocessableEntity());
            mvc.perform(exploitation(post(JOURS)).content("""
                            {"jour":"%s","libelle":" "}""".formatted(jour.plusDays(1))))
                    .andExpect(status().isBadRequest());
            mvc.perform(exploitation(delete(JOURS + "/2026-01-01"))).andExpect(status().isUnprocessableEntity());
            mvc.perform(exploitation(delete(JOURS + "/" + jour.plusDays(2)))).andExpect(status().isNotFound());
        } finally {
            mvc.perform(exploitation(delete(JOURS + "/" + jour))).andExpect(status().isNoContent());
        }
        assertThat(base.queryForObject("select count(*) from jour_ferie where jour = '2026-01-01'", Long.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("refus par défaut : l'administration d'un établissement ne lit ni ne change la liste (403)")
    void refusParDefaut() throws Exception {
        LocalDate jour = jourLointain();
        mvc.perform(sous(get(JOURS), "ROLE_TS_ADMINISTRATION")).andExpect(status().isForbidden());
        mvc.perform(sous(post(JOURS), "ROLE_TS_ADMINISTRATION").content(demande(jour, "Congé")))
                .andExpect(status().isForbidden());
        mvc.perform(sous(delete(JOURS + "/2027-06-24"), "ROLE_TS_ADMINISTRATION")).andExpect(status().isForbidden());
        assertThat(base.queryForObject("select count(*) from jour_ferie where jour in (?, '2027-06-24')", Long.class,
                jour)).isEqualTo(1);
    }

    @Test
    @DisplayName("une autre instance relit la liste à l'échéance de sa validité, pas avant")
    void relectureALEcheance() {
        Instant[] maintenant = {Instant.parse("2027-01-04T15:00:00Z")};
        Clock horloge = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return maintenant[0];
            }
        };
        JoursFeriesJpa autreInstance = new JoursFeriesJpa(jours, horloge, Duration.ofMinutes(1));
        LocalDate jour = jourLointain();
        assertThat(autreInstance.contient(jour)).isFalse();

        base.update("insert into jour_ferie (jour, libelle, inscrit_par, inscrit_a) values (?, 'Congé', 'essai', now())",
                jour);
        try {
            maintenant[0] = maintenant[0].plusSeconds(59);
            assertThat(autreInstance.contient(jour)).as("encore dans la validité").isFalse();
            maintenant[0] = maintenant[0].plusSeconds(1);
            assertThat(autreInstance.contient(jour)).as("validité échue : relue").isTrue();
        } finally {
            base.update("delete from jour_ferie where jour = ?", jour);
        }
    }

    @Nested
    @DisplayName("Contrat des ports, sur PostgreSQL")
    class Contrat extends ContratDuDepotDesJoursFeries {

        @Override
        protected DepotJoursFeries depot() {
            return joursFeries;
        }

        @Override
        protected JoursFeries lecture() {
            return joursFeries;
        }
    }
}
