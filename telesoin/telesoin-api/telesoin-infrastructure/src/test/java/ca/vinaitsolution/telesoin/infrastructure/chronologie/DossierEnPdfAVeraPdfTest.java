package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.pdf.ValidateurVeraPdf;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critères 3.8, 16.19 et 22.2 (ADR-0099) — le document lisible de l'archive du dossier est soumis à veraPDF, le
 * validateur de référence de la PDF Association, sous le profil PDF/A-2b : zéro non-conformité exigée.
 *
 * <p>Le document est extrait de l'archive que produit l'adaptateur du port {@code ProducteurDuPaquetDuDossier} :
 * c'est celui de l'export (critère 3.8) comme celui du paquet scellé à l'archivage (16.19, ADR-0092), qui passe par
 * le même producteur.
 */
@EssaiDIntegration
@DisplayName("Document lisible du dossier validé PDF/A-2b par veraPDF (ADR-0099)")
class DossierEnPdfAVeraPdfTest {

    private static ValidateurVeraPdf verapdf;

    @BeforeAll
    static void demarrer() {
        verapdf = new ValidateurVeraPdf();
    }

    @AfterAll
    static void arreter() {
        verapdf.close();
    }

    private static byte[] documentDe(DossierExporte dossier) throws Exception {
        return PaquetDuDossierZipTest.lire(new PaquetDuDossierZip().produire(dossier).octets())
                .get(PaquetDuDossierZip.DOCUMENT);
    }

    private static void exigerLaConformite(byte[] pdf) throws Exception {
        ValidateurVeraPdf.Rapport rapport = verapdf.valider(pdf, "2b");

        assertThat(rapport.profil()).isEqualTo("PDF/A-2b validation profile");
        assertThat(rapport.nonConformites()).as("règles enfreintes").isEmpty();
        assertThat(rapport.conforme()).isTrue();
        assertThat(rapport.reglesVerifiees()).isGreaterThan(100);
    }

    @Test
    @DisplayName("un dossier peuplé — éléments, signalements, compléments, historique, exclusions — est conforme")
    void dossierPeuple() throws Exception {
        exigerLaConformite(documentDe(PaquetDuDossierZipTest.peuple()));
    }

    @Test
    @DisplayName("ADR-0130 : un dossier avec ses pièces jointes — livrée et retirée, empreintes — est conforme")
    void dossierAvecPieces() throws Exception {
        exigerLaConformite(documentDe(PaquetDuDossierZipTest.avecPieces(new java.util.ArrayList<>())));
    }

    @Test
    @DisplayName("un dossier sans rubrique lisible est conforme aussi")
    void dossierVide() throws Exception {
        DossierExporte vide = DossierExporte.assembler(new DossierExporte.EnTete(
                        new DossierExporte.UsagerExporte(new IdentifiantUsager(new UUID(4, 20)), "Côté", "Élise",
                                LocalDate.of(1950, 1, 1)),
                        new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
                        ZonedDateTime.of(2026, 11, 24, 16, 0, 0, 0, ZoneId.of("America/Toronto"))))
                .exclure(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), RaisonDExclusion.MODULE_INACTIF).dossier();

        exigerLaConformite(documentDe(vide));
    }

    @Test
    @DisplayName("le témoin : un PDF ordinaire, sans métadonnées PDF/A, est refusé — le validateur n'acquiesce pas à tout")
    void temoinNonConforme() throws Exception {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, octets);
        document.open();
        document.add(new Paragraph("Sans police incorporée ni intention de sortie."));
        document.close();

        ValidateurVeraPdf.Rapport rapport = verapdf.valider(octets.toByteArray(), "2b");

        assertThat(rapport.conforme()).isFalse();
        assertThat(rapport.nonConformites()).extracting(ValidateurVeraPdf.NonConformite::clause)
                .contains("6.6.2.1", "6.2.11.4.1", "6.2.4.3");
    }
}
