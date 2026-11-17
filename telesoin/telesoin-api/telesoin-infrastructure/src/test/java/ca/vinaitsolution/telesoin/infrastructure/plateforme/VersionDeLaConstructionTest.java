package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Version lue dans les fichiers de la construction (FONC-S12)")
class VersionDeLaConstructionTest {

    private static final String DOSSIER = "/fonc-s12/";

    @Test
    @DisplayName("lit la version, l'instant de construction et le commit")
    void complete() throws Exception {
        VersionDeLApplication version = new VersionDeLaConstruction(DOSSIER + "build-info-complet.properties",
                DOSSIER + "git.properties").versionServie();

        assertThat(version.numero()).isEqualTo("0.1.0-SNAPSHOT");
        assertThat(version.construiteLe()).contains(Instant.parse("2026-11-17T19:48:43.108Z"));
        assertThat(version.commit()).contains("5354a8b");
    }

    @Test
    @DisplayName("dit le commit inconnu quand la construction s'est faite hors du dépôt git")
    void sansGit() throws Exception {
        VersionDeLApplication version = new VersionDeLaConstruction(DOSSIER + "build-info-complet.properties",
                DOSSIER + "absent.properties").versionServie();

        assertThat(version.commit()).isEmpty();
        assertThat(version.numero()).isEqualTo("0.1.0-SNAPSHOT");
    }

    @Test
    @DisplayName("dit l'instant inconnu quand la construction ne l'a pas écrit")
    void sansDate() throws Exception {
        VersionDeLApplication version = new VersionDeLaConstruction(DOSSIER + "build-info-sans-date.properties",
                DOSSIER + "git.properties").versionServie();

        assertThat(version.numero()).isEqualTo("0.2.0");
        assertThat(version.construiteLe()).isEmpty();
    }

    @Test
    @DisplayName("empêche le démarrage sans informations de construction, plutôt que d'inventer une version")
    void sansBuildInfo() {
        assertThatThrownBy(() -> new VersionDeLaConstruction(DOSSIER + "absent.properties", DOSSIER + "git.properties"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("build-info");
    }

    @Test
    @DisplayName("les emplacements par défaut sont ceux qu'écrivent les greffons Maven")
    void emplacementsParDefaut() {
        assertThat(VersionDeLaConstruction.BUILD_INFO).isEqualTo("/META-INF/build-info.properties");
        assertThat(VersionDeLaConstruction.GIT).isEqualTo("/git.properties");
    }
}
