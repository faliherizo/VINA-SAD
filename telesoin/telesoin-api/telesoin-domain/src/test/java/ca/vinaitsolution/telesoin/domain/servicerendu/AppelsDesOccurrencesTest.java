package ca.vinaitsolution.telesoin.domain.servicerendu;

import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.USAGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 5.8 (ADR-0074) : l'appel qui réalise une occurrence planifiée, et ce qu'il en dit. */
@DisplayName("Appels liés aux occurrences (critère 5.8)")
class AppelsDesOccurrencesTest {

    private static final Instant DIX_HEURES = Instant.parse("2027-03-01T15:00:00Z");
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");

    private static OccurrencePrevue prevue(Optional<IdentifiantUsager> usager) {
        return new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, new IdentifiantEquipe(new UUID(8, 1)),
                usager, JOUR, new Intervalle(DIX_HEURES, DIX_HEURES.plusSeconds(1800)), false, Set.of("inf.a"),
                new IdentifiantValeur(new UUID(1, 1)), "Téléphone", Duration.ofMinutes(30), Optional.empty(),
                Optional.empty());
    }

    private static AppelTenu appel(IdentifiantUsager usager, Instant demarre, Instant termine) {
        return new AppelTenu(UUID.randomUUID(), usager, DIX_HEURES, Optional.ofNullable(demarre),
                Optional.ofNullable(termine), true);
    }

    @Test
    @DisplayName("la conversation va du démarrage à la fin; un appel non abouti ou inachevé n'en a pas")
    void conversation() {
        assertThat(appel(USAGER, DIX_HEURES, DIX_HEURES.plusSeconds(1500)).conversation())
                .contains(new Intervalle(DIX_HEURES, DIX_HEURES.plusSeconds(1500)));
        assertThat(appel(USAGER, null, null).conversation()).isEmpty();
        assertThat(appel(USAGER, DIX_HEURES, null).conversation()).isEmpty();
        assertThat(appel(USAGER, DIX_HEURES, DIX_HEURES).conversation()).isEmpty();
        assertThat(new AppelTenu(UUID.randomUUID(), USAGER, DIX_HEURES, null, null, false).demarreA()).isEmpty();
        assertThatThrownBy(() -> new AppelTenu(null, USAGER, DIX_HEURES, null, null, false))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AppelTenu(UUID.randomUUID(), null, DIX_HEURES, null, null, false))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AppelTenu(UUID.randomUUID(), USAGER, null, null, null, false))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un appel réalise l'occurrence s'il a été tenu avec son usager, le jour même")
    void compatible() {
        AppelTenu avecLouise = appel(USAGER, DIX_HEURES, DIX_HEURES.plusSeconds(600));
        LienDAppel.exigerCompatible(prevue(Optional.of(USAGER)), avecLouise, JOUR);
        assertThatThrownBy(() -> LienDAppel.exigerCompatible(prevue(Optional.of(USAGER)), avecLouise, JOUR.plusDays(1)))
                .hasMessageContaining("le jour de l'occurrence");
        assertThatThrownBy(() -> LienDAppel.exigerCompatible(prevue(Optional.of(new IdentifiantUsager(UUID.randomUUID()))),
                avecLouise, JOUR)).hasMessageContaining("l'usager de l'occurrence");
        assertThatThrownBy(() -> LienDAppel.exigerCompatible(prevue(Optional.empty()), avecLouise, JOUR))
                .hasMessageContaining("l'usager de l'occurrence");
    }

    @Test
    @DisplayName("un lien nomme son occurrence, son appel, son établissement, son auteur et sa date")
    void lien() {
        UUID occurrence = UUID.randomUUID();
        UUID appel = UUID.randomUUID();
        assertThat(new LienDAppel(occurrence, appel, ICI, "inf.a", DIX_HEURES).appel()).isEqualTo(appel);
        java.util.List<Runnable> invalides = java.util.List.of(
                () -> new LienDAppel(null, appel, ICI, "inf.a", DIX_HEURES),
                () -> new LienDAppel(occurrence, null, ICI, "inf.a", DIX_HEURES),
                () -> new LienDAppel(occurrence, appel, null, "inf.a", DIX_HEURES),
                () -> new LienDAppel(occurrence, appel, ICI, null, DIX_HEURES),
                () -> new LienDAppel(occurrence, appel, ICI, " ", DIX_HEURES),
                () -> new LienDAppel(occurrence, appel, ICI, "inf.a", null));
        invalides.forEach(invalide -> assertThatThrownBy(invalide::run).isInstanceOf(RegleMetierViolee.class));
    }
}
