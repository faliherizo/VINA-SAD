package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critères 3.8 et 22.2 (ADR-0088) — le dossier exporté en Bundle FHIR R4 de type {@code document} : chaque
 * ressource ne porte que ce que le dossier contient, les codes sont locaux, les renvois se résolvent, et le
 * Bundle tient les règles minimales de FHIR R4 ({@link ReglesMinimalesFhirR4}).
 */
@DisplayName("Dossier exporté en FHIR R4 (critères 3.8 et 22.2)")
class PaquetDuDossierFhirTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Instant LE = Instant.parse("2026-11-05T14:00:00Z");
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(4, 39));
    private static final String SYSTEME = "urn:telesoin:etablissement:SQ-CN";

    private static ElementDeChronologie element(String identifiant, RubriqueDuDossier rubrique, String titre,
                                                String detail, String auteur) {
        return ElementDeChronologie.de(new ElementDeChronologie.Reference(identifiant, rubrique),
                new ElementDeChronologie.Contenu(titre, detail),
                new ElementDeChronologie.Imputation(auteur, Optional.empty(), LE, LE.plusSeconds(3600)));
    }

    static DossierExporte peuple() {
        ElementDeChronologie note = element("n-1", RubriqueDuDossier.NOTE_D_INTERVENTION, "Visite <à domicile>",
                "Pansement refait & plaie propre.", "inf.essai")
                .signale(Signalement.TARDIVE)
                .complete(new ComplementDElement("Addenda", "Famille avisée.", "inf.essai", LE.plusSeconds(7200)))
                .complete(new ComplementDElement("Jalon", "Transmis.", null, LE.plusSeconds(9000)))
                .lie("n-0");
        ElementDeChronologie mesure = element("m-1", RubriqueDuDossier.MESURE, "Saturation", "94 %", null);
        ModificationDuDossier fiche = new ModificationDuDossier(
                new ElementDeChronologie.Reference("2", RubriqueDuDossier.FICHE_USAGER),
                new ModificationDuDossier.Description("Fiche de l'usager — version 2",
                        List.of("Téléphone : 418 555-0101 → 418 555-0199")), "agent.inscription", LE);
        ModificationDuDossier sansChangement = new ModificationDuDossier(
                new ElementDeChronologie.Reference("3", RubriqueDuDossier.FICHE_USAGER),
                new ModificationDuDossier.Description("Fiche de l'usager — version 3", List.of()), "agent", LE);
        return DossierExporte.assembler(new DossierExporte.EnTete(
                        new DossierExporte.UsagerExporte(RITA, "Tremblay", "Rita", LocalDate.of(1941, 3, 2)),
                        new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
                        ZonedDateTime.of(2026, 11, 20, 9, 30, 0, 0, ZoneId.of("America/Toronto"))))
                .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), List.of(note))
                .chronologieLue(Set.of(RubriqueDuDossier.PROBLEME_DE_SANTE, RubriqueDuDossier.ALLERGIE,
                        RubriqueDuDossier.MEDICATION, RubriqueDuDossier.MESURE), List.of(
                        element("p-1", RubriqueDuDossier.PROBLEME_DE_SANTE,
                                "Maladie pulmonaire obstructive chronique", "Actif", "inf.tremblay"),
                        element("a-1", RubriqueDuDossier.ALLERGIE, "Pénicilline",
                                "Potentiellement fatale — Confirmée", "inf.tremblay"),
                        element("r-1", RubriqueDuDossier.MEDICATION, "Début — Furosémide", "40 mg die", null),
                        mesure))
                .historiqueLu(Set.of(RubriqueDuDossier.FICHE_USAGER), List.of(fiche, sansChangement))
                .chronologieLue(Set.of(RubriqueDuDossier.CONSENTEMENT), List.of())
                .exclure(Set.of(RubriqueDuDossier.FICHE_DE_FORMULAIRE), RaisonDExclusion.DROIT_MANQUANT)
                .dossier();
    }

    private static JsonNode bundle() throws IOException {
        return JSON.readTree(new PaquetDuDossierFhir().produire(peuple()).octets());
    }

    private static JsonNode ressource(JsonNode bundle, String type) {
        return StreamSupport.stream(bundle.get("entry").spliterator(), false).map(entree -> entree.get("resource"))
                .filter(ressource -> ressource.get("resourceType").asString().equals(type)).findFirst().orElseThrow();
    }

    private static List<JsonNode> ressources(JsonNode bundle, String type) {
        return StreamSupport.stream(bundle.get("entry").spliterator(), false).map(entree -> entree.get("resource"))
                .filter(ressource -> ressource.get("resourceType").asString().equals(type)).toList();
    }

    private static JsonNode section(JsonNode bundle, String code) {
        return StreamSupport.stream(ressource(bundle, "Composition").get("section").spliterator(), false)
                .filter(section -> section.path("code").path("coding").path(0).path("code").asString().equals(code))
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("le Bundle tient les règles minimales de FHIR R4 : types, id, renvois résolus, cardinalités")
    void reglesMinimales() {
        PaquetDuDossier paquet = new PaquetDuDossierFhir().produire(peuple());

        assertThat(ReglesMinimalesFhirR4.violations(paquet.octets())).isEmpty();
        assertThat(paquet.empreinte()).isEqualTo(PaquetDuDossierZip.sha256(paquet.octets()));
        assertThat(paquet.nomDeFichier()).isEqualTo("dossier-" + RITA.valeur() + "-2026-11-20.fhir.json")
                .doesNotContain("Tremblay");
        assertThat(new PaquetDuDossierFhir().format()).isEqualTo(FormatDuDossierExporte.FHIR_R4);
    }

    @Test
    @DisplayName("Bundle document : Composition d'abord, identifiant urn:uuid, horodaté au fuseau de l'établissement")
    void document() throws IOException {
        JsonNode bundle = bundle();

        assertThat(bundle.get("type").asString()).isEqualTo("document");
        assertThat(bundle.get("timestamp").asString()).isEqualTo("2026-11-20T09:30:00-05:00");
        assertThat(bundle.get("identifier").get("system").asString()).isEqualTo(DossierEnFhir.RFC_3986);
        assertThat(bundle.get("identifier").get("value").asString()).startsWith("urn:uuid:")
                .endsWith(bundle.get("id").asString());
        JsonNode composition = bundle.get("entry").get(0).get("resource");
        assertThat(composition.get("resourceType").asString()).isEqualTo("Composition");
        assertThat(composition.get("status").asString()).isEqualTo("final");
        assertThat(composition.get("type").get("coding").get(0).get("system").asString())
                .isEqualTo(SYSTEME + ":type-de-document");
        assertThat(composition.get("author").get(0).get("display").asString()).isEqualTo("pilote.essai");
        assertThat(composition.get("subject").get("reference").asString()).isEqualTo("urn:uuid:" + RITA.valeur());
        assertThat(composition.get("custodian").get("reference").asString())
                .isEqualTo(bundle.get("entry").get(2).get("fullUrl").asString());
    }

    @Test
    @DisplayName("l'usager et l'établissement : identifiant au registre, nom, date de naissance, jamais de NAM")
    void patientEtOrganisation() throws IOException {
        JsonNode bundle = bundle();
        JsonNode patient = ressource(bundle, "Patient");

        assertThat(patient.get("id").asString()).isEqualTo(RITA.valeur().toString());
        assertThat(patient.get("identifier").get(0).get("system").asString()).isEqualTo(SYSTEME + ":usager");
        assertThat(patient.get("name").get(0).get("family").asString()).isEqualTo("Tremblay");
        assertThat(patient.get("name").get(0).get("given").get(0).asString()).isEqualTo("Rita");
        assertThat(patient.get("birthDate").asString()).isEqualTo("1941-03-02");
        assertThat(patient.get("identifier")).hasSize(1);
        assertThat(patient.toString()).doesNotContain("JHN");
        JsonNode organisation = ressource(bundle, "Organization");
        assertThat(organisation.get("identifier").get(0).get("system").asString())
                .isEqualTo(DossierEnFhir.REGISTRE_DES_ETABLISSEMENTS);
        assertThat(organisation.get("identifier").get(0).get("value").asString()).isEqualTo("SQ-CN");
    }

    @Test
    @DisplayName("santé : Condition, AllergyIntolerance, MedicationStatement en texte libre, sans code inventé")
    void sante() throws IOException {
        JsonNode bundle = bundle();

        JsonNode probleme = ressource(bundle, "Condition");
        assertThat(probleme.get("code").get("text").asString()).isEqualTo("Maladie pulmonaire obstructive chronique");
        assertThat(probleme.get("code").has("coding")).isFalse();
        assertThat(probleme.has("clinicalStatus")).isFalse();
        assertThat(probleme.get("onsetDateTime").asString()).isEqualTo("2026-11-05T14:00:00Z");
        assertThat(probleme.get("recordedDate").asString()).isEqualTo("2026-11-05T15:00:00Z");
        assertThat(probleme.get("recorder").get("display").asString()).isEqualTo("inf.tremblay");
        assertThat(probleme.get("note").get(0).get("text").asString()).isEqualTo("Actif");
        assertThat(probleme.get("identifier").get(0).get("system").asString())
                .isEqualTo(SYSTEME + ":element:probleme-de-sante");
        assertThat(probleme.get("identifier").get(0).get("value").asString()).isEqualTo("p-1");

        JsonNode allergie = ressource(bundle, "AllergyIntolerance");
        assertThat(allergie.get("code").get("text").asString()).isEqualTo("Pénicilline");
        assertThat(allergie.get("patient").get("reference").asString()).isEqualTo("urn:uuid:" + RITA.valeur());
        assertThat(allergie.has("onsetDateTime")).isFalse();
        assertThat(allergie.has("criticality")).isFalse();

        JsonNode medication = ressource(bundle, "MedicationStatement");
        assertThat(medication.get("status").asString()).isEqualTo("unknown");
        assertThat(medication.get("medicationCodeableConcept").get("text").asString()).isEqualTo("Début — Furosémide");
        assertThat(medication.has("informationSource")).isFalse();
        assertThat(medication.get("note").get(0).get("text").asString()).isEqualTo("40 mg die");
        assertThat(bundle.toString()).doesNotContain("snomed").doesNotContain("loinc");
    }

    @Test
    @DisplayName("toute autre rubrique : DocumentReference, texte complet en pièce, type local à l'établissement")
    void documents() throws IOException {
        JsonNode bundle = bundle();
        List<JsonNode> documents = ressources(bundle, "DocumentReference");

        assertThat(documents).hasSize(2);
        JsonNode note = documents.stream().filter(document -> document.get("type").get("coding").get(0).get("code")
                .asString().equals("NOTE_D_INTERVENTION")).findFirst().orElseThrow();
        assertThat(note.get("status").asString()).isEqualTo("current");
        assertThat(note.get("type").get("coding").get(0).get("system").asString())
                .isEqualTo(SYSTEME + ":rubrique-du-dossier");
        assertThat(note.get("author").get(0).get("display").asString()).isEqualTo("inf.essai");
        assertThat(note.get("context").get("period").get("start").asString()).isEqualTo("2026-11-05T14:00:00Z");
        JsonNode piece = note.get("content").get(0).get("attachment");
        assertThat(piece.get("contentType").asString()).isEqualTo("text/plain; charset=utf-8");
        assertThat(new String(Base64.getDecoder().decode(piece.get("data").asString()), StandardCharsets.UTF_8))
                .isEqualTo("""
                        Visite <à domicile>
                        Pansement refait & plaie propre.
                        Signalement : Note tardive
                        Addenda : Famille avisée. (inf.essai, 2026-11-05T16:00:00Z)
                        Jalon : Transmis. (2026-11-05T16:30:00Z)
                        Lié à l'élément n-0 de la même rubrique""");
        JsonNode mesure = documents.stream().filter(document -> document != note).findFirst().orElseThrow();
        assertThat(mesure.has("author")).isFalse();
    }

    @Test
    @DisplayName("sections : chaque rubrique incluse renvoie à ses ressources, l'historique en narratif échappé")
    void sectionsIncluses() throws IOException {
        JsonNode bundle = bundle();

        JsonNode notes = section(bundle, "NOTE_D_INTERVENTION");
        assertThat(notes.get("entry")).hasSize(1);
        assertThat(notes.get("text").get("div").asString()).contains("Visite &lt;à domicile&gt;")
                .doesNotContain("<à domicile>");
        JsonNode fiche = section(bundle, "FICHE_USAGER");
        assertThat(fiche.has("entry")).isFalse();
        assertThat(fiche.get("text").get("div").asString()).contains("Aucun élément au dossier.")
                .contains("agent.inscription — Fiche de l'usager — version 2 : Téléphone : 418 555-0101 → 418 555-0199")
                .contains("agent — Fiche de l'usager — version 3</li>");
        JsonNode consentements = section(bundle, "CONSENTEMENT");
        assertThat(consentements.get("text").get("div").asString()).contains("Aucun élément au dossier.")
                .doesNotContain("Historique");
    }

    @Test
    @DisplayName("sections : chaque rubrique exclue est dite avec sa raison, en code local; les limites aussi")
    void sectionsExclues() throws IOException {
        JsonNode bundle = bundle();

        JsonNode fiches = section(bundle, "FICHE_DE_FORMULAIRE");
        assertThat(fiches.has("entry")).isFalse();
        assertThat(fiches.get("emptyReason").get("coding").get(0).get("system").asString())
                .isEqualTo(SYSTEME + ":raison-d-exclusion");
        assertThat(fiches.get("emptyReason").get("coding").get(0).get("code").asString()).isEqualTo("DROIT_MANQUANT");
        assertThat(section(bundle, "PIECES_JOINTES").get("emptyReason").get("coding").get(0).get("code").asString())
                .isEqualTo("NON_TENUE");
        JsonNode sections = ressource(bundle, "Composition").get("section");
        JsonNode limites = sections.get(sections.size() - 1);
        assertThat(limites.get("title").asString()).isEqualTo("Limites de l'export");
        assertThat(limites.get("text").get("div").asString()).contains("non confirmé").contains("question 3.8");
    }

    @Test
    @DisplayName("le même dossier donne les mêmes octets; un élément garde son identifiant d'un export à l'autre")
    void deterministe() {
        PaquetDuDossier premier = new PaquetDuDossierFhir().produire(peuple());
        PaquetDuDossier second = new PaquetDuDossierFhir().produire(peuple());

        assertThat(second.octets()).isEqualTo(premier.octets());
        assertThat(second.empreinte()).isEqualTo(premier.empreinte());
    }

    @Test
    @DisplayName("échappement XHTML et écriture impossible : rattrapages")
    void rattrapages() {
        assertThat(DossierEnFhir.echapper("a < b & \"c\" > d")).isEqualTo("a &lt; b &amp; &quot;c&quot; &gt; d");
        Object vide = new Object();
        assertThatThrownBy(() -> DossierEnFhir.json(vide)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("ADR-0130 : chaque pièce versée est un DocumentReference qui porte son contenu, taille et SHA-1; la retirée, non")
    void piecesJointes() throws IOException {
        List<UUID> lues = new java.util.ArrayList<>();
        PaquetDuDossier paquet = new PaquetDuDossierFhir().produire(PaquetDuDossierZipTest.avecPieces(lues));
        byte[] octets = paquet.octets();
        paquet.liberer();
        JsonNode bundle = JSON.readTree(octets);

        assertThat(ReglesMinimalesFhirR4.violations(octets)).isEmpty();
        List<JsonNode> pieces = ressources(bundle, "DocumentReference").stream().filter(document ->
                document.path("type").path("coding").path(0).path("code").asString().equals("PIECES_JOINTES")).toList();
        assertThat(pieces).hasSize(2);
        JsonNode photo = pieces.get(0);
        assertThat(photo.get("status").asString()).isEqualTo("current");
        assertThat(photo.get("identifier").get(0).get("system").asString()).isEqualTo(
                "urn:telesoin:etablissement:" + PaquetDuDossierZipTest.PHOTO_ETABLISSEMENT + ":piece-jointe");
        assertThat(photo.get("category").get(0).get("text").asString()).isEqualTo("Photo clinique");
        assertThat(photo.get("description").asString()).isEqualTo("Plaie au talon");
        JsonNode joint = photo.get("content").get(0).get("attachment");
        assertThat(java.util.Base64.getDecoder().decode(joint.get("data").asString()))
                .isEqualTo(PaquetDuDossierZipTest.PNG);
        assertThat(joint.get("hash").asString()).isEqualTo(java.util.Base64.getEncoder().encodeToString(
                PaquetDuDossierZip.condensat("SHA-1").digest(PaquetDuDossierZipTest.PNG)));
        assertThat(joint.get("contentType").asString()).isEqualTo("image/png");
        assertThat(joint.get("size").asLong()).isEqualTo(PaquetDuDossierZipTest.PNG.length);
        assertThat(joint.get("title").asString()).isEqualTo("plaie.png");
        assertThat(joint.get("creation").asString()).isEqualTo("2026-11-05T14:00:00Z");
        assertThat(joint.has("url")).isFalse();

        JsonNode retiree = pieces.get(1);
        assertThat(retiree.get("status").asString()).isEqualTo("entered-in-error");
        assertThat(retiree.get("description").asString()).contains("Mauvais usager");
        assertThat(retiree.get("content").get(0).get("attachment").has("data")).isFalse();
        assertThat(lues).containsExactly(PaquetDuDossierZipTest.PHOTO.identifiant());

        JsonNode section = section(bundle, "PIECES_JOINTES");
        assertThat(section.get("entry")).hasSize(2);
        assertThat(section.has("emptyReason")).isFalse();
        assertThat(section.get("text").get("div").asString()).contains("Plaie au talon", "retirée, contenu non livré");
    }

    @Test
    @DisplayName("ADR-0130 : au paquet de l'établissement, la pièce désigne son fichier du paquet, sans contenu copié")
    void piecesAuPaquet() throws IOException {
        List<UUID> lues = new java.util.ArrayList<>();
        DossierExporte dossier = DossierExporte.assembler(PaquetDuDossierZipTest.avecPieces(lues).entete())
                .piecesLues(List.of(PaquetDuDossierZipTest.PHOTO), piece -> {
                    throw new AssertionError("aucun contenu lu au paquet");
                }).contenusDesPiecesAilleurs().dossier();
        byte[] octets = DossierEnFhir.octets(dossier);

        assertThat(ReglesMinimalesFhirR4.violations(octets)).isEmpty();
        JsonNode joint = ressources(JSON.readTree(octets), "DocumentReference").getFirst().get("content").get(0)
                .get("attachment");
        assertThat(joint.has("data")).isFalse();
        assertThat(joint.get("url").asString()).isEqualTo("pieces-jointes/"
                + dossier.entete().usager().identifiant().valeur() + "/" + PaquetDuDossierZipTest.PHOTO.identifiant()
                + "-plaie.png");
    }

    @Test
    @DisplayName("ADR-0130 : sans pièce au dossier, la section le dit, sans entrée")
    void sansPiece() throws IOException {
        DossierExporte dossier = DossierExporte.assembler(PaquetDuDossierZipTest.avecPieces(new java.util.ArrayList<>())
                .entete()).piecesLues(List.of(), piece -> new byte[0]).dossier();
        JsonNode section = section(JSON.readTree(DossierEnFhir.octets(dossier)), "PIECES_JOINTES");
        assertThat(section.has("entry")).isFalse();
        assertThat(section.get("text").get("div").asString()).contains("Aucune pièce jointe au dossier.");
    }
}
