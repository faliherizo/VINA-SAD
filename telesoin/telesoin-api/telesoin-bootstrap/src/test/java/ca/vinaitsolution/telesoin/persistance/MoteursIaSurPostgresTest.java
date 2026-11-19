package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Devis 20.3, 21.1, 21.2, 21.4 (ADR-0027) — sur la vraie base, à travers HTTP : l'historique des choix de
 * moteur se relit tel qu'il a été inscrit; un modèle retenu ne sert que sous le registre que l'exploitation
 * tient; la plateforme déployée déclare ses systèmes avec leur fiche; l'inventaire s'exporte et se journalise.
 */
@AutoConfigureMockMvc
@DisplayName("Moteurs d'IA par établissement et inventaire, sur PostgreSQL (Devis 20.3, 21.x)")
class MoteursIaSurPostgresTest extends SurPostgresReel {

    private static final IdentifiantEtablissement EXPLOITATION = IdentifiantEtablissement.capitaleNationale();
    /** Moteur d'essai : fournisseur et région fictifs, nommés comme tels. */
    private static final MoteurDIa MODELE = new MoteurDIa("interpretation-essai", "Modèle d'essai",
            "Fournisseur d'essai (fictif)", new LieuDeTraitement("CA", "Région d'essai (fictive)"), true, true);
    private static final MoteurDIa REGLES = new MoteurDIa("interpretation-local", "Règles locales", "plateforme",
            LieuDeTraitement.dansLaPlateforme(), false, false);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DepotChoixDesMoteursIa choix;
    @Autowired private DepotAutorisationsIa autorisations;
    @Autowired private CalendrierDesEtablissements calendrier;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder administration(MockHttpServletRequestBuilder requete,
                                                               IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_ADMINISTRATION");
    }

    private String inscrire(IdentifiantEtablissement etablissement, LocalDate jour) throws Exception {
        String reponse = mvc.perform(en(post("/api/exploitation/etablissements/" + etablissement.code()
                        + "/autorisations-ia"), EXPLOITATION, "ROLE_TS_SUPER_ADMIN").content("""
                        {"reference":"ESSAI-2027-050","dateDeLEcrit":"%1$s","valideDu":"%1$s","valideAu":null,
                         "natureEtFinalites":"Aide à l'interprétation rédigée par un modèle",
                         "typesDeDonnees":"Mesures d'une période bornée","categories":["RENSEIGNEMENTS_DE_SANTE"],
                         "mesures":"Revue professionnelle","tiers":"Fournisseur d'essai (fictif)",
                         "lieuDeTraitement":"Canada","conditions":null}
                        """.formatted(jour)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(reponse).get("identifiant").asText();
    }

    @Test
    @DisplayName("l'historique des choix se relit tel qu'il a été inscrit, établissement par établissement")
    void historique() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        LocalDate aujourdHui = calendrier.aujourdHui(ici);
        Instant saisie = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        choix.ajouter(ici, new ChoixDeMoteurIa("interpretation", "interpretation-essai", aujourdHui, "Comité",
                new TraceDeSaisie("admin.essai", saisie)));
        choix.ajouter(ici, new ChoixDeMoteurIa("interpretation", "interpretation-local", aujourdHui.plusDays(3),
                "Retour aux règles", new TraceDeSaisie("admin.essai", saisie.plusSeconds(1))));

        List<ChoixDeMoteurIa> lus = choix.de(ici).historique("interpretation");
        assertThat(lus).extracting(ChoixDeMoteurIa::moteur)
                .containsExactly("interpretation-local", "interpretation-essai");
        assertThat(lus.getLast().saisie()).isEqualTo(new TraceDeSaisie("admin.essai", saisie));
        assertThat(lus.getLast().effectifDu()).isEqualTo(aujourdHui);
        assertThat(choix.de(ici).enVigueurLe("interpretation", aujourdHui)).map(ChoixDeMoteurIa::moteur)
                .contains("interpretation-essai");
        assertThat(choix.de(nouvelEtablissement()).historique("interpretation")).isEmpty();
    }

    @Test
    @DisplayName("un modèle retenu ne sert que sous l'autorisation inscrite par l'exploitation; le retrait l'arrête")
    void modeleRetenuSousLeRegistreReel() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        LocalDate aujourdHui = calendrier.aujourdHui(ici);
        MoteursDIa<MoteurDIa> moteurs = new MoteursDIa<>("interpretation", List.of(
                new MoteursDIa.Offert<>(REGLES, Function.identity()),
                new MoteursDIa.Offert<>(MODELE, Function.identity())), choix, autorisations, calendrier);
        choix.ajouter(ici, new ChoixDeMoteurIa("interpretation", MODELE.cle(), aujourdHui, "Comité",
                new TraceDeSaisie("admin.essai", Instant.now())));

        assertThat(moteurs.retenuPour(ici)).isEqualTo(MODELE);
        assertThatThrownBy(() -> moteurs.exigerPour(ici, "Refusé")).isInstanceOf(AutorisationIaRequise.class);

        String autorisation = inscrire(ici, aujourdHui);
        assertThat(moteurs.exigerPour(ici, "Refusé")).isEqualTo(MODELE);
        assertThat(moteurs.retenuPour(nouvelEtablissement())).as("le choix d'un établissement n'en engage aucun autre")
                .isEqualTo(REGLES);

        mvc.perform(en(post("/api/exploitation/etablissements/" + ici.code() + "/autorisations-ia/" + autorisation
                        + "/decisions"), EXPLOITATION, "ROLE_TS_SUPER_ADMIN").content("""
                        {"nature":"RETRAIT","reference":"ESSAI-2027-051","dateDeLEcrit":"%s","texte":"Retrait"}
                        """.formatted(aujourdHui)))
                .andExpect(status().isOk());
        assertThat(moteurs.empechementPour(ici)).hasValueSatisfying(raison ->
                assertThat(raison).contains("« ESSAI-2027-050 » a été retirée"));
    }

    @Test
    @DisplayName("la plateforme déployée déclare quatre systèmes, leur fiche, et sert les règles locales par défaut")
    void registreDesUsagesDeployes() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(administration(get("/api/gouvernance-ia"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usages.length()").value(4))
                .andExpect(jsonPath("$.usages[?(@.cle == 'alertes')].nom").value("Alertes de télésurveillance"))
                .andExpect(jsonPath("$.usages[?(@.cle == 'alertes')].assujettissement")
                        .value("AUCUN_REGLES_DETERMINISTES"))
                .andExpect(jsonPath("$.usages[?(@.cle == 'interpretation')].fiche.supervision")
                        .value(hasItem(containsString("revue professionnelle"))))
                .andExpect(jsonPath("$.usages[?(@.cle == 'interpretation')].moteurs.retenu.cle")
                        .value("interpretation-local"))
                .andExpect(jsonPath("$.usages[?(@.cle == 'assistant')].moteurs.retenu.pays").value("CA"))
                .andExpect(jsonPath("$.usages[?(@.cle == 'assistant')].moteurs.offreUnChoix").value(false));
    }

    @Test
    @DisplayName("choisir : réservé à l'administration, refusé là où la plateforme n'offre qu'un moteur")
    void choisirParHttp() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String corps = """
                {"moteur":"interpretation-local","effectifDu":null,"motif":"Retour aux règles locales"}
                """;

        mvc.perform(en(post("/api/gouvernance-ia/systemes/interpretation/moteur"), ici, "ROLE_TS_INTERVENANT")
                .content(corps)).andExpect(status().isForbidden());
        mvc.perform(administration(post("/api/gouvernance-ia/systemes/inconnu/moteur"), ici).content(corps))
                .andExpect(status().isNotFound());
        mvc.perform(administration(post("/api/gouvernance-ia/systemes/interpretation/moteur"), ici).content(corps))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("rien à choisir")));
        assertThat(choix.de(ici).historique("interpretation")).isEmpty();
    }

    @Test
    @DisplayName("l'inventaire s'exporte en pièce jointe, sans tiers quand rien ne sort du parc, et se journalise")
    void inventaire() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(administration(get("/api/gouvernance-ia/inventaire"), ici))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        containsString("inventaire-ia-" + ici.code() + "-" + calendrier.aujourdHui(ici))))
                .andExpect(jsonPath("$.etablissement").value(ici.code()))
                .andExpect(jsonPath("$.systemes.length()").value(4))
                .andExpect(jsonPath("$.systemes[0].fiche.limites").value(not("")))
                .andExpect(jsonPath("$.tiers").isEmpty());
        mvc.perform(en(get("/api/gouvernance-ia/inventaire"), ici, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(administration(get("/api/utilisation/journal"), ici))
                .andExpect(jsonPath("$.elements[?(@.acte == 'EXPORTER_L_INVENTAIRE_IA')].reussi")
                        .value(hasItem(true)));
    }
}
