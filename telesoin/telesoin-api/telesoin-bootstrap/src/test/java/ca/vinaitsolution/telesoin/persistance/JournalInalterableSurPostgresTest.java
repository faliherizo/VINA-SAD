package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * FONC-S02 (ADR-0013) — sur la vraie base : le journal scellé à l'écriture, une altération faite
 * directement en base détectée et localisée, l'ajout seul imposé par la base, et l'export.
 */
@AutoConfigureMockMvc
@DisplayName("Journal inaltérable sur PostgreSQL (FONC-S02, FONC-T02)")
class JournalInalterableSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;
    @Autowired private DepotJournal depot;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement,
                                                   String utilisateur, String roles) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles);
    }

    private MockHttpServletRequestBuilder integrite(IdentifiantEtablissement etablissement) {
        return en(get("/api/utilisation/journal/integrite"), etablissement, "admin", "ROLE_TS_ADMINISTRATION");
    }

    private void consigner(IdentifiantEtablissement etablissement, int nombre) {
        for (int i = 0; i < nombre; i++) {
            depot.consigner(new EntreeJournal(UUID.randomUUID(), etablissement, "inf." + i,
                    Set.of(Role.ROLE_TS_INTERVENANT), ActeJournalise.CONSULTER_DOSSIER, null,
                    Instant.now(), 5, true));
        }
    }

    /*
     * Altération par quelqu'un qui détient les droits du propriétaire de la base : le déclencheur
     * d'ajout seul est contourné le temps d'une transaction. C'est le cas que l'empreinte doit
     * révéler, puisque le déclencheur, lui, ne l'arrête pas.
     */
    private void alterer(String sql, Object... arguments) {
        new TransactionTemplate(transactions).executeWithoutResult(etat -> {
            jdbc.execute("set local session_replication_role = replica");
            assertThat(jdbc.update(sql, arguments)).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("une entrée modifiée directement en base est détectée, à son rang")
    void modificationDetectee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        consigner(ici, 3);
        mvc.perform(integrite(ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.integre").value(true))
                .andExpect(jsonPath("$.entreesVerifiees").value(3))
                .andExpect(jsonPath("$.entreesAnterieures").value(0));

        alterer("update journal_utilisation set auteur = 'faussaire' where etablissement = ? and rang = 2",
                ici.code());

        mvc.perform(integrite(ici))
                .andExpect(jsonPath("$.integre").value(false))
                .andExpect(jsonPath("$.entreesVerifiees").value(1))
                .andExpect(jsonPath("$.rupture.rang").value(2))
                .andExpect(jsonPath("$.rupture.motif").value("CONTENU_ALTERE"));
    }

    @Test
    @DisplayName("une entrée supprimée, puis une fin tronquée, sont détectées")
    void suppressionsDetectees() throws Exception {
        IdentifiantEtablissement milieu = nouvelEtablissement();
        IdentifiantEtablissement fin = nouvelEtablissement();
        consigner(milieu, 3);
        consigner(fin, 3);

        alterer("delete from journal_utilisation where etablissement = ? and rang = 2", milieu.code());
        alterer("delete from journal_utilisation where etablissement = ? and rang = 3", fin.code());

        mvc.perform(integrite(milieu))
                .andExpect(jsonPath("$.rupture.rang").value(3))
                .andExpect(jsonPath("$.rupture.motif").value("ENTREE_MANQUANTE"));
        mvc.perform(integrite(fin))
                .andExpect(jsonPath("$.rupture.rang").value(3))
                .andExpect(jsonPath("$.rupture.motif").value("FIN_TRONQUEE"));
    }

    @Test
    @DisplayName("FONC-T02 : la base refuse toute modification et toute suppression d'une entrée")
    void ajoutSeul() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        consigner(ici, 1);

        assertThatThrownBy(() -> jdbc.update(
                "update journal_utilisation set auteur = 'x' where etablissement = ?", ici.code()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update(
                "delete from journal_utilisation where etablissement = ?", ici.code()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("les entrées antérieures au scellement sont comptées à part; la chaîne part de l'origine")
    void anterieures() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        jdbc.update("""
                insert into journal_utilisation (id, etablissement, auteur, acte, survenu_a, duree_ms, reussi)
                values (?, ?, 'avant.migration', 'CONSULTER_DOSSIER', now(), 3, true)
                """, UUID.randomUUID(), ici.code());
        consigner(ici, 2);

        mvc.perform(integrite(ici))
                .andExpect(jsonPath("$.integre").value(true))
                .andExpect(jsonPath("$.entreesVerifiees").value(2))
                .andExpect(jsonPath("$.entreesAnterieures").value(1));
        assertThat(jdbc.queryForObject(
                "select empreinte_precedente from journal_utilisation where etablissement = ? and rang = 1",
                String.class, ici.code())).isEqualTo("0".repeat(64));
    }

    @Test
    @DisplayName("des actes simultanés d'un même établissement forment une seule chaîne, sans trou")
    void simultanes() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        List<Callable<Void>> actes = IntStream.range(0, 16).<Callable<Void>>mapToObj(i -> () -> {
            consigner(ici, 1);
            return null;
        }).toList();
        try (ExecutorService executeur = Executors.newFixedThreadPool(8)) {
            for (var resultat : executeur.invokeAll(actes)) {
                resultat.get();
            }
        }

        mvc.perform(integrite(ici))
                .andExpect(jsonPath("$.integre").value(true))
                .andExpect(jsonPath("$.entreesVerifiees").value(16));
    }

    @Test
    @DisplayName("l'export CSV rend la période, se trace lui-même, et reste réservé à qui consulte le journal")
    void export() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        mvc.perform(en(get("/api/tableau-bord/cohorte"), ici, "inf.export", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk());

        String csv = mvc.perform(en(get("/api/utilisation/journal/export"), ici, "admin.export",
                        "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"journal-" + ici.code() + ".csv\""))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(csv).startsWith("﻿survenu_a;auteur;roles;acte;libelle_acte;dossier;issue;duree_ms;"
                + "par_la_plateforme;precision\r\n");
        assertThat(csv).contains(";inf.export;ROLE_TS_INTERVENANT;CONSULTER_COHORTE;");
        mvc.perform(en(get("/api/utilisation/journal"), ici, "admin.relecture", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.elements[?(@.auteur == 'admin.export')].acte")
                        .value("EXPORTER_LE_JOURNAL"));

        mvc.perform(en(get("/api/utilisation/journal/export"), ici, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/utilisation/journal/integrite"), ici, "extr", "ROLE_TS_EXTRACTION"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Devis 16.14 : sans coffre, la confrontation aux témoins le dit; réservée à qui consulte le journal")
    void ancrages() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        consigner(ici, 2);
        // Un journal non vide : l'absence de coffre ne se confond pas avec un journal sans entrée à attester.
        for (String roles : List.of("ROLE_TS_ADMINISTRATION", "ROLE_TS_PILOTAGE")) {
            mvc.perform(en(get("/api/utilisation/journal/ancrages"), ici, "consultant", roles))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.etat").value("NON_CONFIGURE"))
                    .andExpect(jsonPath("$.temoinsDeTete").value(0))
                    .andExpect(jsonPath("$.dernierRang").value(0))
                    .andExpect(jsonPath("$.ecarts").isEmpty());
        }
        mvc.perform(en(get("/api/utilisation/journal/ancrages"), ici, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DYN-SA-09 : l'acte de l'exploitation paraît au journal de l'établissement visé, et là seulement")
    void journalPlateforme() throws Exception {
        IdentifiantEtablissement vise = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        IdentifiantEtablissement exploitation = IdentifiantEtablissement.capitaleNationale();

        mvc.perform(en(post("/api/exploitation/etablissements/" + vise.code() + "/modules/rapports/desactivation"),
                        exploitation, "exploitant.plateforme", "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isNoContent());

        mvc.perform(en(get("/api/utilisation/journal"), vise, "admin.vise", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.elements[?(@.auteur == 'exploitant.plateforme')].acte")
                        .value("ADMINISTRER_LES_MODULES"))
                .andExpect(jsonPath("$.elements[?(@.auteur == 'exploitant.plateforme')].parLaPlateforme")
                        .value(true));
        mvc.perform(en(get("/api/utilisation/journal"), voisin, "admin.voisin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.elements[?(@.auteur == 'exploitant.plateforme')]").isEmpty());
        mvc.perform(integrite(vise)).andExpect(jsonPath("$.integre").value(true));
    }
}
