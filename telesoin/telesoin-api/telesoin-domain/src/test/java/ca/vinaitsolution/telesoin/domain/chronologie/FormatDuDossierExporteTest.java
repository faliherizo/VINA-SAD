package ca.vinaitsolution.telesoin.domain.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Formats d'export du dossier (critères 3.8 et 22.2, ADR-0088)")
class FormatDuDossierExporteTest {

    @Test
    @DisplayName("l'archive ZIP et le Bundle FHIR R4 annoncent chacun leur type de média")
    void typesDeMedia() {
        assertThat(FormatDuDossierExporte.ARCHIVE.typeDeMedia()).isEqualTo("application/zip");
        assertThat(FormatDuDossierExporte.FHIR_R4.typeDeMedia()).isEqualTo("application/fhir+json");
    }

    @Test
    @DisplayName("chaque libellé dit ce que contient le fichier, sans prétendre à un format d'archivage confirmé")
    void libelles() {
        assertThat(FormatDuDossierExporte.ARCHIVE.libelle()).startsWith("Archive ZIP").contains("PDF")
                .doesNotContain("PDF/A");
        assertThat(FormatDuDossierExporte.FHIR_R4.libelle()).startsWith("FHIR R4").contains("Bundle");
    }
}
