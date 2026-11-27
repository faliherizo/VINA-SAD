package ca.vinaitsolution.telesoin.infrastructure.conservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.ArchivageApprouve;
import ca.vinaitsolution.telesoin.domain.conservation.ConditionsDeLArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.ProducteurDuPaquetDArchive.PaquetEnClair;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.chronologie.MentionAuManifeste;
import ca.vinaitsolution.telesoin.infrastructure.chronologie.PaquetDuDossierFhir;
import ca.vinaitsolution.telesoin.infrastructure.chronologie.PaquetDuDossierZip;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 3.8 (ADR-0138) — le paquet d'archive produit par l'export inscrit la durée et le lieu de l'archive, et
 * l'adaptateur le relit avant de le rendre : un paquet qui ne les inscrit pas n'est jamais scellé.
 */
@DisplayName("Paquet d'archive par l'export, durée et lieu vérifiés (critère 3.8, ADR-0138)")
class ProducteurDuPaquetDArchiveParLExportTest {

    private static final UUID RITA = new UUID(4, 19);
    private static final ConditionsDeLArchive DIX_ANS = new ConditionsDeLArchive(DureeDeConservation.enMois(120),
            Optional.of(LocalDate.of(2036, 11, 26)), LieuDArchivage.REMISE_HORS_PLATEFORME,
            Optional.of("BAnQ — versement"));
    private static final ConditionsDeLArchive PERMANENTE = new ConditionsDeLArchive(
            DureeDeConservation.conservationPermanente(), Optional.empty(), LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME,
            Optional.empty());

    private final ExporterLeDossier export = mock(ExporterLeDossier.class);
    private final ArchivageApprouve approbation = mock(ArchivageApprouve.class);

    private static DossierExporte.Assemblage assemblage() {
        return DossierExporte.assembler(new DossierExporte.EnTete(new DossierExporte.UsagerExporte(
                new IdentifiantUsager(RITA), "Tremblay", "Rita", LocalDate.of(1941, 3, 2)),
                new IdentifiantEtablissement("SQ-CN"), "archivage:admin.b",
                ZonedDateTime.of(2026, 11, 26, 9, 0, 0, 0, ZoneId.of("America/Toronto"))));
    }

    @Test
    @DisplayName("ZIP : le manifeste inscrit les conditions, que l'adaptateur relit avant de rendre le paquet")
    void zip() {
        when(export.archiver(eq(approbation), eq(new IdentifiantUsager(RITA)), eq(FormatDuDossierExporte.ARCHIVE),
                any())).thenAnswer(appel -> new PaquetDuDossierZip().produire(assemblage()
                .archivage(appel.getArgument(3)).dossier()));

        PaquetEnClair paquet = new ProducteurDuPaquetDArchiveParLExport(export, FormatDuPaquetDArchive.ARCHIVE)
                .produire(approbation, RITA, DIX_ANS);

        assertThat(paquet.format()).isEqualTo(FormatDuPaquetDArchive.ARCHIVE);
        assertThat(paquet.nomDuFichier()).endsWith(".zip");
        assertThat(MentionAuManifeste.porte(paquet.octets(), FormatDuDossierExporte.ARCHIVE,
                ProducteurDuPaquetDArchiveParLExport.mention(DIX_ANS))).isTrue();
    }

    @Test
    @DisplayName("FHIR R4 : la composition porte la section de conservation d'une archive permanente")
    void fhir() {
        when(export.archiver(eq(approbation), eq(new IdentifiantUsager(RITA)), eq(FormatDuDossierExporte.FHIR_R4),
                any())).thenAnswer(appel -> new PaquetDuDossierFhir().produire(assemblage()
                .archivage(appel.getArgument(3)).dossier()));

        PaquetEnClair paquet = new ProducteurDuPaquetDArchiveParLExport(export, FormatDuPaquetDArchive.FHIR_R4)
                .produire(approbation, RITA, PERMANENTE);

        assertThat(paquet.format()).isEqualTo(FormatDuPaquetDArchive.FHIR_R4);
        assertThat(new String(paquet.octets(), java.nio.charset.StandardCharsets.UTF_8))
                .contains("Archive en conservation permanente");
    }

    @Test
    @DisplayName("Un paquet qui n'inscrit pas les conditions demandées est refusé, jamais rendu")
    void paquetSansConditions() {
        when(export.archiver(any(), any(), any(), any()))
                .thenAnswer(appel -> new PaquetDuDossierZip().produire(assemblage().dossier()));

        assertThatThrownBy(() -> new ProducteurDuPaquetDArchiveParLExport(export, FormatDuPaquetDArchive.ARCHIVE)
                .produire(approbation, RITA, DIX_ANS)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("n'inscrit pas la durée et le lieu");
    }

    @Test
    @DisplayName("La mention reprend les conditions : durée, échéance, lieu et son libellé, destination, phrase")
    void mention() {
        MentionDArchivage mention = ProducteurDuPaquetDArchiveParLExport.mention(DIX_ANS);
        assertThat(mention.dureeMois()).contains(120);
        assertThat(mention.conserverJusquAu()).contains(LocalDate.of(2036, 11, 26));
        assertThat(mention.lieu()).isEqualTo("REMISE_HORS_PLATEFORME");
        assertThat(mention.lieuEnClair()).isEqualTo(LieuDArchivage.REMISE_HORS_PLATEFORME.libelle());
        assertThat(mention.destination()).contains("BAnQ — versement");
        assertThat(mention.enClair()).isEqualTo(DIX_ANS.enClair());
        assertThat(ProducteurDuPaquetDArchiveParLExport.mention(PERMANENTE).permanente()).isTrue();
    }
}
