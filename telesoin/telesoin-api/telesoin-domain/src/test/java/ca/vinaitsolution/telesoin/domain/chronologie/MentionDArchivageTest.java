package ca.vinaitsolution.telesoin.domain.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 3.8 (ADR-0138) — la durée et le lieu de l'archive, que le paquet d'archive d'un dossier inscrit. */
@DisplayName("Mention d'archivage d'un paquet (critère 3.8, ADR-0138)")
class MentionDArchivageTest {

    private static final Optional<LocalDate> JOUR = Optional.of(LocalDate.of(2036, 11, 26));
    private static final MentionDArchivage EN_MOIS = new MentionDArchivage(Optional.of(120), JOUR,
            "ENTREPOT_DE_LA_PLATEFORME", "Entrepôt de la plateforme", Optional.empty(), "Archive conservée 120 mois");
    private static final DossierExporte.EnTete ENTETE = new DossierExporte.EnTete(new DossierExporte.UsagerExporte(
            new IdentifiantUsager(new UUID(4, 1)), "Tremblay", "Rita", LocalDate.of(1941, 3, 2)),
            new IdentifiantEtablissement("SQ-CN"), "archivage:admin.b",
            ZonedDateTime.of(2026, 11, 26, 9, 30, 0, 0, ZoneId.of("America/Toronto")));

    @Test
    @DisplayName("une mention en mois a son échéance; une mention permanente n'en a pas")
    void formes() {
        assertThat(EN_MOIS.permanente()).isFalse();
        assertThat(new MentionDArchivage(Optional.empty(), Optional.empty(), "REMISE_HORS_PLATEFORME", "Remise",
                Optional.of("BAnQ"), "Archive en conservation permanente").permanente()).isTrue();
        assertThatThrownBy(() -> new MentionDArchivage(Optional.of(12), Optional.empty(), "L", "Lieu",
                Optional.empty(), "Phrase")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("jusqu'à quel jour");
        assertThatThrownBy(() -> new MentionDArchivage(Optional.empty(), JOUR, "L", "Lieu", Optional.empty(),
                "Phrase")).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une mention dit sa durée, son lieu et sa phrase : aucune partie n'est absente ou vide")
    void complete() {
        assertThatThrownBy(() -> new MentionDArchivage(null, JOUR, "L", "Lieu", Optional.empty(), "P"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MentionDArchivage(Optional.of(1), null, "L", "Lieu", Optional.empty(), "P"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MentionDArchivage(Optional.of(1), JOUR, "L", "Lieu", null, "P"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MentionDArchivage(Optional.of(1), JOUR, null, "Lieu", Optional.empty(), "P"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MentionDArchivage(Optional.of(1), JOUR, "L", " ", Optional.empty(), "P"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MentionDArchivage(Optional.of(1), JOUR, "L", "Lieu", Optional.empty(), ""))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le dossier d'un paquet d'archive porte sa mention, avec ou sans pièces; l'export courant n'en a pas")
    void auDossier() {
        assertThat(DossierExporte.assembler(ENTETE).dossier().archivage()).isEmpty();
        assertThat(DossierExporte.assembler(ENTETE).archivage(EN_MOIS).dossier().archivage()).contains(EN_MOIS);
        assertThat(DossierExporte.assembler(ENTETE).piecesLues(List.of(), piece -> new byte[0]).archivage(EN_MOIS)
                .dossier().archivage()).contains(EN_MOIS);
        assertThatThrownBy(() -> DossierExporte.assembler(ENTETE).archivage(null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
