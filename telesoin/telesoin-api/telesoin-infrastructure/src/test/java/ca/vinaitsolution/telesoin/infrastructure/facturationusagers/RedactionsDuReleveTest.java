package ca.vinaitsolution.telesoin.infrastructure.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.facturationusagers.DocumentExporte;
import ca.vinaitsolution.telesoin.application.facturationusagers.FormatDExport;
import ca.vinaitsolution.telesoin.application.facturationusagers.ReleveARediger;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.EtatDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDAvoir;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLaCloture;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDesTotaux;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuType;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EffectifsDuMois;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.TraductionParRessources;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdSerializer;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-630 (ADR-0250) — les trois rédactions d'un relevé : les mêmes rubriques sous les libellés de la langue demandée;
 * le détail pseudonymisé n'y paraît que si le relevé est rédigé pour l'établissement; un champ saisi ne devient jamais
 * une formule du tableur.
 */
@DisplayName("Rédaction d'un relevé de facturation en CSV, JSON et PDF (US-630)")
class RedactionsDuReleveTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private static final TraductionParRessources TRADUCTION = new TraductionParRessources();
    private static final Instant CLOS_LE = Instant.parse("2027-04-02T15:00:00Z");
    private static final ObjectMapper JSON = JsonMapper.builder()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS).build();

    private static VueDuReleve releve(boolean clos) {
        VueDuType courtTerme = new VueDuType("COURT_TERME", 1, "60.00", "5.00", 4, 1412L, 0L, -113L, false);
        VueDuType longTerme = new VueDuType("LONG_TERME", 2, null, null, 9, null, null, null, true);
        VueDesTotaux totaux = new VueDesTotaux("SQ-CN", "2027-03", "USAGERS", 1, 2,
                new EffectifsDuMois(3, 1, 1, 3, 1, 2, 1), courtTerme, longTerme, clos ? "25.00" : null);
        VueDeLaCloture cloture = clos ? new VueDeLaCloture("a".repeat(64), CLOS_LE, "vina", 1, true) : null;
        List<VueDAvoir> avoirs = clos ? List.of(new VueDAvoir(1, "2.50", "=HYPERLINK(\"x\")", CLOS_LE, "vina"))
                : List.of();
        return new VueDuReleve(totaux, clos ? EtatDuReleve.CLOS : EtatDuReleve.PROVISOIRE, cloture, avoirs,
                clos ? "2.50" : "0.00", clos ? "22.50" : null);
    }

    private static final List<VueDeLigne> LIGNES = List.of(new VueDeLigne("0123456789abcdef", "LONG_TERME", true),
            new VueDeLigne("fedcba9876543210", "COURT_TERME", false));

    private static String csv(ReleveARediger releve) {
        return new String(new ReleveEnCsv(TRADUCTION).rediger(releve).contenu(), StandardCharsets.UTF_8);
    }

    private static String pdf(DocumentExporte document) throws IOException {
        PdfReader lecteur = new PdfReader(document.contenu());
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(new PdfTextExtractor(lecteur).getTextFromPage(page)).append('\n');
        }
        return texte.toString();
    }

    @Test
    @DisplayName("le CSV des totaux : marque d'ordre, rubriques en français, guillemets doublés, aucune ligne d'usager")
    void csvDesTotaux() {
        String texte = csv(ReleveARediger.auxTotaux(releve(true), LangueDeLibelle.FRANCAIS));

        assertThat(texte).startsWith("﻿\"Rubrique\",\"Valeur\"\r\n")
                .contains("\"Montant total\",\"25.00 $\"", "\"Court terme (item 12) — Montant du mois\",\"5.00 $\"",
                        "\"Long terme (item 11) — Volume annuel du bordereau\",\"—\"",
                        "\"Long terme (item 11) — Seuil d'alerte atteint\",\"Oui\"",
                        "\"Court terme (item 12) — Consommation du volume\",\"0 %\"",
                        "\"Avoir n° 1\",\"2.50 $ — =HYPERLINK(\"\"x\"\")\"", "\"Empreinte vérifiée\",\"Oui\"",
                        "aucun usager n'y est désigné")
                .doesNotContain("Pseudonyme", "0123456789abcdef");
        assertThat(new ReleveEnCsv(TRADUCTION).rediger(ReleveARediger.auxTotaux(releve(true), LangueDeLibelle.FRANCAIS)))
                .extracting(DocumentExporte::nomDeFichier, DocumentExporte::typeDeContenu)
                .containsExactly("releve-SQ-CN-2027-03-totaux.csv", "text/csv;charset=UTF-8");
    }

    @Test
    @DisplayName("le CSV détaillé, en anglais : les lignes pseudonymisées suivent sous leur en-tête")
    void csvDetailleEnAnglais() {
        String texte = csv(ReleveARediger.detaille(releve(false), LIGNES, ANGLAIS));

        assertThat(texte).contains("\"Pseudonym\",\"Monitoring type\",\"moved to long term\"",
                        "\"0123456789abcdef\",\"Long term (item 11)\",\"Yes\"",
                        "\"fedcba9876543210\",\"Short term (item 12)\",\"No\"",
                        "\"Status\",\"Provisional, calculated on request\"", "\"Total amount\",\"—\"")
                .doesNotContain("Closed on");
    }

    @Test
    @DisplayName("un champ qui commencerait une formule du tableur est neutralisé; les autres restent tels quels")
    void champs() {
        assertThat(ReleveEnCsv.champ("")).isEqualTo("\"\"");
        assertThat(ReleveEnCsv.champ("-5")).isEqualTo("\"'-5\"");
        assertThat(ReleveEnCsv.champ("+1")).isEqualTo("\"'+1\"");
        assertThat(ReleveEnCsv.champ("@a")).isEqualTo("\"'@a\"");
        assertThat(ReleveEnCsv.champ("\tx")).isEqualTo("\"'\tx\"");
        assertThat(ReleveEnCsv.champ("\rx")).isEqualTo("\"'\rx\"");
        assertThat(ReleveEnCsv.champ("Mars")).isEqualTo("\"Mars\"");
    }

    @Test
    @DisplayName("le JSON porte le relevé, et ses lignes seulement pour l'établissement")
    void json() throws IOException {
        ReleveEnJson redaction = new ReleveEnJson(JSON);
        DocumentExporte totaux = redaction.rediger(ReleveARediger.auxTotaux(releve(true), LangueDeLibelle.FRANCAIS));
        DocumentExporte detail = redaction.rediger(ReleveARediger.detaille(releve(true), LIGNES, ANGLAIS));

        JsonNode lu = JSON.readTree(totaux.contenu());
        assertThat(lu.path("releve").path("totaux").path("montantTotal").asString()).isEqualTo("25.00");
        assertThat(lu.has("lignes")).isFalse();
        assertThat(JSON.readTree(detail.contenu()).path("lignes").get(0).path("pseudonyme").asString())
                .isEqualTo("0123456789abcdef");
        assertThat(detail.nomDeFichier()).isEqualTo("releve-SQ-CN-2027-03-detail.json");
        assertThat(redaction.format()).isEqualTo(FormatDExport.JSON);
    }

    @Test
    @DisplayName("un relevé que Jackson ne sait pas écrire est une panne, non un fichier vide")
    void jsonIllisible() {
        ObjectMapper sansLesDates = JsonMapper.builderWithJackson2Defaults()
                .addModule(new SimpleModule().addSerializer(Instant.class, new StdSerializer<>(Instant.class) {
                    @Override
                    public void serialize(Instant date, JsonGenerator sortie, SerializationContext contexte) {
                        contexte.reportBadDefinition(Instant.class, "date refusée");
                    }
                })).build();
        ReleveEnJson redaction = new ReleveEnJson(sansLesDates);

        assertThatThrownBy(() -> redaction.rediger(ReleveARediger.auxTotaux(releve(true), LangueDeLibelle.FRANCAIS)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("le PDF : titre, rubriques, avoirs, clôture et détail; la mention dit ce qu'il contient")
    void pdfDetaille() throws IOException {
        ReleveEnPdf redaction = new ReleveEnPdf(TRADUCTION, Clock.fixed(CLOS_LE, ZoneOffset.UTC));
        DocumentExporte document = redaction.rediger(ReleveARediger.detaille(releve(true), LIGNES,
                LangueDeLibelle.FRANCAIS));

        String texte = pdf(document);
        assertThat(texte).contains("Relevé mensuel des usagers facturés", "Montant net : 22.50 $", "Avoirs",
                "Avoir n° 1", "Clôture", "Détail pseudonymisé", "0123456789abcdef — Long terme (item 11) (passé au long terme)",
                "pseudonyme propre à la facturation");
        assertThat(document.typeDeContenu()).isEqualTo("application/pdf");
        assertThat(redaction.format()).isEqualTo(FormatDExport.PDF);
    }

    @Test
    @DisplayName("le PDF des totaux d'un mois provisoire : ni avoirs, ni clôture, ni détail")
    void pdfProvisoire() throws IOException {
        String texte = pdf(new ReleveEnPdf(TRADUCTION, Clock.systemUTC())
                .rediger(ReleveARediger.auxTotaux(releve(false), ANGLAIS)));

        assertThat(texte).contains("Monthly statement of billed patients", "Provisional")
                .doesNotContain("Credit notes", "Closing", "Pseudonymised detail");
    }

    @Test
    @DisplayName("un libellé que ni la langue ni le français ne rédigent est une panne de livraison")
    void libelleNonLivre() {
        ReleveEnCsv sansLibelles = new ReleveEnCsv(cle -> Optional.empty());

        assertThatThrownBy(() -> sansLibelles.rediger(ReleveARediger.auxTotaux(releve(true), ANGLAIS)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("document.releve-facturation.");
        assertThat(sansLibelles.format()).isEqualTo(FormatDExport.CSV);
    }
}
