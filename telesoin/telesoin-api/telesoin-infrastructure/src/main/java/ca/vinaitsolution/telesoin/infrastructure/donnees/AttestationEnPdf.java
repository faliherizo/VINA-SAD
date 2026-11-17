package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.AttestationDeDestruction;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;

/**
 * Met en page l'attestation (ou le compte rendu) de destruction en PDF, telle que le domaine l'a
 * rédigée : aucun mot n'est ajouté ici, pour que le document téléchargé dise exactement ce que dit
 * le journal d'effacement.
 */
public final class AttestationEnPdf {

    private static final Font TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
    private static final Font RUBRIQUE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    private static final Font TEXTE = FontFactory.getFont(FontFactory.HELVETICA, 8);

    private AttestationEnPdf() {
    }

    public static byte[] rendre(AttestationDeDestruction attestation) {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        Document document = new Document(PageSize.LETTER, 48, 48, 48, 48);
        PdfWriter.getInstance(document, octets);
        document.open();
        document.addTitle(attestation.titre());
        document.add(new Paragraph(attestation.titre(), TITRE));
        for (AttestationDeDestruction.Rubrique rubrique : attestation.rubriques()) {
            Paragraph intitule = new Paragraph(rubrique.titre(), RUBRIQUE);
            intitule.setSpacingBefore(10);
            document.add(intitule);
            rubrique.lignes().forEach(ligne -> document.add(new Paragraph(ligne, TEXTE)));
        }
        document.close();
        return octets.toByteArray();
    }
}
