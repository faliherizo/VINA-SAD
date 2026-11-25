package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Quand;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Étapes de « Une tentative sur un compte inconnu va au registre d'exploitation » (US-474, CE-03). */
public class EtapesDesComptesInconnus {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private String identifiant;
    private int statut;
    private long tentativesAvant;
    private long journalAvant;

    public EtapesDesComptesInconnus(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    @Quand("quelqu'un tente de se connecter comme un identifiant que personne ne porte")
    public void tenter() throws Exception {
        identifiant = "fantome." + UUID.randomUUID();
        tentativesAvant = jdbc.queryForObject("select count(*) from tentative_sur_compte_inconnu", Long.class);
        journalAvant = jdbc.queryForObject("select count(*) from journal_utilisation where auteur = ?", Long.class,
                identifiant);
        statut = mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifiant\":\"" + identifiant + "\",\"motDePasse\":\"mauvais-mot-de-passe\"}"))
                .andReturn().getResponse().getStatus();
    }

    @Alors("la connexion par mot de passe est refusée")
    public void refusee() {
        assertThat(statut).isEqualTo(401);
    }

    @Alors("le registre d'exploitation reçoit la tentative par son empreinte seulement")
    public void registre() {
        assertThat(jdbc.queryForObject("select count(*) from tentative_sur_compte_inconnu", Long.class))
                .isEqualTo(tentativesAvant + 1);
        assertThat(jdbc.queryForObject("select count(*) from tentative_sur_compte_inconnu where empreinte like ?",
                Long.class, "%fantome%")).isZero();
    }

    @Alors("aucun journal d'établissement ne la reçoit")
    public void aucunJournal() {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where auteur = ?", Long.class,
                identifiant)).isEqualTo(journalAvant);
    }
}
