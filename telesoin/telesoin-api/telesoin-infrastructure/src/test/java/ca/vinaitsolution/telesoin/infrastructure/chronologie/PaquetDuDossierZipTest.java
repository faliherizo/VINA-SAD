package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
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

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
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

    /** Une photo versée et un résumé retiré, avec leur contenu réel, compté à chaque lecture (ADR-0130). */
    static final String PHOTO_ETABLISSEMENT = "SQ-CN";
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};
    static final PieceDuDossier PHOTO = new PieceDuDossier(new UUID(9, 1),
            new PieceDuDossier.Description("Photo clinique", "Plaie au talon"),
            new PieceDuDossier.Fichier("plaie.png", "image/png", PNG.length, PaquetDuDossierZip.sha256(PNG)),
            new PieceDuDossier.Depot("inf.essai", LE, "SAIN"), Optional.empty());
    static final PieceDuDossier RETIREE = new PieceDuDossier(new UUID(9, 2),
            new PieceDuDossier.Description("Document clinique", "Résumé d'un autre usager"),
            new PieceDuDossier.Fichier("resume.pdf", "application/pdf", 9, "ef".repeat(32)),
            new PieceDuDossier.Depot("inf.essai", LE.plusSeconds(60), "NON_ANALYSE"),
            Optional.of(new PieceDuDossier.Retrait("inf.essai", LE.plusSeconds(120), "Mauvais usager")));

    static DossierExporte avecPieces(List<UUID> lues) {
        return assemblage()
                .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), List.of())
                .piecesLues(List.of(RETIREE, PHOTO), piece -> {
                    lues.add(piece.identifiant());
                    return PNG.clone();
                }).dossier();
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
        assertThat(JSON.readTree(fichiers.get("manifeste.sceau.json")).get("empreinte").asString())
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
        assertThat(manifeste.get("format").asString()).isEqualTo("telesoin-dossier-usager/manifeste/1");
        assertThat(manifeste.get("origine").get("etablissement").asString()).isEqualTo("SQ-CN");
        assertThat(manifeste.get("origine").get("produitPar").asString()).isEqualTo("pilote.essai");
        assertThat(manifeste.get("origine").get("produitLe").asString()).isEqualTo("2026-11-20T09:30-05:00");
        assertThat(manifeste.get("origine").get("fuseau").asString()).isEqualTo("America/Toronto");
        assertThat(manifeste.get("origine").get("usager").get("nom").asString()).isEqualTo("Tremblay");
        assertThat(manifeste.get("formatDArchivage").asString()).contains("Non confirmé",
                "PDF/A-2b (ISO 19005-2:2011", "sRGB", "XMP", "ni FHIR ni CDA");
        assertThat(manifeste.get("fichiers")).hasSize(5);
        for (JsonNode fichier : manifeste.get("fichiers")) {
            byte[] contenu = fichiers.get(fichier.get("nom").asString());
            assertThat(fichier.get("sha256").asString()).as(fichier.get("nom").asString())
                    .isEqualTo(PaquetDuDossierZip.sha256(contenu));
            assertThat(fichier.get("octets").asLong()).isEqualTo(contenu.length);
        }
        assertThat(manifeste.get("rubriquesIncluses").findValuesAsString("code")).containsExactly(
                "NOTE_D_INTERVENTION", "ALLERGIE", "MESURE", "FICHE_USAGER");
        assertThat(manifeste.get("rubriquesExclues").findValuesAsString("code"))
                .containsExactly("FICHE_DE_FORMULAIRE", "PIECES_JOINTES");
        assertThat(manifeste.get("rubriquesExclues").get(0).get("raison").asString()).isEqualTo("DROIT_MANQUANT");
        assertThat(manifeste.get("rubriquesExclues").get(1).get("motif").asString()).contains("ne tient pas");
        assertThat(manifeste.get("limites")).hasSize(3);
        assertThat(manifeste.get("limites").get(1).asString()).contains("page après page", "ne s'appliquent pas");

        JsonNode note = JSON.readTree(fichiers.get("rubriques/note_d_intervention.json"));
        assertThat(note.get("usager").asString()).isEqualTo(RITA.valeur().toString());
        JsonNode element = note.get("elements").get(0);
        assertThat(element.get("effetA").asString()).isEqualTo("2026-11-05T14:00:00Z");
        assertThat(element.get("equipe").asString()).isEqualTo(new UUID(7, 1).toString());
        assertThat(element.get("signalements").get(0).asString()).isEqualTo("Note tardive");
        assertThat(element.get("complements").get(0).get("texte").asString()).isEqualTo("Famille avisée.");
        assertThat(element.get("lieA").asString()).isEqualTo("n-0");
        JsonNode mesure = JSON.readTree(fichiers.get("rubriques/mesure.json")).get("elements").get(0);
        assertThat(mesure.get("auteur").isNull()).isTrue();
        assertThat(mesure.get("equipe").isNull()).isTrue();
        assertThat(mesure.get("lieA").isNull()).isTrue();
        JsonNode modification = JSON.readTree(fichiers.get("rubriques/fiche_usager.json")).get("modifications").get(0);
        assertThat(modification.get("changements").get(0).asString()).isEqualTo("Téléphone : 418 555-0101 → 418 555-0199");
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

    @Test
    @DisplayName("ADR-0130 : chaque pièce versée est dans l'archive, en clair, empreinte au manifeste; la retirée est décrite")
    void piecesJointes() throws IOException {
        List<UUID> lues = new java.util.ArrayList<>();
        PaquetDuDossier paquet = new PaquetDuDossierZip().produire(avecPieces(lues));

        Map<String, byte[]> fichiers = lire(paquet.octets());
        String chemin = "pieces-jointes/" + PHOTO.identifiant() + "-plaie.png";
        assertThat(fichiers.keySet()).containsExactly("dossier.pdf", "rubriques/note_d_intervention.json",
                "rubriques/pieces_jointes.json", chemin, "manifeste.json");
        assertThat(fichiers.get(chemin)).isEqualTo(PNG);
        assertThat(lues).as("une lecture, de la seule pièce versée").containsExactly(PHOTO.identifiant());

        JsonNode manifeste = JSON.readTree(fichiers.get("manifeste.json"));
        JsonNode photo = java.util.stream.StreamSupport.stream(manifeste.get("fichiers").spliterator(), false)
                .filter(fichier -> fichier.get("nom").asString().equals(chemin)).findFirst().orElseThrow();
        assertThat(photo.get("sha256").asString()).isEqualTo(PHOTO.fichier().empreinte());
        assertThat(photo.get("octets").asLong()).isEqualTo(PNG.length);
        assertThat(manifeste.get("rubriquesIncluses").findValuesAsString("code")).containsExactly(
                "NOTE_D_INTERVENTION", "PIECES_JOINTES");
        assertThat(manifeste.get("rubriquesIncluses").get(1).get("elements").asInt()).isEqualTo(2);
        assertThat(manifeste.get("rubriquesExclues")).isEmpty();

        JsonNode pieces = JSON.readTree(fichiers.get("rubriques/pieces_jointes.json"));
        assertThat(pieces.get("format").asString()).isEqualTo("telesoin-dossier-usager/pieces-jointes/1");
        assertThat(pieces.get("pieces")).hasSize(2);
        JsonNode versee = pieces.get("pieces").get(0);
        assertThat(versee.get("fichier").asString()).isEqualTo(chemin);
        assertThat(versee.get("categorie").asString()).isEqualTo("Photo clinique");
        assertThat(versee.get("analyseAntivirus").asString()).isEqualTo("SAIN");
        assertThat(versee.get("retiree").asBoolean()).isFalse();
        JsonNode retiree = pieces.get("pieces").get(1);
        assertThat(retiree.get("retiree").asBoolean()).isTrue();
        assertThat(retiree.get("motifDuRetrait").asString()).isEqualTo("Mauvais usager");
        assertThat(retiree.get("fichier").isNull()).as("le contenu d'une pièce retirée n'est pas livré").isTrue();

        assertThat(texteDuPdf(fichiers.get("dossier.pdf"))).contains("Pièces jointes", "Plaie au talon",
                "Photo clinique", chemin, "Résumé d'un autre usager", "Mauvais usager", "Son contenu n'est pas livré",
                PHOTO.fichier().empreinte());
    }

    @Test
    @DisplayName("ADR-0130 : sans pièce au dossier, la rubrique est dite vide; non tenue, elle est exclue")
    void piecesVidesOuNonTenues() throws IOException {
        DossierExporte vide = assemblage().piecesLues(List.of(), piece -> new byte[0]).dossier();
        Map<String, byte[]> fichiers = lire(new PaquetDuDossierZip().produire(vide).octets());
        assertThat(fichiers.keySet()).containsExactly("dossier.pdf", "rubriques/pieces_jointes.json",
                "manifeste.json");
        assertThat(texteDuPdf(fichiers.get("dossier.pdf"))).contains("Aucune pièce jointe au dossier.");
    }

    @Test
    @DisplayName("ADR-0130 : l'archive vit dans un fichier temporaire chiffré, effacé une fois libérée")
    void fichierTemporaire() throws IOException {
        java.util.Set<java.nio.file.Path> avant = temporaires();
        PaquetDuDossier paquet = new PaquetDuDossierZip().produire(avecPieces(new java.util.ArrayList<>()));
        byte[] clair = paquet.octets();
        assertThat(paquet.taille()).isEqualTo(clair.length);
        java.util.Set<java.nio.file.Path> nouveaux = temporaires();
        nouveaux.removeAll(avant);
        java.nio.file.Path temporaire = nouveaux.stream().findFirst().orElseThrow();
        byte[] surDisque = java.nio.file.Files.readAllBytes(temporaire);
        assertThat(surDisque).as("chiffré sur disque").isNotEqualTo(clair);
        assertThat(java.util.Arrays.copyOf(surDisque, 4)).isNotEqualTo(java.util.Arrays.copyOf(clair, 4));
        assertThat(new String(surDisque, java.nio.charset.StandardCharsets.ISO_8859_1))
                .doesNotContain("manifeste.json", "pieces-jointes/");
        paquet.liberer();
        assertThat(temporaire).doesNotExist();
    }

    private static java.util.Set<java.nio.file.Path> temporaires() throws IOException {
        try (java.util.stream.Stream<java.nio.file.Path> fichiers = java.nio.file.Files.list(
                java.nio.file.Path.of(System.getProperty("java.io.tmpdir")))) {
            return fichiers.filter(chemin -> chemin.getFileName().toString().startsWith("telesoin-dossier-"))
                    .collect(java.util.stream.Collectors.toCollection(java.util.HashSet::new));
        }
    }
}
