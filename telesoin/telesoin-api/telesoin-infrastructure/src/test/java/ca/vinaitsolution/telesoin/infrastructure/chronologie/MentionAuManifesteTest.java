package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayOutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 3.8 (ADR-0138) — la durée et le lieu de conservation d'une archive, inscrits au manifeste du paquet (ZIP) ou
 * à la composition (FHIR R4), et relus avant que le paquet ne soit scellé.
 */
@DisplayName("Durée et lieu de l'archive au manifeste du paquet (critère 3.8, ADR-0138)")
class MentionAuManifesteTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    static final MentionDArchivage EN_MOIS = new MentionDArchivage(Optional.of(120),
            Optional.of(LocalDate.of(2036, 11, 26)), "REMISE_HORS_PLATEFORME", "Remise hors de la plateforme",
            Optional.of("BAnQ <versement> & bordereau"), "Archive conservée 120 mois, jusqu'au 2036-11-26 · Remise");
    static final MentionDArchivage PERMANENTE = new MentionDArchivage(Optional.empty(), Optional.empty(),
            "ENTREPOT_DE_LA_PLATEFORME", "Entrepôt de documents de la plateforme", Optional.empty(),
            "Archive en conservation permanente · Entrepôt de documents de la plateforme");

    static DossierExporte.Assemblage assemblage() {
        return DossierExporte.assembler(new DossierExporte.EnTete(
                new DossierExporte.UsagerExporte(new IdentifiantUsager(new UUID(4, 19)), "Tremblay", "Rita",
                        LocalDate.of(1941, 3, 2)), new IdentifiantEtablissement("SQ-CN"), "archivage:admin.b",
                ZonedDateTime.of(2026, 11, 26, 9, 30, 0, 0, ZoneId.of("America/Toronto"))));
    }

    private static byte[] zip(DossierExporte dossier) {
        return new PaquetDuDossierZip().produire(dossier).octets();
    }

    private static byte[] fhir(DossierExporte dossier) {
        return new PaquetDuDossierFhir().produire(dossier).octets();
    }

    @Test
    @DisplayName("CE-01 : le manifeste de l'archive ZIP inscrit la durée, l'échéance, le lieu et la destination")
    void manifesteZip() throws Exception {
        byte[] paquet = zip(assemblage().archivage(EN_MOIS).dossier());

        JsonNode conservation = JSON.readTree(PaquetDuDossierZipTest.lire(paquet).get(PaquetDuDossierZip.MANIFESTE))
                .path("conservationDeLArchive");
        assertThat(conservation.path("dureeMois").asInt()).isEqualTo(120);
        assertThat(conservation.path("permanente").asBoolean()).isFalse();
        assertThat(conservation.path("conserverJusquAu").asString()).isEqualTo("2036-11-26");
        assertThat(conservation.path("lieu").asString()).isEqualTo("REMISE_HORS_PLATEFORME");
        assertThat(conservation.path("destination").asString()).isEqualTo("BAnQ <versement> & bordereau");
        assertThat(MentionAuManifeste.porte(paquet, FormatDuDossierExporte.ARCHIVE, EN_MOIS)).isTrue();
        assertThat(MentionAuManifeste.porte(paquet, FormatDuDossierExporte.ARCHIVE, PERMANENTE))
                .as("d'autres conditions que celles inscrites").isFalse();
    }

    @Test
    @DisplayName("CE-02 : la composition FHIR R4 porte la section « Conservation de l'archive », aux règles minimales")
    void sectionFhir() throws Exception {
        byte[] paquet = fhir(assemblage().archivage(PERMANENTE).dossier());

        JsonNode bundle = JSON.readTree(paquet);
        assertThat(ReglesMinimalesFhirR4.violations(paquet)).isEmpty();
        assertThat(bundle.toString()).contains(DossierEnFhir.CODE_DE_LA_CONSERVATION, "conservation permanente");
        assertThat(MentionAuManifeste.porte(paquet, FormatDuDossierExporte.FHIR_R4, PERMANENTE)).isTrue();
        assertThat(MentionAuManifeste.porte(paquet, FormatDuDossierExporte.FHIR_R4, EN_MOIS)).isFalse();
    }

    @Test
    @DisplayName("CE-03 : un export qui n'est pas une archive ne porte aucune mention d'archivage")
    void exportCourant() throws Exception {
        DossierExporte courant = assemblage().dossier();
        byte[] archive = zip(courant);

        assertThat(JSON.readTree(PaquetDuDossierZipTest.lire(archive).get(PaquetDuDossierZip.MANIFESTE))
                .get("conservationDeLArchive").isNull()).isTrue();
        assertThat(MentionAuManifeste.porte(archive, FormatDuDossierExporte.ARCHIVE, EN_MOIS)).isFalse();
        assertThat(MentionAuManifeste.porte(fhir(courant), FormatDuDossierExporte.FHIR_R4, EN_MOIS)).isFalse();
        assertThat(new String(fhir(courant), StandardCharsets.UTF_8))
                .doesNotContain(DossierEnFhir.CODE_DE_LA_CONSERVATION);
    }

    @Test
    @DisplayName("CE-04 : un paquet sans manifeste, ou illisible, n'est jamais tenu pour conforme")
    void paquetsIllisibles() throws Exception {
        ByteArrayOutputStream sansManifeste = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(sansManifeste)) {
            zip.putNextEntry(new ZipEntry("dossier.pdf"));
            zip.write(1);
        }
        assertThat(MentionAuManifeste.porte(sansManifeste.toByteArray(), FormatDuDossierExporte.ARCHIVE, EN_MOIS))
                .isFalse();
        byte[] tronque = java.util.Arrays.copyOf(zip(assemblage().archivage(EN_MOIS).dossier()), 60);
        assertThatThrownBy(() -> MentionAuManifeste.porte(tronque, FormatDuDossierExporte.ARCHIVE, EN_MOIS))
                .isInstanceOf(UncheckedIOException.class);
        assertThatThrownBy(() -> MentionAuManifeste.porte("pas du JSON".getBytes(StandardCharsets.UTF_8),
                FormatDuDossierExporte.FHIR_R4, EN_MOIS)).isInstanceOf(UncheckedIOException.class);
    }
}
