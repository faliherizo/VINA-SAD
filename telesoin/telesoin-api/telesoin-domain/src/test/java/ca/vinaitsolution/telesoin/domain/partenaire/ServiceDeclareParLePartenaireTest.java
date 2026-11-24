package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Declaration;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Prestation;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 8.5 (ADR-0081) : le partenaire déclare un service rendu hors plan; l'établissement le reconnaît ou le conteste. */
@DisplayName("Services déclarés par le partenaire (critère 8.5)")
class ServiceDeclareParLePartenaireTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-23T17:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final UUID EESAD = new UUID(84, 1);
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));

    private static Mandat mandat(Optional<Mandat.Fin> fin) {
        return new Mandat(UUID.randomUUID(), ICI, EESAD, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), LOUISE,
                new IdentifiantEquipe(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()), "julie",
                MIDI.minusSeconds(7 * 86_400), fin);
    }

    private static Declaration declaration() {
        return new Declaration("julie", MIDI, LUNDI, LUNDI.minusDays(7));
    }

    @Test
    @DisplayName("se déclare sur un mandat en cours, entre le jour confié et aujourd'hui; se décide une fois")
    void declarerEtDecider() {
        Mandat enCours = mandat(Optional.empty());
        ServiceDeclareParLePartenaire service = ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), enCours,
                new Prestation(LUNDI.minusDays(1), 45, "  Aide au bain  "), declaration());
        assertThat(service.mandat()).isEqualTo(enCours.identifiant());
        assertThat(service.partenaire()).isEqualTo(EESAD);
        assertThat(service.usager()).isEqualTo(LOUISE);
        assertThat(service.etablissement()).isEqualTo(ICI);
        assertThat(service.prestation().description()).isEqualTo("Aide au bain");
        assertThat(service.estDecide()).isFalse();
        assertThat(ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), enCours,
                new Prestation(LUNDI, 1, "x"), declaration()).prestation().rendu()).isEqualTo(LUNDI);
        assertThat(ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), enCours,
                new Prestation(LUNDI.minusDays(7), 720, "x"), declaration()).prestation().dureeEnMinutes())
                .isEqualTo(720);

        ServiceDeclareParLePartenaire reconnu = service.decider(new Decision(true, null, "inf.a", MIDI));
        assertThat(reconnu.decision()).map(Decision::reconnu).contains(true);
        assertThat(reconnu.estDecide()).isTrue();
        assertThatThrownBy(() -> reconnu.decider(new Decision(false, "Non", "inf.a", MIDI)))
                .hasMessageContaining("déjà");
        ServiceDeclareParLePartenaire conteste = service.decider(new Decision(false, " Pas de visite ce jour ", "inf.a",
                MIDI));
        assertThat(conteste.decision()).map(Decision::motif).contains("Pas de visite ce jour");
        assertThatThrownBy(() -> service.decider(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("refus : à l'avance, avant le mandat, mandat terminé, durée ou description absente, contestation sans motif")
    void refus() {
        Mandat enCours = mandat(Optional.empty());
        assertThatThrownBy(() -> ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), enCours,
                new Prestation(LUNDI.plusDays(1), 30, "x"), declaration())).hasMessageContaining("à l'avance");
        assertThatThrownBy(() -> ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), enCours,
                new Prestation(LUNDI.minusDays(8), 30, "x"), declaration())).hasMessageContaining("confié");
        Mandat termine = mandat(Optional.of(new Mandat.Fin("pil", MIDI, "Fin")));
        assertThatThrownBy(() -> ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), termine,
                new Prestation(LUNDI, 30, "x"), declaration())).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Prestation(LUNDI, 0, "x")).hasMessageContaining("1 à 720");
        assertThatThrownBy(() -> new Prestation(LUNDI, 721, "x")).hasMessageContaining("1 à 720");
        assertThatThrownBy(() -> new Prestation(LUNDI, 30, "  ")).hasMessageContaining("ce qui a été fait");
        assertThatThrownBy(() -> new Prestation(null, 30, "x")).hasMessageContaining("ce qui a été fait");
        assertThatThrownBy(() -> new Decision(false, " ", "inf.a", MIDI)).hasMessageContaining("motif");
        assertThatThrownBy(() -> new Decision(true, null, " ", MIDI)).hasMessageContaining("imputable");
        assertThatThrownBy(() -> new Decision(true, null, null, MIDI)).hasMessageContaining("imputable");
        assertThatThrownBy(() -> new Decision(true, null, "inf.a", null)).hasMessageContaining("imputable");
        Prestation prestation = new Prestation(LUNDI, 30, "x");
        assertThatThrownBy(() -> new ServiceDeclareParLePartenaire(UUID.randomUUID(), ICI, UUID.randomUUID(), EESAD,
                LOUISE, prestation, " ", MIDI, null)).hasMessageContaining("imputable");
        assertThatThrownBy(() -> new ServiceDeclareParLePartenaire(UUID.randomUUID(), ICI, UUID.randomUUID(), EESAD,
                LOUISE, prestation, null, MIDI, null)).hasMessageContaining("imputable");
        assertThatThrownBy(() -> new ServiceDeclareParLePartenaire(UUID.randomUUID(), ICI, UUID.randomUUID(), EESAD,
                LOUISE, prestation, "julie", null, null)).hasMessageContaining("imputable");
        assertThat(new ServiceDeclareParLePartenaire(UUID.randomUUID(), ICI, UUID.randomUUID(), EESAD, LOUISE,
                prestation, "julie", MIDI, null).decision()).isEmpty();
    }
}
