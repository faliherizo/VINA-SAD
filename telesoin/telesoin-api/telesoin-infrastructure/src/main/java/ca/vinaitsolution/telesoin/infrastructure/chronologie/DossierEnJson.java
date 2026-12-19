package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.infrastructure.pdf.DocumentPdfA;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.SerializationFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Contenu structuré de l'export d'un dossier (critère 3.8, ADR-0054) : un fichier JSON par rubrique incluse,
 * et le manifeste.
 *
 * <p>Format propre à Télésoin, documenté par le manifeste lui-même — ni FHIR ni CDA : le format d'archivage
 * attendu par l'établissement reste une question ouverte (question 3.8). Les instants sont en ISO 8601, temps
 * universel; l'en-tête donne le fuseau de l'établissement, celui du document lisible.
 */
final class DossierEnJson {

    static final String FORMAT_RUBRIQUE = "telesoin-dossier-usager/rubrique/1";
    static final String FORMAT_MANIFESTE = "telesoin-dossier-usager/manifeste/1";
    static final String FORMAT_PIECES = "telesoin-dossier-usager/pieces-jointes/1";
    static final String FICHIER_DES_PIECES = "rubriques/pieces_jointes.json";
    static final String FORMAT_D_ARCHIVAGE = "Non confirmé par l'établissement (question 3.8 : PDF/A, FHIR ou CDA). "
            + "Le document lisible est un " + DocumentPdfA.PROFIL + " : police incorporée, profil de couleur sRGB, "
            + "métadonnées XMP; le contenu structuré est un JSON propre à Télésoin, ni FHIR ni CDA.";
    static final String CONVENTIONS = "JSON UTF-8 sans BOM. Instants en ISO 8601, temps universel (UTC); dates "
            + "civiles en AAAA-MM-JJ. Valeur absente = null. Éléments et modifications du plus ancien au plus récent.";
    static final List<String> LIMITES = List.of(
            "Chaque rubrique est lue par la source de la chronologie du dossier (ADR-0042), sous sa propre permission "
                    + "et sa portée d'équipe : l'export ne contient jamais plus que ce que la personne peut lire.",
            "Rubriques lues entières, page après page : les plafonds de lecture de la chronologie et du dossier de "
                    + "santé (60 mesures, 30 alertes, 30 consultations, 10 synthèses à l'écran) ne s'appliquent pas à "
                    + "l'export (ADR-0113, ADR-0130).",
            "Pièces jointes versées au dossier, sous le droit de les consulter : chaque contenu en clair sous "
                    + "pieces-jointes/, son empreinte SHA-256 revérifiée à la lecture et donnée au manifeste; une pièce "
                    + "retirée du dossier est décrite sans son contenu; les pièces déposées par un partenaire, en "
                    + "quarantaine ou refusées, n'appartiennent pas au dossier et n'y figurent pas (ADR-0089, ADR-0130).");

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().enable(SerializationFeature.INDENT_OUTPUT).build();

    record Complement(String nature, String texte, String auteur, String consigneA) {
    }

    record Element(String identifiant, String titre, String detail, String effetA, String consigneA, String auteur,
                   String equipe, List<String> signalements, List<Complement> complements, String lieA) {
    }

    record Modification(String identifiant, String objet, List<String> changements, String auteur,
                        String consigneeA) {
    }

    record Rubrique(String format, String code, String libelle, String usager, List<Element> elements,
                    List<Modification> modifications) {
    }

    record Usager(String identifiant, String nom, String prenom, String dateDeNaissance) {
    }

    /** Une pièce jointe : sa description, son dépôt, son retrait éventuel, et le fichier qui la porte s'il y en a un. */
    record Piece(String identifiant, String titre, String categorie, String nomDuFichier, String typeDuContenu,
                 long taille, String sha256, String deposeePar, String deposeeLe, String analyseAntivirus,
                 boolean retiree, String retireePar, String retireeLe, String motifDuRetrait, String fichier) {
    }

    record Pieces(String format, String usager, List<Piece> pieces) {
    }

    record Fichier(String nom, long octets, String sha256) {
    }

    record Incluse(String code, String libelle, String fichier, int elements, int modifications) {
    }

    record Exclue(String code, String libelle, String raison, String motif) {
    }

    /** L'origine de l'archive : quoi, de qui, où, quand, par qui. */
    record Origine(Usager usager, String etablissement, String produitLe, String fuseau, String produitPar) {
    }

    /**
     * La conservation d'un paquet d'archive (ADR-0138) : durée et lieu tels que les réglages de l'établissement les
     * fixaient à l'archivage. Absente ({@code null}) d'un export qui n'est pas une archive.
     *
     * @param dureeMois        {@code null} pour une archive permanente
     * @param conserverJusquAu AAAA-MM-JJ, {@code null} pour une archive permanente
     */
    record Conservation(Integer dureeMois, boolean permanente, String conserverJusquAu, String lieu,
                        String lieuEnClair, String destination, String enClair) {

        static Conservation de(MentionDArchivage mention) {
            return new Conservation(mention.dureeMois().orElse(null), mention.permanente(),
                    mention.conserverJusquAu().map(Object::toString).orElse(null), mention.lieu(),
                    mention.lieuEnClair(), mention.destination().orElse(null), mention.enClair());
        }
    }

    record Manifeste(String format, Origine origine, String formatDArchivage, String algorithmeDEmpreinte,
                     String conventions, List<Fichier> fichiers, List<Incluse> rubriquesIncluses,
                     List<Exclue> rubriquesExclues, List<String> limites, Conservation conservationDeLArchive) {
    }

    private DossierEnJson() {
    }

    /** Le fichier d'une rubrique dans l'archive : {@code rubriques/note_d_intervention.json}. */
    static String fichierDe(DossierExporte.RubriqueExportee rubrique) {
        return "rubriques/" + rubrique.rubrique().name().toLowerCase(Locale.ROOT) + ".json";
    }

    static byte[] rubrique(DossierExporte dossier, DossierExporte.RubriqueExportee rubrique) {
        return json(new Rubrique(FORMAT_RUBRIQUE, rubrique.rubrique().name(), rubrique.rubrique().libelle(),
                dossier.entete().usager().identifiant().valeur().toString(),
                rubrique.elements().stream().map(DossierEnJson::element).toList(),
                rubrique.modifications().stream().map(DossierEnJson::modification).toList()));
    }

    /** La description de chaque pièce jointe, de la plus ancienne à la plus récente, retirées comprises. */
    static byte[] pieces(DossierExporte dossier, DossierExporte.PiecesJointes joint) {
        List<Piece> pieces = joint.pieces().stream().map(piece -> piece(piece, joint.contenusJoints())).toList();
        return json(new Pieces(FORMAT_PIECES, dossier.entete().usager().identifiant().valeur().toString(), pieces));
    }

    private static Piece piece(PieceDuDossier piece, boolean contenusJoints) {
        PieceDuDossier.Fichier fichier = piece.fichier();
        return new Piece(piece.identifiant().toString(), piece.description().titre(), piece.description().categorie(),
                fichier.nom(), fichier.typeDuContenu(), fichier.taille(), fichier.empreinte(), piece.depot().par(),
                piece.depot().le().toString(), piece.depot().analyse(), piece.estRetiree(),
                piece.retrait().map(PieceDuDossier.Retrait::par).orElse(null),
                piece.retrait().map(retrait -> retrait.le().toString()).orElse(null),
                piece.retrait().map(PieceDuDossier.Retrait::motif).orElse(null),
                contenusJoints && piece.contenuExporte() ? piece.cheminDansLArchive() : null);
    }

    static byte[] manifeste(DossierExporte dossier, List<Fichier> fichiers) {
        DossierExporte.EnTete entete = dossier.entete();
        DossierExporte.UsagerExporte usager = entete.usager();
        Origine origine = new Origine(new Usager(usager.identifiant().valeur().toString(), usager.nom(),
                usager.prenom(), usager.dateDeNaissance().toString()), entete.etablissement().code(),
                entete.produitLe().toOffsetDateTime().toString(), entete.produitLe().getZone().getId(), entete.auteur());
        return json(new Manifeste(FORMAT_MANIFESTE, origine, FORMAT_D_ARCHIVAGE, "SHA-256", CONVENTIONS,
                List.copyOf(fichiers), incluses(dossier),
                dossier.exclues().stream().map(DossierEnJson::exclue).toList(), LIMITES,
                dossier.archivage().map(Conservation::de).orElse(null)));
    }

    private static Element element(ElementDeChronologie element) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        return new Element(element.reference().identifiant(), element.contenu().titre(), element.contenu().detail(),
                imputation.effetA().toString(), imputation.consigneA().toString(), imputation.auteur(),
                imputation.equipe().map(equipe -> equipe.valeur().toString()).orElse(null),
                element.annotations().signalements().stream().map(Signalement::libelle).toList(),
                element.annotations().complements().stream().map(DossierEnJson::complement).toList(),
                element.annotations().lieA().orElse(null));
    }

    private static Complement complement(ComplementDElement complement) {
        return new Complement(complement.nature(), complement.texte(), complement.auteur(),
                complement.consigneA().toString());
    }

    private static Modification modification(ModificationDuDossier modification) {
        return new Modification(modification.reference().identifiant(), modification.description().objet(),
                modification.description().changements(), modification.auteur(),
                modification.consigneeA().toString());
    }

    private static List<Incluse> incluses(DossierExporte dossier) {
        List<Incluse> incluses = new ArrayList<>(dossier.incluses().stream().map(DossierEnJson::incluse)
                .toList());
        dossier.piecesJointes().ifPresent(joint -> incluses.add(new Incluse(RubriqueExclue.CODE_PIECES_JOINTES,
                "Pièces jointes", FICHIER_DES_PIECES, joint.pieces().size(), 0)));
        return incluses;
    }

    private static Incluse incluse(DossierExporte.RubriqueExportee rubrique) {
        return new Incluse(rubrique.rubrique().name(), rubrique.rubrique().libelle(), fichierDe(rubrique),
                rubrique.elements().size(), rubrique.modifications().size());
    }

    private static Exclue exclue(RubriqueExclue rubrique) {
        return new Exclue(rubrique.code(), rubrique.libelle(), rubrique.raison().name(), rubrique.raison().libelle());
    }

    /* Visible des essais : le rattrapage imposé par Jackson y devient atteignable. */
    static byte[] json(Object contenu) {
        try {
            return JSON.writeValueAsBytes(contenu);
        } catch (JacksonException echec) {
            throw new IllegalStateException("Contenu structuré du dossier impossible à écrire.", echec);
        }
    }
}
