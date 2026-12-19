package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot 10 — critère 16.18 du Devis, sur la vraie base (Liquibase 075, ADR-0028) : les finalités sont
 * semées à la première lecture, un accord et sa révocation s'inscrivent avec leur preuve dans un
 * historique que la base garde en ajout seul, et un traitement concerné — ici l'ouverture du dossier à
 * un milieu de vie — refuse d'agir quand l'usager s'y est opposé. Rien ne franchit l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Consentements par finalité sur PostgreSQL (critère 16.18)")
class ConsentementsParFinaliteSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final String ADRESSE = "/api/registre-usagers/{usager}/consentements-par-finalite";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotDeclarationsDeConsentement depot;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "inf.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete,
                                                             IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_INTERVENANT");
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "CONS4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private UUID usager(IdentifiantEtablissement etablissement) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Nom', 'Prénom', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, etablissement.code(), nam(), java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.from(Instant.now()));
        return usager;
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        JsonNode valeurs = JSON.readTree(mvc.perform(intervenante(get("/api/referentiels/" + type), etablissement))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        for (JsonNode valeur : valeurs) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private org.springframework.test.web.servlet.ResultActions declarer(IdentifiantEtablissement etablissement,
                                                                       UUID usager, String finalite, String nature,
                                                                       String version) throws Exception {
        Map<String, Object> corps = new java.util.HashMap<>(Map.of(
                "finalite", valeur(etablissement, "finalite-de-consentement", finalite), "nature", nature,
                "moyen", valeur(etablissement, "moyen-de-recueil-du-consentement", "ECRIT_SIGNE")));
        if (version != null) {
            corps.put("versionDuTexte", version);
        }
        return mvc.perform(intervenante(post(ADRESSE, usager), etablissement).content(JSON.writeValueAsString(corps)));
    }

    @Test
    @DisplayName("les cinq finalités du Devis et cinq moyens de recueil (dont « depuis son espace », US-472, et « demande "
            + "d'accès au portail », US-650) sont semés")
    void semence() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = usager(ici);

        mvc.perform(intervenante(get(ADRESSE, usager), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[?(@.traitement == 'RECHERCHE')].consentementExige").value(true))
                .andExpect(jsonPath("$[?(@.traitement == 'RECHERCHE')].admis").value(false))
                .andExpect(jsonPath("$[?(@.traitement == 'COMMUNICATIONS')].admis").value(true))
                .andExpect(jsonPath("$[?(@.etat == 'NON_DECLARE')]", hasSize(5)));
        assertThat(jdbc.queryForObject("select count(*) from valeur_referentiel where etablissement = ? and type_cle = "
                + "'moyen-de-recueil-du-consentement'", Long.class, ici.code())).isEqualTo(5);
    }

    @Test
    @DisplayName("accord puis révocation : preuve consignée, historique en ajout seul, refus d'ouvrir le dossier à un milieu de vie")
    void accordRevocationEtTraitement() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        UUID usager = usager(ici);

        declarer(ici, usager, "PARTENAIRES", "ACCORD", "Formulaire 12 v3").andExpect(status().isCreated());
        declarer(ici, usager, "PARTENAIRES", "REVOCATION", null).andExpect(status().isCreated());
        declarer(ici, usager, "PARTENAIRES", "REVOCATION", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("rien à révoquer")));
        declarer(ici, usager, "RECHERCHE", "ACCORD", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("version du texte")));

        mvc.perform(intervenante(get(ADRESSE, usager), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.traitement == 'PARTENAIRES')].etat").value("REVOQUE"))
                .andExpect(jsonPath("$[?(@.traitement == 'PARTENAIRES')].historique[0].nature").value("REVOCATION"))
                .andExpect(jsonPath("$[?(@.traitement == 'PARTENAIRES')].historique[1].versionDuTexte")
                        .value("Formulaire 12 v3"))
                .andExpect(jsonPath("$[?(@.traitement == 'PARTENAIRES')].historique[1].recueilliPar").value("inf.essai"))
                .andExpect(jsonPath("$[?(@.traitement == 'PARTENAIRES')].historique[1].moyen")
                        .value("Formulaire écrit signé"));

        // Traitement concerné : ouvrir le dossier au personnel d'un milieu de vie (partenaire du réseau).
        String milieuDeVie = valeur(ici, "type-de-beneficiaire", "PERSONNEL_MILIEU_VIE");
        mvc.perform(intervenante(post("/api/suivis/{usager}/consentements", usager), ici).content("""
                        {"beneficiaire":"rpa.essai","typeBeneficiaire":"%s","consultationMesures":true,
                         "saisieMesures":false,"receptionNotifications":false}""".formatted(milieuDeVie)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("révoqué son consentement")))
                .andExpect(jsonPath("$.detail", containsString("Partage avec les partenaires")));

        assertThat(jdbc.queryForObject("select count(*) from consentement_finalite where usager_id = ?", Long.class,
                usager)).isEqualTo(2);
        assertThatThrownBy(() -> jdbc.update("update consentement_finalite set motif = 'x' where usager_id = ?", usager))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from consentement_finalite where usager_id = ?", usager))
                .hasMessageContaining("ajout seul");

        mvc.perform(intervenante(get(ADRESSE, usager), voisin)).andExpect(status().isNotFound());
        assertThat(depot.deLUsager(voisin, new IdentifiantUsager(usager))).isEmpty();
    }

    @Test
    @DisplayName("deux déclarations au même rang : la seconde est refusée, l'historique reste cohérent")
    void rangConcurrent() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = usager(ici);
        declarer(ici, usager, "COMMUNICATIONS", "REFUS", "Dépliant v1").andExpect(status().isCreated());
        DeclarationDeConsentement premiere = depot.deLUsager(ici, new IdentifiantUsager(usager)).getFirst();

        DeclarationDeConsentement concurrente = new DeclarationDeConsentement(UUID.randomUUID(), ici,
                premiere.usager(), premiere.finalite(), 1, DeclarationDeConsentement.Nature.ACCORD, premiere.preuve());

        assertThatThrownBy(() -> depot.ajouter(concurrente)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("relisez l'historique");
        assertThat(depot.deLUsager(ici, new IdentifiantUsager(usager))).singleElement()
                .satisfies(lue -> {
                    assertThat(lue.nature()).isEqualTo(DeclarationDeConsentement.Nature.REFUS);
                    assertThat(lue.preuve().versionDuTexte()).isEqualTo("Dépliant v1");
                    assertThat(lue.preuve().motif()).isNull();
                });
    }

    @Test
    @DisplayName("refus par défaut : le pilotage lit sans consigner; une demande incomplète est refusée à la frontière")
    void autorisationsEtValidation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = usager(ici);

        mvc.perform(en(get(ADRESSE, usager), ici, "ROLE_TS_PILOTAGE")).andExpect(status().isOk());
        mvc.perform(en(post(ADRESSE, usager), ici, "ROLE_TS_PILOTAGE").content("""
                        {"finalite":"%s","nature":"ACCORD","moyen":"%s","versionDuTexte":"v1"}""".formatted(
                        valeur(ici, "finalite-de-consentement", "PORTAIL"),
                        valeur(ici, "moyen-de-recueil-du-consentement", "ECRIT_SIGNE"))))
                .andExpect(status().isForbidden());
        mvc.perform(en(get(ADRESSE, usager), ici, "ROLE_TS_PARC")).andExpect(status().isForbidden());
        mvc.perform(intervenante(post(ADRESSE, usager), ici).content("{\"nature\":\"ACCORD\"}"))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from consentement_finalite where usager_id = ?", Long.class,
                usager)).isZero();
    }
}
