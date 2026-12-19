package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-564 (addenda 1, Q12 et Q37 — critères 1.2, 8.3 et 12.1), sur la vraie base : les programmes-services du cadre
 * normatif I-CLSC du SAD et les prestataires de l'aide sont offerts à un nouvel établissement, et rejoignent, à la
 * lecture suivante et sans migration, l'établissement semé par une version précédente — sans rien lui retirer.
 */
@AutoConfigureMockMvc
@DisplayName("Cadre normatif du SAD : programmes-services et prestataires (US-564)")
class CadreNormatifDuSadSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final List<String> PROGRAMMES = List.of("SAPA", "DP", "DI_TSA", "SANTE_PHYSIQUE",
            "SOINS_PALLIATIFS", "SANTE_MENTALE", "SERVICES_GENERAUX");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ChargementDesReferentiels chargement;

    private List<String> programmesProposes(IdentifiantEtablissement etablissement) throws Exception {
        var reponse = mvc.perform(get("/api/referentiels/" + ReferentielsDeLOrganisation.PROGRAMME)
                        .header("X-Telesoin-Utilisateur", "essai")
                        .header("X-Telesoin-Etablissement", etablissement.code())
                        .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE")).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isEqualTo(200);
        JsonNode valeurs = JSON.readTree(corps);
        List<String> codes = new ArrayList<>();
        valeurs.forEach(valeur -> codes.add(valeur.get("code").asString()));
        return codes;
    }

    /** Le référentiel « programme » tel que l'ont semé les versions précédentes, usagers déjà rattachés. */
    private void semeParUneVersionPrecedente(IdentifiantEtablissement etablissement) {
        List<String[]> anciens = List.of(new String[] {"SAPA", "Soutien à l'autonomie des personnes âgées (SAPA)"},
                new String[] {"DP_DI_TSA", "Déficience physique, déficience intellectuelle et TSA"},
                new String[] {"SANTE_PHYSIQUE", "Santé physique"});
        for (int ordre = 0; ordre < anciens.size(); ordre++) {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                    + "values (?, ?, 'programme', ?, null, ?, true)", id, etablissement.code(), anciens.get(ordre)[0], ordre);
            jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', ?)",
                    id, anciens.get(ordre)[1]);
        }
    }

    @Test
    @DisplayName("un nouvel établissement reçoit les sept programmes-services du cadre normatif, DP et DI-TSA séparés")
    void etablissementNouveau() throws Exception {
        assertThat(programmesProposes(nouvelEtablissement())).containsExactlyElementsOf(PROGRAMMES);
    }

    @Test
    @DisplayName("l'établissement semé avant reçoit les programmes manquants, garde DP-DI-TSA, une seule fois")
    void etablissementExistant() throws Exception {
        IdentifiantEtablissement existant = nouvelEtablissement();
        semeParUneVersionPrecedente(existant);

        assertThat(programmesProposes(existant)).containsExactly("SAPA", "DP_DI_TSA", "SANTE_PHYSIQUE", "DP",
                "DI_TSA", "SOINS_PALLIATIFS", "SANTE_MENTALE", "SERVICES_GENERAUX");
        assertThat(programmesProposes(existant)).hasSize(8);
        assertThat(jdbc.queryForObject("select count(*) from valeur_referentiel where etablissement = ? "
                + "and type_cle = 'programme'", Integer.class, existant.code())).isEqualTo(8);
        assertThat(jdbc.queryForObject("select l.libelle from libelle_referentiel l join valeur_referentiel v "
                + "on v.id = l.valeur_id where v.etablissement = ? and v.code = 'DI_TSA' and l.langue = 'en-CA'",
                String.class, existant.code())).isEqualTo("Intellectual disability and autism spectrum disorder");
    }

    @Test
    @DisplayName("les prestataires de l'aide comptent l'aide interne (ASSS) et l'allocation directe (AAD)")
    void prestataires() {
        List<String> types = chargement.charger(nouvelEtablissement(), ReferentielsDesPartenaires.TYPE).valeurs()
                .stream().map(ValeurDeReferentiel::code).toList();

        assertThat(types).containsExactly("EESAD", "RPA", "RI", "RTF", "ASSS", "AAD", "AUTRE_FOURNISSEUR");
    }
}
