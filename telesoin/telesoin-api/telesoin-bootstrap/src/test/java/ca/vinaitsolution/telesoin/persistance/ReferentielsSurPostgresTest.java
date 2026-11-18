package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.suivi.InscrireUsagerAuSuivi;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-03, FONC-T03, FONC-T04 — référentiels sur la vraie base, à travers HTTP : migration des
 * établissements existants, semence paresseuse des nouveaux, administration, et intégrité.
 */
@AutoConfigureMockMvc
@DisplayName("Référentiels sur PostgreSQL (DYN-03)")
class ReferentielsSurPostgresTest extends SurPostgresReel {

    private static final String TYPE = "/api/referentiels/type-d-intervention";
    private static final String ADMINISTRATION = "/api/administration/referentiels/type-d-intervention/valeurs";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate base;
    @Autowired private InscrireUsagerAuSuivi inscrire;
    @Autowired private DocumenterUneIntervention documenter;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return json.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString());
    }

    private UUID idDe(IdentifiantEtablissement etablissement, String code) throws Exception {
        for (JsonNode valeur : lire(en(get(TYPE), etablissement, "ROLE_TS_INTERVENANT"))) {
            if (valeur.get("code").asText().equals(code)) {
                return UUID.fromString(valeur.get("id").asText());
            }
        }
        throw new AssertionError(code + " absent");
    }

    @Test
    @DisplayName("la migration a semé les établissements existants, avec les libellés de l'ancienne énumération")
    void migration() {
        Integer semees = base.queryForObject("""
                select count(*) from valeur_referentiel v
                join libelle_referentiel l on l.valeur_id = v.id and l.langue = 'fr-CA'
                where v.etablissement = 'SQ-CN' and v.type_cle = 'type-d-intervention'""", Integer.class);
        assertThat(semees).isEqualTo(8);
        assertThat(base.queryForObject("""
                select count(*) from information_schema.columns
                where table_name = 'note_intervention' and column_name = 'type'""", Integer.class))
                .as("l'ancienne colonne de code a disparu").isZero();
    }

    @Test
    @DisplayName("un nouvel établissement est semé à la première lecture; il administre sans rien supprimer")
    void administration() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();

        mvc.perform(en(get(TYPE), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("APPEL_TELEPHONIQUE"))
                .andExpect(jsonPath("$[0].libelle").value("Appel téléphonique"));
        mvc.perform(en(get(TYPE), etablissement, "ROLE_TS_INTERVENANT").header("Accept-Language", "en-CA"))
                .andExpect(jsonPath("$[0].libelle").value("Phone call"));

        JsonNode conjointe = lire(en(post(ADMINISTRATION), etablissement, "ROLE_TS_ADMINISTRATION").content("""
                {"code":"VISITE_CONJOINTE","libelleFrancais":"Visite conjointe","libelleAnglais":"Joint visit"}
                """));
        String id = conjointe.get("id").asText();
        mvc.perform(en(put(ADMINISTRATION + "/" + id), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content("{\"libelleFrancais\":\"Visite conjointe à domicile\"}"))
                .andExpect(jsonPath("$.libelleFrancais").value("Visite conjointe à domicile"));
        mvc.perform(en(post(ADMINISTRATION + "/" + id + "/rang"), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content("{\"rang\":0}"))
                .andExpect(jsonPath("$[0].code").value("VISITE_CONJOINTE"));
        mvc.perform(en(post(ADMINISTRATION), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"VISITE_CONJOINTE\",\"libelleFrancais\":\"Doublon\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(ADMINISTRATION), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"SANS_LIBELLE\"}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(en(post(ADMINISTRATION + "/" + id + "/desactivation"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(en(get(TYPE), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(jsonPath("$[*].code", not(hasItem("VISITE_CONJOINTE"))));
        mvc.perform(en(get(ADMINISTRATION), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$[?(@.code == 'VISITE_CONJOINTE')].libelleFrancais").value("Visite conjointe à domicile"))
                .andExpect(jsonPath("$[?(@.code == 'VISITE_CONJOINTE')].active").value(false));
        mvc.perform(en(post(ADMINISTRATION), etablissement, "ROLE_TS_ADMINISTRATION").content(
                        "{\"code\":\"AVEC_PARENT\",\"libelleFrancais\":\"X\",\"parent\":\"" + id + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("liste dépendante")));
        mvc.perform(en(get("/api/administration/referentiels"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$[?(@.cle == 'type-d-intervention')].valeurs").value(9))
                .andExpect(jsonPath("$[?(@.cle == 'type-d-intervention')].actives").value(8));

        mvc.perform(en(post(ADMINISTRATION + "/" + id + "/reactivation"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.active").value(true));

        mvc.perform(en(get("/api/administration/referentiels"), etablissement, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/referentiels/inconnu"), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("une note référence sa valeur; désactivée, elle se relit; la base refuse de supprimer la valeur")
    void integrite() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        ContexteAutorisation intervenante = new ContexteAutorisation("inf.essai", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT));
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        inscrire.executer(intervenante, new InscrireUsagerAuSuivi.Commande(usager, "MPOC-STD", 1, null,
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)),
                Map.of(Parametre.SATURATION_OXYGENE, Duration.ofHours(6)), Duration.ofHours(1)));
        UUID visite = idDe(etablissement, "VISITE_A_DOMICILE");
        documenter.consigner(intervenante, new DocumenterUneIntervention.CommandeNote(usager, visite,
                "Visite : saturation stable.", 30, null, Instant.now()));

        mvc.perform(en(post(ADMINISTRATION + "/" + visite + "/desactivation"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk());

        assertThat(documenter.notesDe(intervenante, usager, Pagination.premiere()).elements())
                .singleElement()
                .satisfies(note -> assertThat(note.libelleType()).isEqualTo("Visite à domicile"));
        assertThatThrownBy(() -> base.update("delete from valeur_referentiel where id = ?", visite))
                .as("une valeur référencée ne se supprime pas, même directement en base")
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("export CSV, réimport modifié dans un tableur français; une ligne refusée n'enregistre rien")
    void echangeCsv() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String echange = "/api/administration/referentiels/type-d-intervention";
        String export = mvc.perform(en(get(echange + "/export"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.containsString("referentiel-type-d-intervention.csv")))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(export).startsWith("\uFEFFcode,libelle_fr,libelle_en,actif,parent,code_externe");

        String fichier = "code;libelle_fr;actif\r\nAPPEL_TELEPHONIQUE;Appel au téléphone;oui\r\nCAFE_RENCONTRE;Café-rencontre;oui\r\n";
        mvc.perform(en(post(echange + "/import").param("simulation", "true"), etablissement, "ROLE_TS_ADMINISTRATION")
                        .contentType("text/csv").content(fichier))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applique").value(false))
                .andExpect(jsonPath("$.lignes[0].issue").value("MODIFIEE"))
                .andExpect(jsonPath("$.lignes[1].issue").value("CREEE"));
        mvc.perform(en(post(echange + "/import"), etablissement, "ROLE_TS_ADMINISTRATION")
                        .contentType("text/csv").content(fichier))
                .andExpect(jsonPath("$.applique").value(true));
        assertThat(base.queryForObject("select count(*) from valeur_referentiel where etablissement = ? and code = 'CAFE_RENCONTRE'",
                Long.class, etablissement.code())).isOne();

        mvc.perform(en(post(echange + "/import"), etablissement, "ROLE_TS_ADMINISTRATION").contentType("text/csv")
                        .content("code,libelle_fr\nSOUTIEN,Soutien\nmauvais code,X\n"))
                .andExpect(jsonPath("$.applique").value(false))
                .andExpect(jsonPath("$.lignes[1].numero").value(3))
                .andExpect(jsonPath("$.lignes[1].issue").value("REFUSEE"));
        assertThat(base.queryForObject("select count(*) from valeur_referentiel where etablissement = ? and code = 'SOUTIEN'",
                Long.class, etablissement.code())).as("tout ou rien").isZero();
        mvc.perform(en(post(echange + "/import"), etablissement, "ROLE_TS_ADMINISTRATION").contentType("text/csv")
                        .content("libelle_fr\nX\n"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get(echange + "/export"), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }
}
