package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import ca.vinaitsolution.telesoin.infrastructure.pdf.DocumentPdfA;
import com.lowagie.text.pdf.BaseFont;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Document lisible de l'export d'un dossier (critère 3.8, ADR-0054) : l'en-tête, chaque rubrique incluse —
 * ses éléments puis son historique, du plus ancien au plus récent —, les rubriques exclues avec leur raison,
 * et le format d'archivage tel qu'il est, non tel qu'on le voudrait.
 *
 * <p><strong>PDF/A-2b</strong> (ADR-0099) : le document est écrit par {@link DocumentPdfA} — police Liberation
 * Sans incorporée en entier (les quatorze polices standard du PDF ne savent écrire que le jeu Windows-1252, et un
 * dossier contient des flèches et des guillemets qu'elles perdraient), intention de sortie sRGB, métadonnées XMP
 * concordantes. Sa conformité est vérifiée par veraPDF dans les essais; le format d'archivage attendu par
 * l'établissement, lui, reste à confirmer (question 3.8), et le document le dit.
 *
 * <p>Les dates sont dites au fuseau de l'établissement, comme ses écrans; le contenu structuré garde le
 * temps universel.
 */
final class DossierEnPdf {

    private static final DateTimeFormatter JOUR_ET_HEURE =
            DateTimeFormatter.ofPattern("d MMMM uuuu 'à' HH 'h' mm", Locale.CANADA_FRENCH);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.CANADA_FRENCH);

    private final Document document;
    private final ZoneId fuseau;
    private final Font titre;
    private final Font rubrique;
    private final Font intitule;
    private final Font texte;

    private DossierEnPdf(Document document, ZoneId fuseau, BaseFont police) {
        this.document = document;
        this.fuseau = fuseau;
        this.titre = new Font(police, 15);
        this.rubrique = new Font(police, 12, Font.UNDERLINE);
        this.intitule = new Font(police, 10);
        this.texte = new Font(police, 8.5f);
    }

    static byte[] rendre(DossierExporte dossier) throws IOException {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        Document document = new Document(PageSize.LETTER, 48, 48, 48, 48);
        DocumentPdfA.ouvrir(document, octets, new DocumentPdfA.Identification(
                "Dossier de l'usager — " + nom(dossier.entete().usager()), dossier.entete().auteur(),
                dossier.entete().produitLe()));
        DossierEnPdf redaction = new DossierEnPdf(document, dossier.entete().produitLe().getZone(),
                DocumentPdfA.police());
        redaction.entete(dossier);
        dossier.incluses().forEach(redaction::rubrique);
        dossier.piecesJointes().ifPresent(redaction::pieces);
        redaction.exclusions(dossier);
        redaction.format();
        document.close();
        return octets.toByteArray();
    }

    private void entete(DossierExporte dossier) {
        DossierExporte.EnTete entete = dossier.entete();
        DossierExporte.UsagerExporte usager = entete.usager();
        ajouter("Dossier de l'usager — " + nom(usager), titre, 0);
        ajouter("Né(e) le " + JOUR.format(usager.dateDeNaissance()) + " — identifiant au registre : "
                + usager.identifiant().valeur(), texte, 4);
        ajouter("Établissement : " + entete.etablissement().code(), texte, 0);
        ajouter("Exporté le " + JOUR_ET_HEURE.format(entete.produitLe()) + " (" + fuseau.getId() + ") par "
                + entete.auteur(), texte, 0);
        ajouter("Rubriques incluses : " + (dossier.incluses().isEmpty() ? "aucune"
                : dossier.incluses().stream().map(incluse -> incluse.rubrique().libelle())
                .collect(Collectors.joining(", "))) + ".", texte, 4);
    }

    private void rubrique(DossierExporte.RubriqueExportee incluse) {
        ajouter(incluse.rubrique().libelle(), rubrique, 14);
        if (incluse.elements().isEmpty() && incluse.modifications().isEmpty()) {
            ajouter("Aucun élément au dossier.", texte, 2);
            return;
        }
        incluse.elements().forEach(this::element);
        if (!incluse.modifications().isEmpty()) {
            ajouter("Historique des modifications", intitule, 8);
            incluse.modifications().forEach(this::modification);
        }
    }

    private void element(ElementDeChronologie element) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        ajouter(quand(imputation.effetA()) + " — " + element.contenu().titre(), intitule, 6);
        ajouter("Consigné le " + quand(imputation.consigneA()) + " par "
                + (imputation.auteur() == null ? "le système" : imputation.auteur()), texte, 0);
        if (element.contenu().detail() != null) {
            ajouter(element.contenu().detail(), texte, 0);
        }
        if (!element.annotations().signalements().isEmpty()) {
            ajouter("Signalements : " + element.annotations().signalements().stream().map(Signalement::libelle)
                    .collect(Collectors.joining(", ")), texte, 0);
        }
        element.annotations().complements().forEach(this::complement);
    }

    private void complement(ComplementDElement complement) {
        ajouter(complement.nature() + " (" + quand(complement.consigneA()) + ", " + complement.auteur() + ") : "
                + complement.texte(), texte, 0);
    }

    private void modification(ModificationDuDossier modification) {
        ajouter(quand(modification.consigneeA()) + " — " + modification.auteur() + " — "
                + modification.description().objet(), texte, 2);
        modification.description().changements().forEach(changement -> ajouter("• " + changement, texte, 0));
    }

    /** Les pièces jointes, décrites : leur contenu est à part dans l'archive, ou désigné (ADR-0130). */
    private void pieces(DossierExporte.PiecesJointes joint) {
        ajouter("Pièces jointes", rubrique, 14);
        if (joint.pieces().isEmpty()) {
            ajouter("Aucune pièce jointe au dossier.", texte, 2);
            return;
        }
        for (PieceDuDossier piece : joint.pieces()) {
            PieceDuDossier.Fichier fichier = piece.fichier();
            ajouter(quand(piece.depot().le()) + " — " + piece.description().titre() + " ("
                    + piece.description().categorie() + ")", intitule, 6);
            ajouter("Déposée par " + piece.depot().par() + " — " + fichier.nom() + ", " + fichier.typeDuContenu()
                    + ", " + fichier.taille() + " octets — antivirus : " + piece.depot().analyse(), texte, 0);
            ajouter("SHA-256 : " + fichier.empreinte(), texte, 0);
            if (piece.estRetiree()) {
                PieceDuDossier.Retrait retrait = piece.retrait().orElseThrow();
                ajouter("Retirée du dossier le " + quand(retrait.le()) + " par " + retrait.par() + " : "
                        + retrait.motif() + ". Son contenu n'est pas livré.", texte, 0);
            } else if (joint.contenusJoints()) {
                ajouter("Fichier de l'archive : " + piece.cheminDansLArchive(), texte, 0);
            }
        }
    }

    private void exclusions(DossierExporte dossier) {
        ajouter("Rubriques exclues de l'export", rubrique, 14);
        for (RubriqueExclue exclue : dossier.exclues()) {
            ajouter(exclue.libelle() + " — " + exclue.raison().libelle(), texte, 2);
        }
    }

    private void format() {
        ajouter("Format de l'archive", rubrique, 14);
        ajouter(DossierEnJson.FORMAT_D_ARCHIVAGE, texte, 2);
        DossierEnJson.LIMITES.forEach(limite -> ajouter(limite, texte, 2));
        ajouter("Le manifeste (manifeste.json) donne l'empreinte SHA-256 de chaque fichier de l'archive.", texte, 2);
    }

    private String quand(Instant instant) {
        return JOUR_ET_HEURE.format(instant.atZone(fuseau));
    }

    private static String nom(DossierExporte.UsagerExporte usager) {
        return usager.prenom() + " " + usager.nom();
    }

    private void ajouter(String contenu, Font police, float espaceAvant) {
        Paragraph paragraphe = new Paragraph(contenu, police);
        paragraphe.setSpacingBefore(espaceAvant);
        document.add(paragraphe);
    }
}
