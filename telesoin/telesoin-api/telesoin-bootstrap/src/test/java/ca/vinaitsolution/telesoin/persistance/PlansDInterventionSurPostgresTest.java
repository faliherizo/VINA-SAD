package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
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
 * Lot D1 — critères 4.2 et 4.11 du Devis, sur la vraie base (Liquibase 077, ADR-0030) : les cinq types
 * de plan sont semés avec leurs attributs, un PTI s'ouvre puis se révise par une version ajoutée, la
 * comparaison dit ce qui a changé, et la base refuse de réécrire ou de supprimer une version. Rien ne
 * franchit l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Plans d'intervention sur PostgreSQL (critères 4.2 et 4.11)")
class PlansDInterventionSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final String PLANS = "/api/plans-d-intervention/usagers/{usager}";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotPlansDIntervention depot;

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
        String debut = "PLAN4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private UUID usager(IdentifiantEtablissement etablissement) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Gagnon', 'Paul', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, etablissement.code(), nam(), java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.from(Instant.now()));
        return usager;
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return JSON.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private String type(IdentifiantEtablissement etablissement, String libelle) throws Exception {
        for (JsonNode type : lire(intervenante(get("/api/plans-d-intervention/types"), etablissement))) {
            if (type.get("libelle").asString().startsWith(libelle)) {
                return type.get("identifiant").asString();
            }
        }
        throw new AssertionError("type absent : " + libelle);
    }

    private String ouvrir(IdentifiantEtablissement etablissement, UUID usager) throws Exception {
        return lire(intervenante(post(PLANS, usager), etablissement).content("""
                {"type":"%s","titre":"PTI de M. Gagnon","contenu":{"enVigueurLe":"2026-10-01","elements":[
                  {"problematique":"Plaie au talon","objectif":"Cicatrisation","moyens":"Pansement aux deux jours",
                   "echeance":"2026-11-01","resultatAttendu":"Plaie refermée","etat":"ACTIF","responsables":[]}]}}
                """.formatted(type(etablissement, "Plan thérapeutique infirmier")))).get("identifiant").asString();
    }

    @Test
    @DisplayName("les cinq types du Devis sont semés, avec leurs attributs")
    void semence() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(intervenante(get("/api/plans-d-intervention/types"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].professionResponsable").value("Infirmière ou infirmier"))
                .andExpect(jsonPath("$[?(@.intersectoriel == true)]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.interdisciplinaire == true)]", hasSize(2)));
        assertThat(jdbc.queryForObject("select count(*) from valeur_referentiel where etablissement = ? and type_cle = "
                + "'type-de-plan'", Long.class, ici.code())).isEqualTo(5);
    }

    @Test
    @DisplayName("ouvrir, réviser, comparer : la version 1 reste lisible, la base refuse de la réécrire")
    void ouvrirReviserComparer() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        UUID usager = usager(ici);
        String plan = ouvrir(ici, usager);

        JsonNode lu = lire(intervenante(get(PLANS + "/{plan}", usager, plan), ici));
        String cle = lu.at("/courante/elements/0/cle").asString();
        assertThat(lu.get("versionEnVigueur").asInt()).isOne();
        assertThat(lu.at("/courante/resume/auteur").asString()).isEqualTo("inf.essai");

        mvc.perform(intervenante(post(PLANS + "/{plan}/versions", usager, plan), ici).content("""
                        {"versionLue":1,"contenu":{"enVigueurLe":"2026-10-20","motif":"Bilan à trois semaines","elements":[
                          {"cle":"%s","problematique":"Plaie au talon","objectif":"Cicatrisation","moyens":"Pansement",
                           "resultatAttendu":"Plaie refermée","resultatAtteint":"Refermée le 18 octobre","etat":"ATTEINT"},
                          {"problematique":"Risque de chute","objectif":"Prévenir les chutes","moyens":"Évaluation",
                           "etat":"ACTIF","responsables":[{"nature":"PARTENAIRE","libelle":"Coopérative"}]}]}}
                        """.formatted(cle)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("n'engage pas de partenaire")));
        mvc.perform(intervenante(post(PLANS + "/{plan}/versions", usager, plan), ici).content("""
                        {"versionLue":1,"contenu":{"enVigueurLe":"2026-10-20","motif":"Bilan à trois semaines","elements":[
                          {"cle":"%s","problematique":"Plaie au talon","objectif":"Cicatrisation","moyens":"Pansement",
                           "resultatAttendu":"Plaie refermée","resultatAtteint":"Refermée le 18 octobre","etat":"ATTEINT"},
                          {"problematique":"Risque de chute","objectif":"Prévenir les chutes","moyens":"Évaluation",
                           "etat":"ACTIF"}]}}
                        """.formatted(cle)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(2));

        mvc.perform(intervenante(get(PLANS + "/{plan}/comparaison", usager, plan).param("de", "1").param("a", "2"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateDEntreeEnVigueurChangee").value(true))
                .andExpect(jsonPath("$.changements[*].natureEnClair", org.hamcrest.Matchers.contains("Atteint", "Ajouté")))
                .andExpect(jsonPath("$.changements[0].ecarts[?(@.champ == 'moyens')].avant")
                        .value("Pansement aux deux jours"));
        mvc.perform(intervenante(get(PLANS + "/{plan}/versions/{numero}", usager, plan, 1), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements", hasSize(1)))
                .andExpect(jsonPath("$.elements[0].suivi.etat").value("ACTIF"))
                .andExpect(jsonPath("$.elements[0].suivi.echeance").value("2026-11-01"));
        mvc.perform(intervenante(get(PLANS, usager), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].derniereVersion").value(2))
                .andExpect(jsonPath("$[0].titre").value("PTI de M. Gagnon"));

        assertThat(jdbc.queryForObject("select count(*) from plan_intervention_version where plan_id = ?", Long.class,
                UUID.fromString(plan))).isEqualTo(2);
        assertThatThrownBy(() -> jdbc.update("update plan_intervention_element set objectif = 'x' where usager_id = ?",
                usager)).hasMessageContaining("nouvelle version");
        assertThatThrownBy(() -> jdbc.update("delete from plan_intervention_version where usager_id = ?", usager))
                .hasMessageContaining("nouvelle version");
        assertThatThrownBy(() -> jdbc.update("update plan_intervention set titre = 'x' where usager_id = ?", usager))
                .hasMessageContaining("nouvelle version");

        mvc.perform(intervenante(get(PLANS + "/{plan}", usager, plan), voisin)).andExpect(status().isNotFound());
        assertThat(depot.deLUsager(voisin, new IdentifiantUsager(usager))).isEmpty();
        assertThat(depot.parIdentifiant(voisin, UUID.fromString(plan))).isEmpty();
    }

    @Test
    @DisplayName("un PSI nomme un partenaire en texte libre; il se relit tel qu'il a été écrit")
    void psiAvecPartenaire() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = usager(ici);
        String plan = lire(intervenante(post(PLANS, usager), ici).content("""
                {"type":"%s","titre":"PSI de M. Gagnon","contenu":{"enVigueurLe":"2026-10-01","elements":[
                  {"problematique":"Isolement","objectif":"Repas assurés","moyens":"Popote roulante","etat":"ACTIF",
                   "responsables":[{"nature":"PARTENAIRE","libelle":"Popote roulante du quartier"}]}]}}
                """.formatted(type(ici, "Plan de services individualisé")))).get("identifiant").asString();

        mvc.perform(intervenante(get(PLANS + "/{plan}", usager, plan), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type.intersectoriel").value(true))
                .andExpect(jsonPath("$.courante.elements[0].responsables[0].nature").value("PARTENAIRE"))
                .andExpect(jsonPath("$.courante.elements[0].responsables[0].libelle")
                        .value("Popote roulante du quartier"));
        assertThat(jdbc.queryForObject("select count(*) from plan_intervention_responsable where usager_id = ? "
                + "and reference is null", Long.class, usager)).isOne();
    }

    @Test
    @DisplayName("deux révisions au même numéro : la seconde est refusée, le plan reste cohérent")
    void revisionConcurrente() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = usager(ici);
        UUID plan = UUID.fromString(ouvrir(ici, usager));
        PlanDIntervention lu = depot.parIdentifiant(ici, plan).orElseThrow();
        VersionDuPlan premiere = lu.premiere();
        VersionDuPlan deuxieme = new VersionDuPlan(2, premiere.enregistrement(), java.util.Optional.of("Motif"),
                premiere.elements());

        depot.ajouterVersion(lu, deuxieme);
        assertThatThrownBy(() -> depot.ajouterVersion(lu, deuxieme)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("relisez le plan");
        assertThat(depot.parIdentifiant(ici, plan).orElseThrow().versions()).extracting(VersionDuPlan::numero)
                .containsExactly(1, 2);
        assertThat(depot.parIdentifiant(ici, plan).orElseThrow().premiere().elements().getFirst().suivi().echeance())
                .contains(LocalDate.of(2026, 11, 1));
    }

    @Test
    @DisplayName("refus par défaut : le pilotage lit sans rédiger; une demande incomplète est refusée à la frontière")
    void autorisationsEtValidation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = usager(ici);
        String plan = ouvrir(ici, usager);

        mvc.perform(en(get(PLANS + "/{plan}", usager, plan), ici, "ROLE_TS_PILOTAGE")).andExpect(status().isOk());
        mvc.perform(en(post(PLANS + "/{plan}/versions", usager, plan), ici, "ROLE_TS_PILOTAGE").content("""
                        {"versionLue":1,"contenu":{"enVigueurLe":"2026-10-02","motif":"m","elements":[
                          {"problematique":"P","objectif":"O","moyens":"M","etat":"ACTIF"}]}}"""))
                .andExpect(status().isForbidden());
        mvc.perform(en(get(PLANS, usager), ici, "ROLE_TS_PARC")).andExpect(status().isForbidden());
        mvc.perform(en(get("/api/plans-d-intervention/responsables"), ici, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
        mvc.perform(intervenante(get("/api/plans-d-intervention/responsables"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipes").isArray())
                .andExpect(jsonPath("$.intervenants").isArray());
        mvc.perform(intervenante(post(PLANS, usager), ici).content("{\"titre\":\"Sans type\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(intervenante(post(PLANS + "/{plan}/versions", usager, plan), ici).content("""
                        {"versionLue":1,"contenu":{"enVigueurLe":"2026-10-02","elements":[]}}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(intervenante(get(PLANS + "/{plan}/comparaison", usager, plan).param("de", "0").param("a", "1"), ici))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from plan_intervention_version where usager_id = ?", Long.class,
                usager)).isOne();
    }
}
