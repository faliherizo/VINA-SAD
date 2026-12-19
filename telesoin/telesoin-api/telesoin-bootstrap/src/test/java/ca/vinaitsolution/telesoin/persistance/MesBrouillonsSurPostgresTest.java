package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * « Mes brouillons » sur la vraie base (US-573, maquette E01, Q-E01-1; ADR-0181, note 6) : les brouillons de notes
 * et les saisies de formulaires en cours de la personne, tous usagers confondus, nommés par le registre; ni ceux
 * d'une autre personne, ni les brouillons clos, ni ceux d'un autre établissement; la portée d'équipe en clause; la
 * lecture journalisée et refusée sans permission.
 */
@AutoConfigureMockMvc
@DisplayName("Mes brouillons à terminer, sur PostgreSQL (Q-E01-1)")
class MesBrouillonsSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ADRESSE = "/api/interventions/brouillons/miens";
    private static final String AUTEUR = "essai.brouillons.inf";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotBrouillonsDeNotes brouillons;
    @Autowired private LectureDesBrouillonsATerminer lecture;

    private static MockHttpServletRequestBuilder comme(IdentifiantEtablissement etablissement, String qui,
                                                      String role) {
        return get(ADRESSE).header("X-Telesoin-Utilisateur", qui)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role);
    }

    private UUID note(IdentifiantEtablissement ou, IdentifiantUsager usager, String auteur, Instant le) {
        BrouillonDeNote brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ou, usager,
                auteur, null, le), BrouillonDeNote.Contenu.VIDE);
        brouillons.enregistrer(brouillon);
        return brouillon.identifiant();
    }

    private UUID formulaire(IdentifiantEtablissement ou, IdentifiantUsager usager, String statut, Instant le) {
        UUID identifiant = UUID.randomUUID();
        LocalDateTime moment = LocalDateTime.ofInstant(le, ZoneOffset.UTC);
        boolean enCours = "EN_COURS".equals(statut);
        jdbc.update("insert into formulaire_saisie (identifiant, etablissement, usager_id, code_formulaire, "
                        + "numero_version, auteur, ouverte_a, modifiee_a, statut, reponses, origines, close_a) "
                        + "values (?, ?, ?, 'ESSAI-CHUTES', 1, ?, ?, ?, ?, '{}', '{}', ?)",
                identifiant, ou.code(), usager.valeur(), AUTEUR, moment, moment, statut, enCours ? null : moment);
        return identifiant;
    }

    private void confier(IdentifiantEtablissement ou, IdentifiantUsager usager, UUID equipe) {
        jdbc.update("insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, "
                + "equipe_id, etat, active_a) values (?, ?, ?, 'MPOC', 1, ?, 'ACTIF', now())", UUID.randomUUID(),
                usager.valeur(), ou.code(), equipe);
    }

    private JsonNode lire(IdentifiantEtablissement ou, String qui) throws Exception {
        return JSON.readTree(mvc.perform(comme(ou, qui, "ROLE_TS_INTERVENANT")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("les brouillons en cours de la personne, notes et formulaires mêlés, du plus récent au plus ancien")
    void mesBrouillonsEnCours() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager lucie = inscritAuRegistre(ici);
        IdentifiantUsager autre = inscritAuRegistre(ici);
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UUID ancienne = note(ici, lucie, AUTEUR, maintenant.minus(2, ChronoUnit.HOURS));
        UUID recente = note(ici, autre, AUTEUR, maintenant.minus(5, ChronoUnit.MINUTES));
        UUID saisie = formulaire(ici, lucie, "EN_COURS", maintenant.minus(1, ChronoUnit.HOURS));
        // Ni le brouillon d'une collègue, ni une saisie abandonnée, ni un brouillon supprimé.
        note(ici, lucie, "essai.brouillons.collegue", maintenant);
        formulaire(ici, lucie, "ABANDONNEE", maintenant);
        BrouillonDeNote supprime = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ici, lucie,
                AUTEUR, null, maintenant), BrouillonDeNote.Contenu.VIDE);
        supprime.supprimer(AUTEUR, maintenant);
        brouillons.enregistrer(supprime);

        JsonNode lus = lire(ici, AUTEUR);

        assertThat(lus).hasSize(3);
        assertThat(lus.findValuesAsString("identifiant"))
                .containsExactly(recente.toString(), saisie.toString(), ancienne.toString());
        assertThat(lus.findValuesAsString("nature")).containsExactly("NOTE", "FORMULAIRE", "NOTE");
        assertThat(lus.get(1).get("usager").asString()).isEqualTo(lucie.valeur().toString());
        assertThat(lus.get(1).get("nomDeLUsager").asString()).isEqualTo("Lucie Essai");
        // Sans version publiée, le formulaire se nomme par son code.
        assertThat(lus.get(1).get("libelle").asString()).isEqualTo("ESSAI-CHUTES");
        // Une note libre n'a pas de libellé : le champ est omis, comme toute valeur nulle de l'API.
        assertThat(lus.get(0).path("libelle").isMissingNode() || lus.get(0).path("libelle").isNull()).isTrue();
        assertThat(lus.get(0).get("modifieA").asString()).isNotBlank();

        // Cloisonnement : la même personne, dans un autre établissement, n'y voit rien.
        assertThat(lire(nouvelEtablissement(), AUTEUR)).isEmpty();
    }

    @Test
    @DisplayName("la lecture est journalisée; sans permission de consigner ni de remplir, elle est refusée")
    void journaliseeEtRefusee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        lire(ici, AUTEUR);
        mvc.perform(comme(ici, "essai.brouillons.admin", "ROLE_TS_ADMINISTRATION")).andExpect(status().isForbidden());

        List<String> traces = jdbc.queryForList("select auteur || '|' || reussi from journal_utilisation "
                + "where etablissement = ? and acte = 'CONSULTER_MES_BROUILLONS'", String.class, ici.code());
        assertThat(traces).containsExactlyInAnyOrder(AUTEUR + "|true", "essai.brouillons.admin|false");
    }

    @Test
    @DisplayName("portée d'équipe : seul l'usager confié à une équipe de la personne laisse voir ses brouillons")
    void porteeDEquipe() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager suivie = inscritAuRegistre(ici);
        IdentifiantUsager ailleurs = inscritAuRegistre(ici);
        IdentifiantUsager sansEpisode = inscritAuRegistre(ici);
        UUID equipe = UUID.randomUUID();
        confier(ici, suivie, equipe);
        confier(ici, ailleurs, UUID.randomUUID());
        Instant maintenant = Instant.now();
        UUID visible = note(ici, suivie, AUTEUR, maintenant);
        note(ici, ailleurs, AUTEUR, maintenant);
        note(ici, sansEpisode, AUTEUR, maintenant);
        UUID saisieVisible = formulaire(ici, suivie, "EN_COURS", maintenant);
        formulaire(ici, sansEpisode, "EN_COURS", maintenant);
        ContexteAutorisation contexte = new ContexteAutorisation(AUTEUR, ici, Set.of(),
                Set.of(Role.ROLE_TS_INTERVENANT));
        PorteeDeLecture dEquipe = PorteeDeLecture.equipes(Set.of(new IdentifiantEquipe(equipe)));

        assertThat(lecture.notesEnCours(contexte, dEquipe, 50)).extracting(BrouillonATerminer::identifiant)
                .containsExactly(visible);
        assertThat(lecture.formulairesEnCours(contexte, dEquipe, 50)).extracting(BrouillonATerminer::identifiant)
                .containsExactly(saisieVisible);
        assertThat(lecture.notesEnCours(contexte, PorteeDeLecture.equipes(Set.of()), 50)).isEmpty();
        assertThat(lecture.notesEnCours(contexte, PorteeDeLecture.toutLEtablissement(), 50)).hasSize(3);
        assertThat(lecture.notesEnCours(contexte, PorteeDeLecture.toutLEtablissement(), 2)).hasSize(2);
    }
}
