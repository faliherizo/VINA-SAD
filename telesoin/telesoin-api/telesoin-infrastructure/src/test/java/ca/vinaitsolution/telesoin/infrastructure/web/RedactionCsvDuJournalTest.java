package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal.VueEntree;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * FONC-S02 (Contrat 10.12.02) — le CSV remis à l'organisme s'ouvre tel quel dans un tableur réglé en
 * français, sans colonne décalée ni formule exécutée.
 */
@DisplayName("Rédaction CSV du journal exporté")
class RedactionCsvDuJournalTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");

    private static VueEntree entree(String auteur, String usager, boolean reussi, boolean plateforme) {
        return new VueEntree(Instant.parse("2026-11-17T14:02:11Z"), auteur,
                List.of("ROLE_TS_INSCRIPTION", "ROLE_TS_INTERVENANT"), "CONSULTER_DOSSIER",
                "Consultation d'un dossier", usager, reussi, 18, plateforme,
                plateforme ? "Archive chiffrée pour la clé ABCD" : null);
    }

    @Test
    @DisplayName("en-têtes posés à la première ligne; date avec décalage; issue et provenance en clair")
    void lignes() throws Exception {
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        RedactionCsvDuJournal redaction = new RedactionCsvDuJournal(reponse, "journal-SQ-CN.csv", QUEBEC);

        redaction.ecrire(entree("inf.tremblay", "44444444-4444-4444-8444-444444444444", true, false));
        redaction.ecrire(entree("exploitation", null, false, true));
        redaction.terminer();

        assertThat(reponse.getContentType()).startsWith("text/csv");
        assertThat(reponse.getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"journal-SQ-CN.csv\"");
        assertThat(reponse.getContentAsString()).isEqualTo("﻿"
                + "survenu_a;auteur;roles;acte;libelle_acte;dossier;issue;duree_ms;par_la_plateforme;precision\r\n"
                + "2026-11-17T09:02:11-05:00;inf.tremblay;ROLE_TS_INSCRIPTION ROLE_TS_INTERVENANT;"
                + "CONSULTER_DOSSIER;Consultation d'un dossier;44444444-4444-4444-8444-444444444444;"
                + "accordé;18;non;\r\n"
                + "2026-11-17T09:02:11-05:00;exploitation;ROLE_TS_INSCRIPTION ROLE_TS_INTERVENANT;"
                + "CONSULTER_DOSSIER;Consultation d'un dossier;;refusé;18;oui;Archive chiffrée pour la clé ABCD\r\n");
    }

    @Test
    @DisplayName("sans entrée, le fichier n'a que son en-tête")
    void vide() throws Exception {
        MockHttpServletResponse reponse = new MockHttpServletResponse();

        new RedactionCsvDuJournal(reponse, "journal.csv", QUEBEC).terminer();

        assertThat(reponse.getContentAsString()).hasLineCount(1).startsWith("﻿survenu_a;");
    }

    @Test
    @DisplayName("formule neutralisée; séparateur, guillemet et saut de ligne mis entre guillemets")
    void cellules() {
        assertThat(RedactionCsvDuJournal.cellule("")).isEmpty();
        assertThat(RedactionCsvDuJournal.cellule("inf.tremblay")).isEqualTo("inf.tremblay");
        assertThat(RedactionCsvDuJournal.cellule("=HYPERLINK(\"x\")")).isEqualTo("\"'=HYPERLINK(\"\"x\"\")\"");
        assertThat(RedactionCsvDuJournal.cellule("+1")).isEqualTo("'+1");
        assertThat(RedactionCsvDuJournal.cellule("-1")).isEqualTo("'-1");
        assertThat(RedactionCsvDuJournal.cellule("@a")).isEqualTo("'@a");
        assertThat(RedactionCsvDuJournal.cellule("a;b")).isEqualTo("\"a;b\"");
        assertThat(RedactionCsvDuJournal.cellule("a\nb")).isEqualTo("\"a\nb\"");
        assertThat(RedactionCsvDuJournal.cellule("a\rb")).isEqualTo("\"a\rb\"");
    }

    @Test
    @DisplayName("une réponse dont le flux est fermé fait échouer l'export, sans le taire")
    void fluxIndisponible() {
        MockHttpServletResponse fermee = new MockHttpServletResponse() {
            @Override
            public PrintWriter getWriter() throws java.io.UnsupportedEncodingException {
                throw new java.io.UnsupportedEncodingException("flux fermé");
            }
        };
        RedactionCsvDuJournal redaction = new RedactionCsvDuJournal(fermee, "journal.csv", QUEBEC);

        assertThatThrownBy(redaction::terminer).isInstanceOf(UncheckedIOException.class)
                .hasCauseInstanceOf(IOException.class);
    }
}
