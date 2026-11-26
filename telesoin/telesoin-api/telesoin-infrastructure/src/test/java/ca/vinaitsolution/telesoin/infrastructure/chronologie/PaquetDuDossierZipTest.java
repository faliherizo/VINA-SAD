package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 3.8 (ADR-0054) — l'archive de l'export d'un dossier : un document lisible, un JSON par rubrique
 * incluse, un manifeste dont chaque empreinte se recalcule sur le fichier reçu.
 */
@DisplayName("Archive de l'export d'un dossier (critère 3.8)")
class PaquetDuDossierZipTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant LE = Instant.parse("2026-11-05T14:00:00Z");
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(4, 19));

    private static DossierExporte.Assemblage assemblage() {
        return DossierExporte.assembler(new DossierExporte.EnTete(
                new DossierExporte.UsagerExporte(RITA, "Tremblay", "Rita", LocalDate.of(1941, 3, 2)),
                new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
                ZonedDateTime.of(2026, 11, 20, 9, 30, 0, 0, TORONTO)));
    }

    /* Partagé avec l'essai veraPDF (ADR-0099) : le même dossier, toutes ses formes de contenu. */
    static DossierExporte peuple() {
        ElementDeChronologie note = new ElementDeChronologie(
                new ElementDeChronologie.Reference("n-1", RubriqueDuDossier.NOTE_D_INTERVENTION),
                new ElementDeChronologie.Contenu("Visite à domicile", "Pansement refait, plaie propre."),
                new ElementDeChronologie.Imputation("inf.essai", Optional.of(new IdentifiantEquipe(new UUID(7, 1))),
                        LE, LE.plusSeconds(3600)),
                new ElementDeChronologie.Annotations(Set.of(Signalement.TARDIVE),
                        List.of(new ComplementDElement("Addenda", "Famille avisée.", "inf.essai", LE.plusSeconds(7200))),
                        Optional.of("n-0")));
        ElementDeChronologie mesure = ElementDeChronologie.de(
                new ElementDeChronologie.Reference("m-1", RubriqueDuDossier.MESURE),
                new ElementDeChronologie.Contenu("Saturation 94 %", null),
                new ElementDeChronologie.Imputation(null, Optional.empty(), LE, LE));
        ModificationDuDossier fiche = new ModificationDuDossier(
                new ElementDeChronologie.Reference("2", RubriqueDuDossier.FICHE_USAGER),
                new ModificationDuDossier.Description("Fiche de l'usager — version 2",
                        List.of("Téléphone : 418 555-0101 → 418 555-0199")), "agent.inscription", LE);
        return assemblage()
                .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), List.of(note))
                .chronologieLue(Set.of(RubriqueDuDossier.MESURE, RubriqueDuDossier.ALLERGIE), List.of(mesure))
                .historiqueLu(Set.of(RubriqueDuDossier.FICHE_USAGER), List.of(fiche))
                .exclure(Set.of(RubriqueDuDossier.FICHE_DE_FORMULAIRE), RaisonDExclusion.DROIT_MANQUANT)
                .dossier();
    }

    static Map<String, byte[]> lire(byte[] archive) throws IOException {
        Map<String, byte[]> fichiers = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                fichiers.put(entree.getName(), zip.readAllBytes());
            }
        }
        return fichiers;
    }

    private static String texteDuPdf(byte[] octets) throws IOException {
        PdfReader lecteur = new PdfReader(octets);
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(new PdfTextExtractor(lecteur).getTextFromPage(page)).append('\n');
        }
        return texte.toString();
    }

    @Test
    @DisplayName("ADR-0113 : le manifeste est scellé pour l'établissement du dossier; le sceau le suit, hors manifeste")
    void scelle() throws IOException {
        java.util.List<String> scelles = new java.util.ArrayList<>();
        PaquetDuDossier paquet = new PaquetDuDossierZip((etablissement, manifeste) -> {
            scelles.add(etablissement.code());
            return java.util.Optional.of(new ca.vinaitsolution.telesoin.domain.signature.SceauElectronique("vinasign",
                    ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu.de(new String(manifeste,
                            java.nio.charset.StandardCharsets.UTF_8)), java.util.Optional.of("MIIB"), true,
                    java.time.Instant.parse("2026-11-20T14:30:00Z")));
        }).produire(peuple());
        Map<String, byte[]> fichiers = lire(paquet.octets());
        assertThat(scelles).containsExactly("SQ-CN");
        assertThat(fichiers.keySet()).endsWith("manifeste.json", "manifeste.sceau.json", "manifeste.p7s");
        assertThat(JSON.readTree(fichiers.get("manifeste.sceau.json")).get("empreinte").asText())
                .isEqualTo(PaquetDuDossierZip.sha256(fichiers.get("manifeste.json")));
        assertThat(JSON.readTree(fichiers.get("manifeste.json")).get("fichiers")).hasSize(5);
    }

    @Test
    @DisplayName("document, rubriques et manifeste; chaque empreinte se recalcule sur le fichier reçu")
    void archive() throws IOException {
        PaquetDuDossier paquet = new PaquetDuDossierZip().produire(peuple());

        assertThat(paquet.nomDeFichier()).isEqualTo("dossier-" + RITA.valeur() + "-2026-11-20.zip");
        assertThat(paquet.empreinte()).isEqualTo(PaquetDuDossierZip.sha256(paquet.octets()));
        Map<String, byte[]> fichiers = lire(paquet.octets());
        assertThat(fichiers.keySet()).containsExactly("dossier.pdf", "rubriques/note_d_intervention.json",
                "rubriques/allergie.json", "rubriques/mesure.json", "rubriques/fiche_usager.json", "manifeste.json");

        JsonNode manifeste = JSON.readTree(fichiers.get("manifeste.json"));
        assertThat(manifeste.get("format").asText()).isEqualTo("telesoin-dossier-usager/manifeste/1");
        assertThat(manifeste.get("origine").get("etablissement").asText()).isEqualTo("SQ-CN");
        assertThat(manifeste.get("origine").get("produitPar").asText()).isEqualTo("pilote.essai");
        assertThat(manifeste.get("origine").get("produitLe").asText()).isEqualTo("2026-11-20T09:30-05:00");
        assertThat(manifeste.get("origine").get("fuseau").asText()).isEqualTo("America/Toronto");
        assertThat(manifeste.get("origine").get("usager").get("nom").asText()).isEqualTo("Tremblay");
        assertThat(manifeste.get("formatDArchivage").asText()).contains("Non confirmé",
                "PDF/A-2b (ISO 19005-2:2011", "sRGB", "XMP", "ni FHIR ni CDA");
        assertThat(manifeste.get("fichiers")).hasSize(5);
        for (JsonNode fichier : manifeste.get("fichiers")) {
            byte[] contenu = fichiers.get(fichier.get("nom").asText());
            assertThat(fichier.get("sha256").asText()).as(fichier.get("nom").asText())
                    .isEqualTo(PaquetDuDossierZip.sha256(contenu));
            assertThat(fichier.get("octets").asLong()).isEqualTo(contenu.length);
        }
        assertThat(manifeste.get("rubriquesIncluses").findValuesAsText("code")).containsExactly(
                "NOTE_D_INTERVENTION", "ALLERGIE", "MESURE", "FICHE_USAGER");
        assertThat(manifeste.get("rubriquesExclues").findValuesAsText("code"))
                .containsExactly("FICHE_DE_FORMULAIRE", "PIECES_JOINTES");
        assertThat(manifeste.get("rubriquesExclues").get(0).get("raison").asText()).isEqualTo("DROIT_MANQUANT");
        assertThat(manifeste.get("rubriquesExclues").get(1).get("motif").asText()).contains("ne tient pas");
        assertThat(manifeste.get("limites")).hasSize(2);

        JsonNode note = JSON.readTree(fichiers.get("rubriques/note_d_intervention.json"));
        assertThat(note.get("usager").asText()).isEqualTo(RITA.valeur().toString());
        JsonNode element = note.get("elements").get(0);
        assertThat(element.get("effetA").asText()).isEqualTo("2026-11-05T14:00:00Z");
        assertThat(element.get("equipe").asText()).isEqualTo(new UUID(7, 1).toString());
        assertThat(element.get("signalements").get(0).asText()).isEqualTo("Note tardive");
        assertThat(element.get("complements").get(0).get("texte").asText()).isEqualTo("Famille avisée.");
        assertThat(element.get("lieA").asText()).isEqualTo("n-0");
        JsonNode mesure = JSON.readTree(fichiers.get("rubriques/mesure.json")).get("elements").get(0);
        assertThat(mesure.get("auteur").isNull()).isTrue();
        assertThat(mesure.get("equipe").isNull()).isTrue();
        assertThat(mesure.get("lieA").isNull()).isTrue();
        JsonNode modification = JSON.readTree(fichiers.get("rubriques/fiche_usager.json")).get("modifications").get(0);
        assertThat(modification.get("changements").get(0).asText()).isEqualTo("Téléphone : 418 555-0101 → 418 555-0199");
    }

    @Test
    @DisplayName("le document lisible dit l'en-tête, chaque rubrique, les exclusions et le format, aux heures de l'établissement")
    void documentLisible() throws IOException {
        byte[] pdf = lire(new PaquetDuDossierZip().produire(peuple()).octets()).get("dossier.pdf");

        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        String texte = texteDuPdf(pdf);
        assertThat(texte).contains("Dossier de l'usager", "Rita Tremblay", "SQ-CN", "pilote.essai",
                "Note d'intervention", "Visite à domicile", "Pansement refait", "Note tardive", "Famille avisée.",
                "le système", "Aucun élément au dossier.", "Historique des modifications", "418 555-0199",
                "Rubriques exclues", "Fiche de formulaire", "Pièces jointes", "Format de l'archive", "PDF/A-2b");
        // 14 h UTC le 5 novembre : 9 h à Toronto.
        assertThat(texte).contains("5 novembre 2026 à 09 h 00");
    }

    @Test
    @DisplayName("un dossier sans rubrique lisible reste une archive : document, manifeste, exclusions dites")
    void dossierVide() throws IOException {
        DossierExporte vide = assemblage().exclure(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION),
                RaisonDExclusion.MODULE_INACTIF).dossier();
        Map<String, byte[]> fichiers = lire(new PaquetDuDossierZip().produire(vide).octets());

        assertThat(fichiers.keySet()).containsExactly("dossier.pdf", "manifeste.json");
        assertThat(texteDuPdf(fichiers.get("dossier.pdf"))).contains("Rubriques incluses : aucune.",
                "n'est pas offert");
    }

    @Test
    @DisplayName("écrite sans fournisseur de sceau, l'archive s'arrête au manifeste : ni sceau ni signature")
    void sansSceau() throws IOException {
        java.io.ByteArrayOutputStream destination = new java.io.ByteArrayOutputStream();

        PaquetDuDossierZip.ecrire(peuple(), destination);

        Map<String, byte[]> fichiers = lire(destination.toByteArray());
        assertThat(fichiers.keySet()).startsWith("dossier.pdf").endsWith("manifeste.json")
                .doesNotContain("manifeste.sceau.json", "manifeste.p7s");
        assertThat(new PaquetDuDossierZip().format())
                .isEqualTo(ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte.ARCHIVE);
    }

    @Test
    @DisplayName("une écriture qui échoue ou un algorithme absent sont des pannes, non des archives tronquées")
    void pannes() {
        OutputStream enPanne = new OutputStream() {
            @Override
            public void write(int octet) throws IOException {
                throw new IOException("disque plein");
            }
        };
        DossierExporte dossier = peuple();
        assertThatThrownBy(() -> PaquetDuDossierZip.ecrire(dossier, enPanne)).isInstanceOf(UncheckedIOException.class);
        assertThatThrownBy(() -> PaquetDuDossierZip.condensat("SHA-999")).isInstanceOf(IllegalStateException.class);
        Object circulaire = new Object() {
            @SuppressWarnings("unused")
            public Object getSoiMeme() {
                return this;
            }
        };
        assertThatThrownBy(() -> DossierEnJson.json(circulaire)).isInstanceOf(IllegalStateException.class);
    }
}
