package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * FONC-S02 — le journal détaillé démontre qui a fait quoi, quand, sur quel dossier.
 */
@DisplayName("Consultation du journal détaillé (FONC-S02)")
class ConsulterLeJournalTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-17T15:00:00Z");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());

    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
    private final ConsulterLeJournal consulter =
            new ConsulterLeJournal(journal, new ParametresDEssai().lecture(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static ContexteAutorisation avec(Role role) {
        return new ContexteAutorisation("admin.capitale", CAPITALE, Set.of(), EnumSet.of(role));
    }

    private static EntreeJournal entree(Instant a, IdentifiantUsager usager, boolean reussi) {
        return new EntreeJournal(UUID.randomUUID(), CAPITALE, "inf.tremblay",
                Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION),
                ActeJournalise.CONSULTER_DOSSIER, usager, a, 12, reussi);
    }

    @Test
    @DisplayName("rend chaque acte : date, auteur et ses rôles, acte et libellé, dossier, issue")
    void rendLaLigne() {
        journal.consigner(entree(MAINTENANT.minus(Duration.ofHours(2)), LOUISE, false));

        var page = consulter.executer(avec(Role.ROLE_TS_ADMINISTRATION), null, null,
                Pagination.premiere());

        assertThat(page.elements()).singleElement().satisfies(ligne -> {
            assertThat(ligne.survenuA()).isEqualTo(MAINTENANT.minus(Duration.ofHours(2)));
            assertThat(ligne.auteur()).isEqualTo("inf.tremblay");
            assertThat(ligne.roles()).containsExactly("ROLE_TS_INSCRIPTION", "ROLE_TS_INTERVENANT");
            assertThat(ligne.acte()).isEqualTo("CONSULTER_DOSSIER");
            assertThat(ligne.libelleActe()).isEqualTo(ActeJournalise.CONSULTER_DOSSIER.libelle());
            assertThat(ligne.usager()).isEqualTo(LOUISE.toString());
            assertThat(ligne.reussi()).as("un refus figure au journal, comme un succès").isFalse();
            assertThat(ligne.dureeMillisecondes()).isEqualTo(12);
        });
    }

    @Test
    @DisplayName("par défaut, les sept derniers jours; un acte sans dossier n'en nomme aucun")
    void periodeParDefaut() {
        journal.consigner(entree(MAINTENANT.minus(Duration.ofDays(8)), LOUISE, true));
        journal.consigner(entree(MAINTENANT.minus(Duration.ofDays(1)), null, true));

        var page = consulter.executer(avec(Role.ROLE_TS_PILOTAGE), null, null, Pagination.premiere());

        assertThat(page.elements()).singleElement()
                .satisfies(ligne -> assertThat(ligne.usager()).isNull());
    }

    @Test
    @DisplayName("la période par défaut est un paramètre de l'établissement (DYN-05)")
    void periodeParametree() {
        ConsulterLeJournal surTrenteJours = new ConsulterLeJournal(journal,
                new ParametresDEssai().avec(CAPITALE, "plateforme", "journalPeriodeParDefautJours", "30").lecture(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        journal.consigner(entree(MAINTENANT.minus(Duration.ofDays(20)), LOUISE, true));
        journal.consigner(entree(MAINTENANT.minus(Duration.ofDays(40)), LOUISE, true));

        assertThat(surTrenteJours.executer(avec(Role.ROLE_TS_PILOTAGE), null, null, Pagination.premiere()).elements())
                .hasSize(1);
        assertThat(consulter.executer(avec(Role.ROLE_TS_PILOTAGE), null, null, Pagination.premiere()).elements())
                .as("sept jours par défaut ailleurs").isEmpty();
    }

    @Test
    @DisplayName("une période explicite est appliquée telle quelle")
    void periodeExplicite() {
        journal.consigner(entree(MAINTENANT.minus(Duration.ofDays(30)), LOUISE, true));

        var page = consulter.executer(avec(Role.ROLE_TS_PILOTAGE),
                MAINTENANT.minus(Duration.ofDays(31)), MAINTENANT.minus(Duration.ofDays(29)),
                Pagination.premiere());

        assertThat(page.elements()).hasSize(1);
    }

    @Test
    @DisplayName("refuse une période inversée ou trop longue, et tout autre rôle")
    void refus() {
        ContexteAutorisation administration = avec(Role.ROLE_TS_ADMINISTRATION);
        ContexteAutorisation intervenante = avec(Role.ROLE_TS_INTERVENANT);
        Pagination premiere = Pagination.premiere();
        Instant dansUnJour = MAINTENANT.plus(Duration.ofDays(1));

        assertThatThrownBy(() -> consulter.executer(administration, MAINTENANT, MAINTENANT, premiere))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précède");
        assertThatThrownBy(() -> consulter.executer(administration,
                MAINTENANT.minus(Duration.ofDays(401)), MAINTENANT, premiere))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("400 jours");
        assertThatCode(() -> consulter.executer(administration, null, dansUnJour, premiere))
                .as("sans début : sept jours avant la fin donnée").doesNotThrowAnyException();
        assertThatThrownBy(() -> consulter.executer(intervenante, null, null, premiere))
                .isInstanceOf(AccesRefuse.class);
    }
}
