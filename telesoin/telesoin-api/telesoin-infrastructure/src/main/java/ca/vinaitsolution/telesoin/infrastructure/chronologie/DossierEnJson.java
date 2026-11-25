package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.infrastructure.pdf.DocumentPdfA;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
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
    static final String FORMAT_D_ARCHIVAGE = "Non confirmé par l'établissement (question 3.8 : PDF/A, FHIR ou CDA). "
            + "Le document lisible est un " + DocumentPdfA.PROFIL + " : police incorporée, profil de couleur sRGB, "
            + "métadonnées XMP; le contenu structuré est un JSON propre à Télésoin, ni FHIR ni CDA.";
    static final String CONVENTIONS = "JSON UTF-8 sans BOM. Instants en ISO 8601, temps universel (UTC); dates "
            + "civiles en AAAA-MM-JJ. Valeur absente = null. Éléments et modifications du plus ancien au plus récent.";
    static final List<String> LIMITES = List.of(
            "Chaque rubrique est lue par la source de la chronologie du dossier (ADR-0042), sous sa propre permission "
                    + "et sa portée d'équipe : l'export ne contient jamais plus que ce que la personne peut lire.",
            "Notes et fiches de formulaire lues entières : les plafonds de lecture de la chronologie (ADR-0042) ne "
                    + "s'appliquent pas à l'export (ADR-0113). Les sources du dossier de santé gardent leur limite "
                    + "propre (60 mesures, 30 alertes, 30 consultations, 10 synthèses les plus récentes).");

    private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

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

    record Fichier(String nom, long octets, String sha256) {
    }

    record Incluse(String code, String libelle, String fichier, int elements, int modifications) {
    }

    record Exclue(String code, String libelle, String raison, String motif) {
    }

    /** L'origine de l'archive : quoi, de qui, où, quand, par qui. */
    record Origine(Usager usager, String etablissement, String produitLe, String fuseau, String produitPar) {
    }

    record Manifeste(String format, Origine origine, String formatDArchivage, String algorithmeDEmpreinte,
                     String conventions, List<Fichier> fichiers, List<Incluse> rubriquesIncluses,
                     List<Exclue> rubriquesExclues, List<String> limites) {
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

    static byte[] manifeste(DossierExporte dossier, List<Fichier> fichiers) {
        DossierExporte.EnTete entete = dossier.entete();
        DossierExporte.UsagerExporte usager = entete.usager();
        Origine origine = new Origine(new Usager(usager.identifiant().valeur().toString(), usager.nom(),
                usager.prenom(), usager.dateDeNaissance().toString()), entete.etablissement().code(),
                entete.produitLe().toOffsetDateTime().toString(), entete.produitLe().getZone().getId(), entete.auteur());
        return json(new Manifeste(FORMAT_MANIFESTE, origine, FORMAT_D_ARCHIVAGE, "SHA-256", CONVENTIONS,
                List.copyOf(fichiers), dossier.incluses().stream().map(DossierEnJson::incluse).toList(),
                dossier.exclues().stream().map(DossierEnJson::exclue).toList(), LIMITES));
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
        } catch (JsonProcessingException echec) {
            throw new IllegalStateException("Contenu structuré du dossier impossible à écrire.", echec);
        }
    }
}
