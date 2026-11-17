package ca.vinaitsolution.telesoin.application.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FONC-S02 (Contrat 10.12.02) — l'export remet toute la période, lot après lot, et rien d'autre. */
@DisplayName("Export du journal (FONC-S02)")
class ExporterLeJournalTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-17T15:00:00Z");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement EXPLOITATION = new IdentifiantEtablissement("EXPL");

    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
    private final ExporterLeJournal exporter = new ExporterLeJournal(journal, new ParametresDEssai().lecture(),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static ContexteAutorisation avec(Role role) {
        return new ContexteAutorisation("admin.capitale", CAPITALE, Set.of(), EnumSet.of(role));
    }

    private static EntreeJournal entree(Instant quand) {
        return new EntreeJournal(UUID.randomUUID(), CAPITALE, "inf.tremblay", Set.of(Role.ROLE_TS_INTERVENANT),
                ActeJournalise.CONSULTER_COHORTE, null, quand, 3, true);
    }

    @Test
    @DisplayName("toutes les entrées de la période, au-delà d'un lot; rien hors période")
    void periodeEntiere() {
        int nombre = ExporterLeJournal.TAILLE_DU_LOT + 5;
        for (int i = 0; i < nombre; i++) {
            journal.consigner(entree(MAINTENANT.minus(Duration.ofMinutes(i + 1L))));
        }
        journal.consigner(entree(MAINTENANT.minus(Duration.ofDays(30))));
        List<ConsulterLeJournal.VueEntree> recues = new ArrayList<>();

        long remises = exporter.executer(avec(Role.ROLE_TS_ADMINISTRATION), null, null, recues::add);

        assertThat(remises).isEqualTo(nombre);
        assertThat(recues).hasSize(nombre).allSatisfy(ligne -> {
            assertThat(ligne.auteur()).isEqualTo("inf.tremblay");
            assertThat(ligne.parLaPlateforme()).isFalse();
        });
    }

    @Test
    @DisplayName("un acte de la plateforme est exporté comme tel")
    void actePlateforme() {
        EntreeJournal plateforme = new EntreeJournal(UUID.randomUUID(), EXPLOITATION, "exploitation",
                Set.of(Role.ROLE_TS_SUPER_ADMIN), ActeJournalise.ADMINISTRER_LES_MODULES, null,
                MAINTENANT.minus(Duration.ofHours(1)), 2, true);
        journal.consigner(plateforme.reproduitePour(CAPITALE, UUID.randomUUID()));
        List<ConsulterLeJournal.VueEntree> recues = new ArrayList<>();

        exporter.executer(avec(Role.ROLE_TS_PILOTAGE), MAINTENANT.minus(Duration.ofDays(1)), MAINTENANT,
                recues::add);

        assertThat(recues).singleElement().satisfies(ligne -> {
            assertThat(ligne.parLaPlateforme()).isTrue();
            assertThat(ligne.acte()).isEqualTo("ADMINISTRER_LES_MODULES");
        });
    }

    @Test
    @DisplayName("refuse une période trop longue et qui ne peut pas consulter le journal, avant toute remise")
    void refus() {
        journal.consigner(entree(MAINTENANT.minus(Duration.ofMinutes(1))));
        List<ConsulterLeJournal.VueEntree> recues = new ArrayList<>();
        ContexteAutorisation administration = avec(Role.ROLE_TS_ADMINISTRATION);
        ContexteAutorisation intervenante = avec(Role.ROLE_TS_INTERVENANT);
        Instant ilYA401Jours = MAINTENANT.minus(Duration.ofDays(401));

        assertThatThrownBy(() -> exporter.executer(intervenante, null, null, recues::add))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> exporter.executer(administration, ilYA401Jours, MAINTENANT, recues::add))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("400 jours");
        assertThat(recues).isEmpty();
    }
}
