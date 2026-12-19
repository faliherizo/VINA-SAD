package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAuDci;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EcouteurMllp;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import javax.net.ServerSocketFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Versement au DCI et appel contextuel de bout en bout (critère 19.10, ADR-0066, Liquibase 110) : une note réelle, la
 * vraie base, et un DCI simulé qui écoute en MLLP et accuse AA. La note part une fois en MDM^T02 sous le NAM de
 * l'usager; le DCI l'a reçue; un second passage n'émet rien; l'appel contextuel ouvre le dossier par le NAM.
 */
@AutoConfigureMockMvc
@DisplayName("Versement au DCI sur MLLP et PostgreSQL (ADR-0066, Liquibase 110)")
class VersementAuDciSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final List<String> RECUS = new CopyOnWriteArrayList<>();
    private static final EcouteurMllp DCI;

    static {
        try {
            DCI = new EcouteurMllp(new FluxHl7("dci-simule", IdentifiantEtablissement.capitaleNationale(),
                    Set.of("TELESOIN")), new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 1_048_576,
                    ServerSocketFactory.getDefault(), (flux, taille) -> "trop"), (flux, message) -> {
                        RECUS.add(message);
                        return "MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AA|1\r";
                    }).demarrer();
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @DynamicPropertySource
    static void dci(DynamicPropertyRegistry proprietes) {
        proprietes.add("telesoin.interfaces.dci.hote", () -> "127.0.0.1");
        proprietes.add("telesoin.interfaces.dci.port", DCI::port);
    }

    /** Un service de clés qui n'enveloppe pas : l'enveloppe est éprouvée sur son bac à sable. */
    @TestConfiguration
    static class ClesDEssai {
        @Bean
        @Primary
        ServiceDeCles serviceDeClesDEssai() {
            return new ServiceDeCles() {
                @Override
                public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
                    return new CleEnveloppee("essai/" + etablissement.code(), cleDeDonnees);
                }

                @Override
                public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
                    return cle.octets();
                }

                @Override
                public String pivoter(IdentifiantEtablissement etablissement) {
                    return "essai/" + etablissement.code();
                }

                @Override
                public void detruire(IdentifiantEtablissement etablissement) {
                    // Rien à détruire : aucune clé n'est créée.
                }
            };
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransmettreAuDci verser;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private static String nam() {
        String debut = "DCTR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("une note part une fois en MDM^T02 sous le NAM; le DCI l'accuse; l'appel contextuel ouvre le dossier")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String nam = nam();
        String louise = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam, "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12")))).get("identifiant").asString();
        UUID type = UUID.fromString(lire(comme(get("/api/referentiels/type-d-intervention"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT")).get(0).get("id").asString());
        UUID note = UUID.randomUUID();
        Timestamp hier = Timestamp.from(Instant.now().minusSeconds(86_400));
        jdbc.update("insert into note_intervention (identifiant, usager_id, etablissement, type_valeur_id, resume, "
                + "duree_minutes, auteur, realisee_a, consignee_a) values (?, ?, ?, ?, 'Plaie propre | à revoir', 45, "
                + "'inf.roy', ?, ?)", note, UUID.fromString(louise), ici.code(), type, hier, hier);

        assertThat(verser.executer(ici)).isEqualTo(new TransmettreAuDci.Bilan(1, 0));
        assertThat(RECUS).anySatisfy(recu -> assertThat(recu).contains("MDM^T02").contains(nam + "^^^RAMQ^JHN")
                .contains("Plaie propre \\F\\ à revoir").contains(note.toString()));
        assertThat(jdbc.queryForObject("select count(*) from note_versee_au_dci where etablissement = ?", Long.class,
                ici.code())).isEqualTo(1);
        assertThat(verser.executer(ici)).isEqualTo(new TransmettreAuDci.Bilan(0, 0));
        assertThat(lire(comme(get("/api/interfaces/suivi"), ici, "pil.essai", "ROLE_TS_PILOTAGE")).get("flux"))
                .anySatisfy(flux -> assertThat(flux.get("code").asString()).isEqualTo("dci"));

        assertThat(lire(comme(get("/api/registre-usagers/contexte?nam=" + nam), ici, "inf.essai",
                "ROLE_TS_INTERVENANT")).get("identifiant").asString()).isEqualTo(louise);
        assertThat(mvc.perform(comme(get("/api/registre-usagers/contexte?nam=GAGP48531216"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT")).andReturn().getResponse().getStatus()).isEqualTo(404);
    }
}
