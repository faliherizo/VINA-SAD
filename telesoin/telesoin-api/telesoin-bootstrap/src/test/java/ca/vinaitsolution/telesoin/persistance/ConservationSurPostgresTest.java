package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.journal.VerifierLIntegriteDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.CalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 * Lot TI 9 — critères 16.19 et 16.14 du Devis sur la vraie base (Liquibase 082, ADR-0036) : catégories
 * semées sans durée, épuration approuvée qui détruit par le moteur de destruction, journal épuré par
 * son début sous ancre et toujours vérifiable, registres en ajout seul, verrou du journal qui ne cède
 * qu'à l'ancre de la transaction d'une épuration approuvée.
 */
@AutoConfigureMockMvc
@DisplayName("Conservation, gel et épuration sur PostgreSQL (critères 16.19, 16.14)")
class ConservationSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotJournal journal;
    @Autowired private VerifierLIntegriteDuJournal verifier;
    @Autowired private DepotCalendrierDeConservation calendrier;
    @Autowired private DepotGelsDeConservation gels;
    @Autowired private DepotEpurations epurations;
    @Autowired private EpurateurDuJournal epurateur;

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String qui) {
        return requete.header("X-Telesoin-Utilisateur", qui)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "CONV4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private UUID usagerInscritLe(IdentifiantEtablissement etablissement, LocalDate jour) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Nom', 'Prénom', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, etablissement.code(), nam(), java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.valueOf(jour.atTime(12, 0)));
        return usager;
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int statut) throws Exception {
        String corps = mvc.perform(requete).andExpect(status().is(statut)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return corps.isBlank() ? null : JSON.readTree(corps);
    }

    private String categorie(IdentifiantEtablissement ici, String libelle) throws Exception {
        for (JsonNode categorie : lire(admin(get("/api/conservation/calendrier"), ici, "admin.a"), 200).get("categories")) {
            if (categorie.get("libelle").asString().equals(libelle)) {
                return categorie.get("identifiant").asString();
            }
        }
        throw new AssertionError("catégorie absente : " + libelle);
    }

    private void regle(IdentifiantEtablissement ici, String libelle, int mois, String depart) throws Exception {
        lire(admin(post("/api/conservation/calendrier"), ici, "admin.a").content(JSON.writeValueAsString(Map.of(
                "categorie", categorie(ici, libelle), "dureeMois", mois, "permanente", false, "pointDeDepart", depart,
                "enVigueurLe", "2020-01-01", "referenceDApprobation", "Calendrier approuvé, règle 100-12"))), 201);
    }

    @Test
    @DisplayName("semence : « Dossier de l'usager » et « Journal d'utilisation », sans durée — rien n'est échu")
    void semence() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        usagerInscritLe(ici, LocalDate.of(2000, 1, 1));

        mvc.perform(admin(get("/api/conservation/calendrier"), ici, "admin.a")).andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[*].libelle").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "Dossier de l'usager", "Journal d'utilisation")))
                .andExpect(jsonPath("$.categories[0].enVigueur").doesNotExist());
        mvc.perform(admin(post("/api/conservation/epurations"), ici, "admin.a")).andExpect(status().is(422));
        assertThat(jdbc.queryForObject("select count(*) from proposition_d_epuration where etablissement = ?",
                Long.class, ici.code())).isZero();
    }

    @Test
    @DisplayName("épuration approuvée : le dossier échu est détruit par le moteur; instruction, journal d'effacement et rapport restent")
    void dossierEchuDetruit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        regle(ici, "Dossier de l'usager", 24, "INSCRIPTION");
        UUID echu = usagerInscritLe(ici, LocalDate.of(2020, 1, 1));
        UUID gele = usagerInscritLe(ici, LocalDate.of(2020, 1, 1));
        UUID recent = usagerInscritLe(ici, LocalDate.now().minusMonths(1));
        UUID ailleurs = usagerInscritLe(voisin, LocalDate.of(2020, 1, 1));
        lire(admin(post("/api/conservation/gels"), ici, "admin.a").content(JSON.writeValueAsString(Map.of(
                "usager", gele.toString(), "motif", "Recours", "autorite", "Contentieux 2026-44"))), 201);

        JsonNode proposee = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 201);
        assertThat(proposee.get("elements")).hasSize(1);
        assertThat(proposee.get("elements").get(0).get("usager").asString()).isEqualTo(echu.toString());
        String identifiant = proposee.get("identifiant").asString();

        lire(admin(post("/api/conservation/epurations/" + identifiant + "/approbation"), ici, "admin.a")
                .content("{}"), 403);
        lire(admin(get("/api/conservation/epurations/" + identifiant), voisin, "admin.a"), 404);
        JsonNode executee = lire(admin(post("/api/conservation/epurations/" + identifiant + "/approbation"), ici,
                "admin.b").content("{\"motif\":\"Conforme\"}"), 200);

        assertThat(executee.get("situation").asString()).isEqualTo("APPROUVEE");
        assertThat(executee.get("rapport").get("detruits").asInt()).isOne();
        String instruction = executee.get("rapport").get("resultats").get(0).get("instruction").asString();
        assertThat(jdbc.queryForObject("select count(*) from usager where identifiant = ?", Long.class, echu)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from usager where identifiant in (?, ?, ?)", Long.class,
                gele, recent, ailleurs)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from journal_effacement where instruction = ?::uuid",
                Long.class, instruction)).isOne();
        assertThat(jdbc.queryForObject("select executee_par from journal_effacement where instruction = ?::uuid",
                String.class, instruction)).isEqualTo("admin.b");
        assertThat(jdbc.queryForObject("select count(*) from gel_de_conservation where usager = ?", Long.class, gele))
                .isOne();
        assertThat(jdbc.queryForObject("select count(*) from element_d_epuration where usager = ?", Long.class, echu))
                .as("la preuve de la décision reste").isOne();
        lire(admin(post("/api/conservation/epurations/" + identifiant + "/refus"), ici, "admin.c")
                .content("{\"motif\":\"Trop tard\"}"), 422);
        assertThat(lire(admin(get("/api/conservation/epurations"), ici, "admin.c"), 200).get(0).get("detruits").asInt())
                .isOne();
        assertThat(lire(admin(get("/api/conservation/epurations/" + identifiant), ici, "admin.c"), 200)
                .get("rapport").get("executeePar").asString()).isEqualTo("admin.b");
    }

    @Test
    @DisplayName("journal entièrement ancien : tout est retiré jusqu'au dernier rang scellé; décisions et levées concurrentes refusées")
    void journalEntierEtConcurrence() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Instant ancien = Instant.now().minus(800, ChronoUnit.DAYS);
        for (int i = 0; i < 2; i++) {
            journal.consigner(EntreeJournal.de(ici, "inf.ancien", Set.of(Role.ROLE_TS_INTERVENANT),
                    ActeJournalise.CONSULTER_COHORTE, null, ancien.plusSeconds(i), 5, true));
        }
        Instant maintenant = Instant.now();
        PropositionDEpuration proposition = PropositionDEpuration.proposer(
                new Consignation(UUID.randomUUID(), ici, "admin.a", maintenant.minusSeconds(5)),
                List.of(ElementDEpuration.journal(LocalDate.now(), 2, "version 1 : 12 mois")));
        epurations.proposer(proposition);
        EpurationApprouvee approbation = proposition.approuver("admin.b", maintenant, Optional.empty());
        epurations.decider(approbation.proposition());
        assertThatThrownBy(() -> epurations.decider(approbation.proposition()))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("décidée");

        EpurateurDuJournal.EpurationDuJournal faite = epurateur.epurer(approbation, maintenant, Set.of());

        assertThat(faite.entrees()).isEqualTo(2);
        assertThat(faite.ancre().rang()).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ?", Long.class,
                ici.code())).isZero();

        GelDeConservation gel = GelDeConservation.surLUsager(UUID.randomUUID(), ici, UUID.randomUUID(),
                new ActeDeGel("Recours", "Contentieux", "admin.a", maintenant.minusSeconds(1)));
        gels.poser(gel);
        GelDeConservation leve = gel.lever(new ActeDeGel("Réglé", "Contentieux", "admin.b", maintenant));
        gels.lever(leve);
        assertThatThrownBy(() -> gels.lever(leve)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("vient d'être levé");

        CategorieDeConservation documents = new CategorieDeConservation(new IdentifiantValeur(UUID.fromString(
                categorie(ici, "Dossier de l'usager"))), "Dossier de l'usager", true, Optional.empty());
        RegleDeConservation regle = new CalendrierDeConservation(List.of()).consigner(documents,
                new TermesDeLaRegle(DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION, LocalDate.now(), "R-1"),
                new Consignation(UUID.randomUUID(), ici, "admin.a", maintenant));
        calendrier.ajouter(regle);
        RegleDeConservation concurrente = new RegleDeConservation(new Consignation(UUID.randomUUID(), ici, "admin.b",
                maintenant), regle.categorie(), 1, regle.termes());
        assertThatThrownBy(() -> calendrier.ajouter(concurrente)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("vient d'être consignée");
    }

    @Test
    @DisplayName("US-471 : le gel d'un usager n'arrête l'épuration du journal qu'à la première entrée qui le désigne")
    void journalEpureJusquAuGel() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID gele = usagerInscritLe(ici, LocalDate.of(2020, 1, 1));
        Instant ancien = Instant.now().minus(800, ChronoUnit.DAYS);
        List<UUID> usagers = Arrays.asList(null, gele, null);
        for (int i = 0; i < usagers.size(); i++) {
            journal.consigner(EntreeJournal.de(ici, "inf.ancien", Set.of(Role.ROLE_TS_INTERVENANT),
                    ActeJournalise.CONSULTER_COHORTE, usagers.get(i) == null ? null : new IdentifiantUsager(usagers.get(i)),
                    ancien.plusSeconds(i), 5, true));
        }
        regle(ici, "Journal d'utilisation", 12, "DATE_DE_L_ENTREE");
        lire(admin(post("/api/conservation/gels"), ici, "admin.a").content(JSON.writeValueAsString(Map.of(
                "usager", gele.toString(), "motif", "Recours", "autorite", "Contentieux 2026-44"))), 201);

        JsonNode proposee = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 201);
        assertThat(proposee.get("elements").get(0).get("volume").asInt()).isOne();
        JsonNode executee = lire(admin(post("/api/conservation/epurations/" + proposee.get("identifiant").asString()
                + "/approbation"), ici, "admin.b").content("{}"), 200);

        JsonNode resultat = executee.get("rapport").get("resultats").get(0);
        assertThat(resultat.get("volume").asInt()).isOne();
        assertThat(resultat.get("detail").asString()).contains("première entrée qui désigne un usager gelé");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and auteur = "
                + "'inf.ancien'", Long.class, ici.code())).as("l'entrée gelée et celle qui la suit").isEqualTo(2);
        assertThat(verifier.executer(new ContexteAutorisation("admin.a", ici, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION))).integre()).isTrue();
        lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 422);
    }

    @Test
    @DisplayName("journal : les entrées anciennes sont retirées par le début, l'ancre posée, la chaîne restante intègre")
    void journalEpure() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Instant ancien = Instant.now().minus(800, ChronoUnit.DAYS);
        for (int i = 0; i < 3; i++) {
            journal.consigner(EntreeJournal.de(ici, "inf.ancien", Set.of(Role.ROLE_TS_INTERVENANT),
                    ActeJournalise.CONSULTER_COHORTE, null, ancien.plusSeconds(i), 5, true));
        }
        journal.consigner(EntreeJournal.de(ici, "inf.recent", Set.of(Role.ROLE_TS_INTERVENANT),
                ActeJournalise.CONSULTER_COHORTE, null, Instant.now().minus(2, ChronoUnit.DAYS), 5, true));
        regle(ici, "Journal d'utilisation", 12, "DATE_DE_L_ENTREE");

        JsonNode proposee = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 201);
        assertThat(proposee.get("elements").get(0).get("volume").asInt()).isEqualTo(3);
        JsonNode executee = lire(admin(post("/api/conservation/epurations/" + proposee.get("identifiant").asString()
                + "/approbation"), ici, "admin.b").content("{}"), 200);

        assertThat(executee.get("rapport").get("resultats").get(0).get("volume").asInt()).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and auteur = "
                + "'inf.ancien'", Long.class, ici.code())).isZero();
        assertThat(jdbc.queryForObject("select rang from ancre_du_journal where etablissement = ?", Long.class,
                ici.code())).isEqualTo(3);
        VerifierLIntegriteDuJournal.VueIntegrite integrite = verifier.executer(new ContexteAutorisation("admin.a", ici,
                Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION)));
        assertThat(integrite.integre()).isTrue();
        assertThat(integrite.entreesEpurees()).isEqualTo(3);
        assertThat(integrite.entreesVerifiees()).isPositive();
    }

    @Test
    @DisplayName("ajout seul : registres et journal refusent modification et suppression hors d'une épuration approuvée")
    void ajoutSeul() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        regle(ici, "Dossier de l'usager", 24, "INSCRIPTION");
        journal.consigner(EntreeJournal.de(ici, "inf.ancien", Set.of(Role.ROLE_TS_INTERVENANT),
                ActeJournalise.CONSULTER_COHORTE, null, Instant.now().minus(800, ChronoUnit.DAYS), 5, true));

        assertThatThrownBy(() -> jdbc.update("update regle_de_conservation set duree_mois = 1 where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from regle_de_conservation where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from journal_utilisation where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
        UUID ancreEtrangere = UUID.randomUUID();
        assertThatThrownBy(() -> jdbc.execute((java.sql.Connection connexion) -> {
            boolean auto = connexion.getAutoCommit();
            connexion.setAutoCommit(false);
            try (var annonce = connexion.prepareStatement(
                    "select set_config('telesoin.epuration_du_journal_en_cours', ?, true)");
                 var suppression = connexion.prepareStatement("delete from journal_utilisation where etablissement = ?")) {
                annonce.setString(1, ancreEtrangere.toString());
                annonce.execute();
                suppression.setString(1, ici.code());
                return suppression.executeUpdate();
            } finally {
                connexion.rollback();
                connexion.setAutoCommit(auto);
            }
        })).as("une ancre qui n'existe pas n'ouvre rien").hasMessageContaining("ajout seul");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ?", Long.class,
                ici.code())).isPositive();
    }
}
