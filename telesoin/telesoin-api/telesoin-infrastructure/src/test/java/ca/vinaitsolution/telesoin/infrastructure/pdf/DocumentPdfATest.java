package ca.vinaitsolution.telesoin.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfArray;
import com.lowagie.text.pdf.PdfDictionary;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfObject;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0099 — ce qui fait d'un document un PDF/A-2b, vérifié dans le fichier écrit : la déclaration XMP, la
 * concordance des métadonnées, l'intention de sortie sRGB, la police incorporée en entier. La conformité à la
 * norme entière est l'affaire de veraPDF ({@code DossierEnPdfAVeraPdfTest}); ces essais-ci disent pourquoi un
 * fichier échouerait.
 */
@DisplayName("Document PDF/A-2b (ADR-0099)")
class DocumentPdfATest {

    private static final ZonedDateTime LE = ZonedDateTime.of(2026, 11, 20, 9, 30, 15, 987_000_000,
            ZoneId.of("America/Toronto"));

    private static byte[] document(String titre, String auteur) throws IOException {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        Document document = new Document();
        DocumentPdfA.ouvrir(document, octets, new DocumentPdfA.Identification(titre, auteur, LE));
        document.add(new Paragraph("Flèche → et « guillemets »", new Font(DocumentPdfA.police(), 10)));
        document.close();
        return octets.toByteArray();
    }

    private static String xmpDe(PdfReader lecteur) throws IOException {
        return new String(lecteur.getMetadata(), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("les métadonnées XMP déclarent la partie 2, niveau B, et reprennent titre, auteur, outil et dates")
    void declaration() throws IOException {
        PdfReader lecteur = new PdfReader(document("Dossier de l'usager — Rita Tremblay", "pilote.essai"));

        String xmp = xmpDe(lecteur);
        assertThat(xmp).contains("<pdfaid:part>2</pdfaid:part>", "<pdfaid:conformance>B</pdfaid:conformance>",
                "Dossier de l'usager — Rita Tremblay", "<rdf:li>pilote.essai</rdf:li>",
                "<xmp:CreatorTool>VINA TÉLÉSOIN</xmp:CreatorTool>", "<pdf:Producer>VINA TÉLÉSOIN</pdf:Producer>",
                "<xmp:CreateDate>2026-11-20T09:30:15-05:00</xmp:CreateDate>",
                "<xmp:ModifyDate>2026-11-20T09:30:15-05:00</xmp:ModifyDate>");
        Map<String, String> info = lecteur.getInfo();
        assertThat(info).containsEntry("Title", "Dossier de l'usager — Rita Tremblay")
                .containsEntry("Author", "pilote.essai").containsEntry("Creator", "VINA TÉLÉSOIN")
                .containsEntry("Producer", "VINA TÉLÉSOIN");
        // Les dates du dictionnaire sont celles des métadonnées XMP, à la seconde, au fuseau de l'établissement.
        assertThat(info.get("CreationDate")).startsWith("D:20261120093015-05'00");
        assertThat(info.get("ModDate")).isEqualTo(info.get("CreationDate"));
    }

    @Test
    @DisplayName("un titre ou un auteur qui contiennent du balisage restent du texte dans le XMP")
    void echappement() throws IOException {
        String xmp = xmpDe(new PdfReader(document("A & B <i>\"x\"</i>", "o'neil & cie")));

        assertThat(xmp).contains("A &amp; B &lt;i&gt;&quot;x&quot;&lt;/i&gt;", "o'neil &amp; cie")
                .doesNotContain("<i>");
    }

    @Test
    @DisplayName("l'intention de sortie est le profil ICC sRGB, déclarée pour PDF/A")
    void intentionDeSortie() throws IOException {
        PdfReader lecteur = new PdfReader(document("Titre", "auteur"));

        PdfArray intentions = lecteur.getCatalog().getAsArray(PdfName.OUTPUTINTENTS);
        assertThat(intentions.size()).isOne();
        PdfDictionary intention = intentions.getAsDict(0);
        assertThat(intention.getAsName(PdfName.S)).isEqualTo(new PdfName("GTS_PDFA1"));
        assertThat(intention.getAsString(PdfName.INFO).toUnicodeString()).isEqualTo("sRGB IEC61966-2.1");
        PdfStream profil = (PdfStream) PdfReader.getPdfObject(intention.get(PdfName.DESTOUTPUTPROFILE));
        assertThat(profil.getAsNumber(PdfName.N).intValue()).isEqualTo(3);
    }

    @Test
    @DisplayName("la police est incorporée en entier : programme présent, sans préfixe de sous-ensemble")
    void policeEntiere() throws IOException {
        PdfReader lecteur = new PdfReader(document("Titre", "auteur"));

        List<PdfDictionary> descripteurs = new ArrayList<>();
        for (int numero = 1; numero < lecteur.getXrefSize(); numero++) {
            PdfObject objet = lecteur.getPdfObject(numero);
            if (objet instanceof PdfDictionary dictionnaire
                    && PdfName.FONTDESCRIPTOR.equals(dictionnaire.getAsName(PdfName.TYPE))) {
                descripteurs.add(dictionnaire);
            }
        }
        assertThat(descripteurs).isNotEmpty().allSatisfy(descripteur -> {
            assertThat(descripteur.get(PdfName.FONTFILE2)).as("programme de police incorporé").isNotNull();
            assertThat(descripteur.getAsName(PdfName.FONTNAME).toString()).isEqualTo("/LiberationSans");
        });
    }

    @Test
    @DisplayName("l'identification s'arrête à la seconde, comme le format de date du PDF")
    void aLaSeconde() {
        assertThat(new DocumentPdfA.Identification("t", "a", LE).produitLe().getNano()).isZero();
    }

    @Test
    @DisplayName("une police introuvable est une panne, non un document sans police incorporée")
    void policeAbsente() {
        assertThatThrownBy(() -> DocumentPdfA.police("police/absente.ttf")).isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining("police/absente.ttf");
    }
}
