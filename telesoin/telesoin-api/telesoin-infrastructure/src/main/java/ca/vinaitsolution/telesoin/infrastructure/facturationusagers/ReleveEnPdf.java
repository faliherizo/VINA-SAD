package ca.vinaitsolution.telesoin.infrastructure.facturationusagers;

import ca.vinaitsolution.telesoin.application.facturationusagers.DocumentExporte;
import ca.vinaitsolution.telesoin.application.facturationusagers.FormatDExport;
import ca.vinaitsolution.telesoin.application.facturationusagers.RedactionDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.ReleveARediger;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDAvoir;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuType;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.infrastructure.pdf.DocumentPdfA;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Le relevé en PDF/A-2b (US-630, ADR-0250), écrit par {@link DocumentPdfA} comme les autres documents de la
 * plateforme : un document qui s'archive avec la facture. Mêmes rubriques que le CSV.
 */
public final class ReleveEnPdf implements RedactionDuReleve {

    static final String TYPE_DE_CONTENU = "application/pdf";

    private final TraductionDesLibelles traduction;
    private final Clock horloge;

    public ReleveEnPdf(TraductionDesLibelles traduction, Clock horloge) {
        this.traduction = traduction;
        this.horloge = horloge;
    }

    @Override
    public FormatDExport format() {
        return FormatDExport.PDF;
    }

    @Override
    public DocumentExporte rediger(ReleveARediger releve) {
        return new DocumentExporte(new Redaction(releve).rendre(), TYPE_DE_CONTENU, releve.nomDeBase() + ".pdf");
    }

    /** Une rédaction : le relevé, ses rubriques dans la langue voulue, et le document en cours d'écriture. */
    private final class Redaction {

        private final ReleveARediger releve;
        private final RubriquesDuReleve rubriques;
        private final Document document = new Document(PageSize.LETTER, 54, 54, 54, 54);
        private final Font titre;
        private final Font intertitre;
        private final Font texte;

        Redaction(ReleveARediger releve) {
            this.releve = releve;
            this.rubriques = new RubriquesDuReleve(traduction, releve.langue());
            BaseFont police = DocumentPdfA.police();
            this.titre = new Font(police, 16);
            this.intertitre = new Font(police, 12, Font.BOLD);
            this.texte = new Font(police, 10.5f);
        }

        byte[] rendre() {
            ByteArrayOutputStream octets = new ByteArrayOutputStream();
            try {
                DocumentPdfA.ouvrir(document, octets, new DocumentPdfA.Identification(rubriques.libelle("titre"),
                        rubriques.libelle("auteur"), ZonedDateTime.now(horloge)));
            } catch (IOException erreur) {
                throw new UncheckedIOException("Le relevé n'a pu être écrit en PDF.", erreur);
            }
            ajouter(rubriques.libelle("titre"), titre, 0);
            section("section.releve", rubriques.entete(releve.releve()));
            section("section.effectifs", rubriques.effectifs(releve.releve().totaux().effectifs()));
            type(releve.releve().totaux().courtTerme());
            type(releve.releve().totaux().longTerme());
            section("section.montants", rubriques.montants(releve.releve()));
            avoirs(releve.releve().avoirs());
            section("section.cloture", rubriques.cloture(releve.releve()));
            detail(releve.lignes());
            ajouter(rubriques.mention(releve), texte, 18);
            document.close();
            return octets.toByteArray();
        }

        private void type(VueDuType type) {
            ajouter(rubriques.libelle("type." + type.type()), intertitre, 14);
            rubriques.type(type).forEach(this::rubrique);
        }

        private void avoirs(List<VueDAvoir> avoirs) {
            if (!avoirs.isEmpty()) {
                ajouter(rubriques.libelle("section.avoirs"), intertitre, 14);
                avoirs.forEach(avoir -> rubrique(rubriques.avoir(avoir)));
            }
        }

        private void detail(List<VueDeLigne> lignes) {
            if (lignes.isEmpty()) {
                return;
            }
            ajouter(rubriques.libelle("section.detail"), intertitre, 14);
            for (VueDeLigne ligne : lignes) {
                String bascule = ligne.basculeEnLongTerme() ? " (" + rubriques.libelle("bascule") + ")" : "";
                ajouter(ligne.pseudonyme() + " — " + rubriques.libelle("type." + ligne.type()) + bascule, texte, 0);
            }
        }

        private void section(String cle, List<RubriquesDuReleve.Rubrique> contenu) {
            if (!contenu.isEmpty()) {
                ajouter(rubriques.libelle(cle), intertitre, 14);
                contenu.forEach(this::rubrique);
            }
        }

        private void rubrique(RubriquesDuReleve.Rubrique rubrique) {
            ajouter(rubrique.libelle() + " : " + rubrique.valeur(), texte, 0);
        }

        private void ajouter(String contenu, Font police, float espaceAvant) {
            Paragraph paragraphe = new Paragraph(contenu, police);
            paragraphe.setSpacingBefore(espaceAvant);
            document.add(paragraphe);
        }
    }
}
