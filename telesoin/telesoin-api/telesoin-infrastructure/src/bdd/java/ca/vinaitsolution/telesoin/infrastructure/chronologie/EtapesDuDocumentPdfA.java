package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import com.lowagie.text.pdf.PdfArray;
import com.lowagie.text.pdf.PdfDictionary;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfObject;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfStream;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Étapes de « Document lisible du dossier en PDF/A-2b » (US-450, CE-01 à CE-05; ADR-0099).
 */
public class EtapesDuDocumentPdfA {

    private DossierExporte dossier;
    private PdfReader lecteur;
    private String xmp;

    @Etantdonné("un dossier exporté le {string} à {string} par {string}")
    public void dossier(String le, String fuseau, String auteur) {
        var produitLe = LocalDateTime.parse(le).atZone(ZoneId.of(fuseau));
        dossier = DossierExporte.assembler(new DossierExporte.EnTete(
                        new DossierExporte.UsagerExporte(new IdentifiantUsager(new UUID(4, 50)), "Tremblay", "Rita",
                                LocalDate.of(1941, 3, 2)),
                        new IdentifiantEtablissement("SQ-CN"), auteur, produitLe))
                .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), List.of(ElementDeChronologie.de(
                        new ElementDeChronologie.Reference("n-1", RubriqueDuDossier.NOTE_D_INTERVENTION),
                        new ElementDeChronologie.Contenu("Visite à domicile", "Pansement refait → plaie propre."),
                        new ElementDeChronologie.Imputation("inf.essai", Optional.empty(), produitLe.toInstant(),
                                produitLe.toInstant()))))
                .dossier();
    }

    @Quand("le document lisible de son archive est lu")
    public void lire() throws IOException {
        byte[] archive = new PaquetDuDossierZip().produire(dossier).octets();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                if (PaquetDuDossierZip.DOCUMENT.equals(entree.getName())) {
                    lecteur = new PdfReader(zip.readAllBytes());
                }
            }
        }
        xmp = new String(lecteur.getMetadata(), StandardCharsets.UTF_8);
    }

    @Alors("les métadonnées XMP déclarent la partie {string} et le niveau {string}")
    public void declaration(String partie, String niveau) {
        assertThat(xmp).contains("<pdfaid:part>" + partie + "</pdfaid:part>",
                "<pdfaid:conformance>" + niveau + "</pdfaid:conformance>");
    }

    @Alors("le dictionnaire d'information et le XMP disent le même titre, le même auteur {string} et le même producteur")
    public void concordance(String auteur) {
        String titre = lecteur.getInfo().get("Title");
        assertThat(titre).isEqualTo("Dossier de l'usager — Rita Tremblay");
        assertThat(lecteur.getInfo()).containsEntry("Author", auteur);
        assertThat(xmp).contains("<rdf:li xml:lang=\"x-default\">" + titre + "</rdf:li>",
                "<rdf:li>" + auteur + "</rdf:li>", "<pdf:Producer>" + lecteur.getInfo().get("Producer") + "</pdf:Producer>",
                "<xmp:CreatorTool>" + lecteur.getInfo().get("Creator") + "</xmp:CreatorTool>");
    }

    @Alors("la date de création est {string} dans le XMP et commence par {string} au dictionnaire")
    public void dates(String dateXmp, String dateInfo) {
        assertThat(xmp).contains("<xmp:CreateDate>" + dateXmp + "</xmp:CreateDate>",
                "<xmp:ModifyDate>" + dateXmp + "</xmp:ModifyDate>");
        assertThat(lecteur.getInfo().get("CreationDate")).startsWith(dateInfo);
        assertThat(lecteur.getInfo().get("ModDate")).startsWith(dateInfo);
    }

    @Alors("l'unique intention de sortie est {string} de profil {string}")
    public void intention(String sorte, String profil) {
        PdfArray intentions = lecteur.getCatalog().getAsArray(PdfName.OUTPUTINTENTS);
        assertThat(intentions.size()).isOne();
        PdfDictionary intention = intentions.getAsDict(0);
        assertThat(intention.getAsName(PdfName.S)).isEqualTo(new PdfName(sorte));
        assertThat(intention.getAsString(PdfName.INFO).toUnicodeString()).isEqualTo(profil);
        PdfStream icc = (PdfStream) PdfReader.getPdfObject(intention.get(PdfName.DESTOUTPUTPROFILE));
        assertThat(icc.getAsNumber(PdfName.N).intValue()).isEqualTo(3);
    }

    @Alors("chaque police est incorporée en entier, sans préfixe de sous-ensemble")
    public void polices() {
        List<PdfDictionary> descripteurs = new ArrayList<>();
        for (int numero = 1; numero < lecteur.getXrefSize(); numero++) {
            PdfObject objet = lecteur.getPdfObject(numero);
            if (objet instanceof PdfDictionary dictionnaire
                    && PdfName.FONTDESCRIPTOR.equals(dictionnaire.getAsName(PdfName.TYPE))) {
                descripteurs.add(dictionnaire);
            }
        }
        assertThat(descripteurs).isNotEmpty().allSatisfy(descripteur -> {
            assertThat(descripteur.get(PdfName.FONTFILE2)).isNotNull();
            assertThat(descripteur.getAsName(PdfName.FONTNAME).toString()).doesNotContainPattern("^/[A-Z]{6}\\+");
        });
    }

    @Alors("le texte du document contient {string} et {string}")
    public void texte(String premier, String second) throws IOException {
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(new PdfTextExtractor(lecteur).getTextFromPage(page)).append('\n');
        }
        assertThat(texte.toString().replaceAll("\\s+", " ")).contains(premier, second);
    }
}
