package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/**
 * Critère 19.13 (ADR-0128) — l'import des dossiers de démarrage sur la vraie base : la simulation n'écrit rien,
 * l'exécution écrit fiches, suivis et rapport, rejouer ne crée rien de plus, une fiche divergente reste intacte, les
 * rapports sont cloisonnés par la sécurité au niveau des lignes, et la permission refuse par défaut.
 */
@AutoConfigureMockMvc
@DisplayName("Import des dossiers de démarrage sur PostgreSQL (critère 19.13, ADR-0128)")
class ImportDeDemarrageSurPostgresTest extends SurPostgresReel {

    private static final String RACINE = "/api/administration/import-de-demarrage";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotRedactionProtocoles protocoles;
    @Autowired private DepotOrganisation organisation;

    private IdentifiantEtablissement ici;
    private IdentifiantEquipe equipe;
    private final String protocole = "D" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement();
        equipe = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(equipe, ici, "PS-NORD", "Soutien à domicile",
                Set.of("inf.tremblay")));
        protocoles.publier(new VersionPubliee(protocole, 1, ici, "Insuffisance cardiaque", List.of(
                new ParametreSuivi(Parametre.POIDS, Duration.ofDays(1), Duration.ofHours(2), null)), List.of(),
                List.of(), Instant.now(), "pilote"));
    }

    private static AbstractMockHttpServletRequestBuilder<?> en(AbstractMockHttpServletRequestBuilder<?> requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin.demarrage")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles);
    }

    private AbstractMockHttpServletRequestBuilder<?> admin(AbstractMockHttpServletRequestBuilder<?> requete) {
        return en(requete, ici, "ROLE_TS_ADMINISTRATION");
    }

    /** Un export de tableur francophone : points-virgules, colonne vide finale, cellule entre guillemets. */
    private String cohorte() {
        return """
                nam;nom;prenom;date_de_naissance;telephone;courriel;protocole;version_protocole;equipe;
                TREL48031212;Tremblay;Louise;1948-03-12;418-555-0148;;%1$s;1;%2$s;
                GAGR52110518;"Gagnon; fils";Robert;1952-11-05;;;;;;
                LAVJ50010111;Lavoie;Jean;1950-13-01;;;;;;
                """.formatted(protocole, equipe);
    }

    private static MockMultipartFile fichier(String contenu) {
        return new MockMultipartFile("fichier", "cohorte.csv", "text/csv", contenu.getBytes(StandardCharsets.UTF_8));
    }

    private JsonNode deposer(String chemin, String contenu) throws Exception {
        return JSON.readTree(mvc.perform(admin(multipart(RACINE + chemin).file(fichier(contenu))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private long compter(String table) {
        return jdbc.queryForObject("select count(*) from " + table + " where etablissement = ?", Long.class, ici.code());
    }

    @Test
    @DisplayName("format et gabarit : colonnes documentées, en-tête et ligne d'exemple, en CSV pour un tableur")
    void formatEtGabarit() throws Exception {
        mvc.perform(admin(get(RACINE + "/format")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.colonnes.length()").value(9))
                .andExpect(jsonPath("$.colonnes[0].nom").value("nam"))
                .andExpect(jsonPath("$.colonnes[0].requise").value(true))
                .andExpect(jsonPath("$.colonnes[8].requise").value(false));
        mvc.perform(admin(get(RACINE + "/gabarit")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("gabarit-import-de-demarrage.csv")))
                .andExpect(content().string(startsWith("﻿nam,nom,prenom,date_de_naissance,telephone,courriel,"
                        + "protocole,version_protocole,equipe\r\nTREL48031212,Tremblay,Louise,1948-03-12")));
    }

    @Test
    @DisplayName("simuler n'écrit rien; exécuter écrit fiches, suivi et rapport; rejouer ne crée rien de plus")
    void simulerExecuterRejouer() throws Exception {
        JsonNode simulation = deposer("/simulation", cohorte());
        assertThat(simulation.get("simulation").asBoolean()).isTrue();
        assertThat(simulation.at("/comptes/nouveaux").asInt()).isEqualTo(2);
        assertThat(simulation.at("/comptes/refusees").asInt()).isEqualTo(1);
        assertThat(simulation.at("/lignes/2/raison").asString()).isEqualTo(
                "Date de naissance illisible : « 1950-13-01 ». Attendu : AAAA-MM-JJ.");
        assertThat(simulation.at("/lignes/2/numero").asInt()).isEqualTo(4);
        assertThat(compter("usager") + compter("episode_suivi") + compter("import_de_demarrage")).isZero();

        JsonNode execution = deposer("/execution", cohorte());
        assertThat(execution.get("simulation").asBoolean()).isFalse();
        assertThat(execution.at("/comptes/suivisOuverts").asInt()).isEqualTo(1);
        assertThat(compter("usager")).isEqualTo(2);
        assertThat(jdbc.queryForObject("select nom from usager where etablissement = ? and nam = 'GAGR52110518'",
                String.class, ici.code())).isEqualTo("Gagnon; fils");
        assertThat(jdbc.queryForMap("select code_protocole, version_protocole, equipe_id, etat from episode_suivi "
                + "where etablissement = ?", ici.code())).containsEntry("code_protocole", protocole)
                .containsEntry("version_protocole", 1).containsEntry("equipe_id", equipe.valeur())
                .containsEntry("etat", "ACTIF");
        assertThat(compter("import_de_demarrage")).isOne();
        assertThat(compter("ligne_d_import_de_demarrage")).isEqualTo(3);

        JsonNode rejoue = deposer("/execution", cohorte());
        assertThat(rejoue.at("/comptes/nouveaux").asInt()).isZero();
        assertThat(rejoue.at("/comptes/existants").asInt()).isEqualTo(2);
        assertThat(rejoue.at("/comptes/suivisDejaOuverts").asInt()).isOne();
        assertThat(compter("usager")).isEqualTo(2);
        assertThat(compter("episode_suivi")).isOne();
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte in "
                + "('SIMULER_UN_IMPORT_DE_DEMARRAGE', 'IMPORTER_LES_DONNEES_DE_DEMARRAGE')", Long.class, ici.code()))
                .isEqualTo(3L);
    }

    @Test
    @DisplayName("les rapports se relisent et se téléchargent; un autre établissement ne les voit pas")
    void rapportsCloisonnes() throws Exception {
        String identifiant = deposer("/execution", cohorte()).get("identifiant").asString();

        mvc.perform(admin(get(RACINE + "/rapports")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].identifiant").value(identifiant))
                .andExpect(jsonPath("$[0].nomFichier").value("cohorte.csv"))
                .andExpect(jsonPath("$[0].comptes.lues").value(3))
                .andExpect(jsonPath("$[0].empreinte").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f]{64}")));
        mvc.perform(admin(get(RACINE + "/rapports/{id}", identifiant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(3))
                .andExpect(jsonPath("$.lignes[0].issue").value("NOUVEL_USAGER"))
                .andExpect(jsonPath("$.lignes[0].suivi").value("OUVERTURE"))
                .andExpect(jsonPath("$.lignes[0].usager").isNotEmpty())
                .andExpect(jsonPath("$.lignes[2].issue").value("REFUSEE"));
        mvc.perform(admin(get(RACINE + "/rapports/{id}/csv", identifiant)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("ligne,issue,suivi,usager,raison,ecarts\r\n2,NOUVEL_USAGER,"
                        + "OUVERTURE,")))
                .andExpect(content().string(containsString("4,REFUSEE,AUCUN,,Date de naissance illisible")));

        IdentifiantEtablissement voisin = nouvelEtablissement();
        mvc.perform(en(get(RACINE + "/rapports"), voisin, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(en(get(RACINE + "/rapports/{id}", identifiant), voisin, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForList("select tablename from pg_policies where policyname = "
                + "'cloisonnement_par_etablissement' and tablename in ('import_de_demarrage', "
                + "'ligne_d_import_de_demarrage')", String.class)).hasSize(2);
    }

    @Test
    @DisplayName("une fiche divergente n'est pas écrasée : la ligne est à trancher, l'écart nommé")
    void ficheDivergente() throws Exception {
        mvc.perform(en(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nam\":\"TREL48031212\",\"nom\":\"Tremblay-Côté\",\"prenom\":\"Louise\","
                                + "\"dateDeNaissance\":\"1948-03-12\",\"telephone\":\"418-555-0148\"}"))
                .andExpect(status().isCreated());

        JsonNode execution = deposer("/execution", cohorte());

        assertThat(execution.at("/lignes/0/issue").asString()).isEqualTo("A_TRANCHER");
        assertThat(execution.at("/lignes/0/ecarts/0").asString()).isEqualTo("nom");
        assertThat(jdbc.queryForObject("select nom from usager where etablissement = ? and nam = 'TREL48031212'",
                String.class, ici.code())).isEqualTo("Tremblay-Côté");
        assertThat(compter("episode_suivi")).isZero();
        assertThat(jdbc.queryForObject("select ecarts from ligne_d_import_de_demarrage where etablissement = ? and "
                + "numero = 2", String.class, ici.code())).isEqualTo("nom");
    }

    @Test
    @DisplayName("refus par défaut : sans la permission, aucune adresse ne répond; un fichier mal formé est refusé")
    void refus() throws Exception {
        for (String roles : List.of("ROLE_TS_INTERVENANT", "ROLE_TS_PILOTAGE", "ROLE_TS_INSCRIPTION")) {
            mvc.perform(en(get(RACINE + "/format"), ici, roles)).andExpect(status().isForbidden());
            mvc.perform(en(get(RACINE + "/rapports"), ici, roles)).andExpect(status().isForbidden());
            mvc.perform(en(multipart(RACINE + "/execution").file(fichier(cohorte())), ici, roles))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(admin(multipart(RACINE + "/simulation").file(fichier("nam;nom;prenom;date_de_naissance;adresse\n"
                        + "TREL48031212;Tremblay;Louise;1948-03-12;1 rue Saint-Jean\n"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("« adresse »")));
        mvc.perform(admin(multipart(RACINE + "/simulation").file(fichier("nam;nom;prenom;date_de_naissance\n"))))
                .andExpect(status().isUnprocessableEntity());
        assertThat(compter("usager")).isZero();
    }
}
