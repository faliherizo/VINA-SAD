package ca.vinaitsolution.telesoin.infrastructure.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfDate;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfObject;
import com.lowagie.text.pdf.PdfString;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.GregorianCalendar;

/**
 * Document PDF/A-2b (ISO 19005-2:2011, niveau B) produit par OpenPDF — critère 3.8, ADR-0099.
 *
 * <p>Le niveau B (« basique ») garantit la reproduction visuelle fidèle et durable : tout ce qui sert à rendre une
 * page est dans le fichier. Quatre conditions, chacune tenue ici et vérifiée par veraPDF dans les essais :
 *
 * <ul>
 *   <li><strong>police incorporée en entier</strong> : Liberation Sans (licence SIL Open Font License 1.1), livrée
 *       avec OpenPDF. Le sous-ensemble ne convient pas : OpenPDF lui joint un {@code CIDSet} qui ne recense que les
 *       glyphes employés, alors que la règle 6.2.11.4.2 de PDF/A-2 exige qu'il les recense tous;</li>
 *   <li><strong>intention de sortie sRGB</strong> : le profil ICC sRGB IEC 61966-2.1 que fournit la JVM, déclaré
 *       comme {@code OutputIntent} {@code GTS_PDFA1} — il rend les couleurs indépendantes du périphérique;</li>
 *   <li><strong>métadonnées XMP</strong> qui déclarent la partie 2 et le niveau B ({@code pdfaid}) et reprennent à
 *       l'identique le titre, l'auteur, l'outil, le producteur et les dates du dictionnaire d'information;</li>
 *   <li><strong>contraintes de la norme imposées à l'écriture</strong> : le mode de conformité PDF/A d'OpenPDF
 *       refuse ce que la norme interdit (transparence, police non incorporée, chiffrement).</li>
 * </ul>
 *
 * <p>Les dates sont celles du fait consigné (l'export), non de l'horloge du serveur : le même dossier exporté au
 * même instant rend les mêmes métadonnées.
 */
public final class DocumentPdfA {

    /** Le profil tenu, tel que le manifeste et le document le disent. */
    public static final String PROFIL = "PDF/A-2b (ISO 19005-2:2011, niveau B)";

    static final String POLICE = "font-fallback/LiberationSans-Regular.ttf";
    static final String OUTIL = "VINA TÉLÉSOIN";

    private static final DateTimeFormatter DATE_XMP = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private DocumentPdfA() {
    }

    /**
     * Ce qui identifie le document, au dictionnaire d'information comme aux métadonnées XMP.
     *
     * @param produitLe l'instant du fait consigné, à la seconde (le format de date du PDF n'en dit pas plus)
     */
    public record Identification(String titre, String auteur, ZonedDateTime produitLe) {

        public Identification {
            produitLe = produitLe.truncatedTo(ChronoUnit.SECONDS);
        }
    }

    /**
     * Rattache au document un rédacteur PDF/A-2b et l'ouvre : titre, auteur, outil, producteur, dates, métadonnées
     * XMP et intention de sortie sRGB sont posés; il ne reste qu'à ajouter le contenu, puis à fermer le document.
     *
     * @throws IOException si le profil sRGB ne peut être écrit dans la destination : l'appelant, qui tient la
     *                     destination, en fait sa panne d'écriture
     */
    public static PdfWriter ouvrir(Document document, OutputStream destination, Identification identification)
            throws IOException {
        PdfWriter redacteur = PdfWriter.getInstance(document, destination);
        redacteur.setPDFXConformance(PdfWriter.PDFA1B);
        document.addTitle(identification.titre());
        document.addAuthor(identification.auteur());
        document.addCreator(OUTIL);
        redacteur.setXmpMetadata(xmp(identification).getBytes(StandardCharsets.UTF_8));
        document.open();
        PdfDate date = new PdfDate(GregorianCalendar.from(identification.produitLe()));
        redacteur.getInfo().put(PdfName.CREATIONDATE, date);
        redacteur.getInfo().put(PdfName.MODDATE, date);
        redacteur.getInfo().put(PdfName.PRODUCER, new PdfString(OUTIL, PdfObject.TEXT_UNICODE));
        redacteur.setOutputIntents("Custom", "", "http://www.color.org", "sRGB IEC61966-2.1",
                ICC_Profile.getInstance(ColorSpace.CS_sRGB));
        return redacteur;
    }

    /** La police du document, incorporée en entier (voir la règle 6.2.11.4.2 ci-dessus). */
    public static BaseFont police() {
        return police(POLICE);
    }

    /* Visible des essais : le rattrapage d'une police introuvable y devient atteignable. */
    static BaseFont police(String chemin) {
        try {
            BaseFont police = BaseFont.createFont(chemin, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            police.setSubset(false);
            return police;
        } catch (IOException absente) {
            throw new UncheckedIOException("Police du document PDF/A introuvable : " + chemin, absente);
        }
    }

    static String xmp(Identification identification) {
        String date = DATE_XMP.format(identification.produitLe());
        return "<?xpacket begin=\"﻿\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>"
                + "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">"
                + "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"
                + "<rdf:Description rdf:about=\"\" xmlns:pdfaid=\"http://www.aiim.org/pdfa/ns/id/\""
                + " xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\""
                + " xmlns:pdf=\"http://ns.adobe.com/pdf/1.3/\">"
                + "<pdfaid:part>2</pdfaid:part><pdfaid:conformance>B</pdfaid:conformance>"
                + "<dc:format>application/pdf</dc:format>"
                + "<dc:title><rdf:Alt><rdf:li xml:lang=\"x-default\">" + xml(identification.titre())
                + "</rdf:li></rdf:Alt></dc:title>"
                + "<dc:creator><rdf:Seq><rdf:li>" + xml(identification.auteur()) + "</rdf:li></rdf:Seq></dc:creator>"
                + "<xmp:CreatorTool>" + OUTIL + "</xmp:CreatorTool>"
                + "<xmp:CreateDate>" + date + "</xmp:CreateDate><xmp:ModifyDate>" + date + "</xmp:ModifyDate>"
                + "<pdf:Producer>" + OUTIL + "</pdf:Producer>"
                + "</rdf:Description></rdf:RDF></x:xmpmeta><?xpacket end=\"w\"?>";
    }

    private static String xml(String texte) {
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
