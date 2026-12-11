package ca.vinaitsolution.telesoin.domain.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Gabarits de note au cycle des formulaires (US-615, critère 4.10, ADR-0219)")
class CycleDesGabaritsDeNoteTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T10:00:00Z");

    private static GabaritDeNote version(int numero, boolean actif) {
        GabaritDeNote precedent = numero == 1 ? null : version(numero - 1, true);
        return GabaritDeNote.definir(UUID.randomUUID(), ICI, "VISITE", new GabaritDeNote.Definition("Visite", null,
                "Constat :", null, actif), Optional.ofNullable(precedent), "pilote", MAINTENANT.minusSeconds(3600));
    }

    @Test
    @DisplayName("le retrait d'une autre version du même gabarit ne retire pas celle-ci")
    void autreVersion() {
        GabaritDeNote v2 = version(2, true);
        RetraitDeVersion retraitDeLaV1 = version(1, true).retirer(null, "pilote", "Remplacée", MAINTENANT);

        assertThat(v2.retraitParmi(List.of(retraitDeLaV1))).isEmpty();
        assertThat(v2.estProposeA(SituationDeSaisie.inconnue(), List.of(retraitDeLaV1), MAINTENANT)).isTrue();
        assertThat(retraitDeLaV1.vise("VISITE", 2)).isFalse();
        assertThat(retraitDeLaV1.vise("AUTRE", 1)).isFalse();
    }

    @Test
    @DisplayName("une version inactive d'avant US-615 se lit retirée, sans retrait consigné")
    void versionInactive() {
        VersionDeGabarit inactive = VersionDeGabarit.parmi(version(1, false), List.of());

        assertThat(inactive.retrait()).isEmpty();
        assertThat(inactive.etatA(MAINTENANT)).isEqualTo(VersionDeGabarit.Etat.RETIREE);
    }

    @Test
    @DisplayName("une version sans retrait est proposée; un retrait absent se lit vide")
    void sansRetrait() {
        VersionDeGabarit lue = new VersionDeGabarit(version(1, true), null);

        assertThat(lue.retrait()).isEmpty();
        assertThat(lue.etatA(MAINTENANT)).isEqualTo(VersionDeGabarit.Etat.PROPOSEE);
    }

    @Test
    @DisplayName("une version de gabarit se lit toujours avec son gabarit")
    void gabaritObligatoire() {
        assertThatThrownBy(() -> new VersionDeGabarit(null, Optional.empty())).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le retrait décidé désigne la version, l'établissement et la date choisie, tolérance d'horloge comprise")
    void retraitDecide() {
        Instant presque = MAINTENANT.minus(Duration.ofMinutes(4));

        RetraitDeVersion retrait = version(1, true).retirer(presque, "pilote", "  Fin du programme  ", MAINTENANT);

        assertThat(retrait.code()).isEqualTo("VISITE");
        assertThat(retrait.numeroVersion()).isOne();
        assertThat(retrait.etablissement()).isEqualTo(ICI);
        assertThat(retrait.effectifA()).isEqualTo(presque);
        assertThat(retrait.consigneA()).isEqualTo(MAINTENANT);
        assertThat(retrait.motif()).isEqualTo("Fin du programme");
    }

    @Test
    @DisplayName("la version citée par un brouillon est celle du gabarit qui l'amorce")
    void utilise() {
        assertThat(version(2, true).utilise()).isEqualTo(new GabaritUtilise("VISITE", 2));
        assertThatThrownBy(() -> new GabaritUtilise(null, 1)).isInstanceOf(RegleMetierViolee.class);
    }
}
