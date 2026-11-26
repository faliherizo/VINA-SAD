package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Devis 18.13, 16.13 (US-508, ADR-0130) — la lecture du registre des tentatives sur compte inconnu : réservée à
 * l'exploitation, journalisée, par période en jours civils du fuseau de la plateforme, bornée, paginée.
 */
@DisplayName("Lecture du registre des tentatives sur compte inconnu (Devis 18.13)")
class ConsulterLesTentativesSurCompteInconnuTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    /* 2 h UTC le 20 novembre : encore le 19 au Québec. */
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-20T02:00:00Z"), ZoneId.of("UTC"));
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitant", ICI, Set.of(),
            Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final TentativeSurCompteInconnu TENTATIVE = new TentativeSurCompteInconnu(new UUID(5, 1),
            Instant.parse("2026-11-19T15:00:00Z"), "ab".repeat(32), "mot-de-passe", 4);

    private final List<FenetreTemporelle> demandees = new ArrayList<>();
    private final ConsulterLesTentativesSurCompteInconnu consulter = new ConsulterLesTentativesSurCompteInconnu(
            (periode, pagination) -> {
                demandees.add(periode);
                return Page.de(List.of(TENTATIVE), pagination, 26);
            }, HORLOGE, QUEBEC);

    @Test
    @DisplayName("sans période : les trente derniers jours du Québec, bornes comprises, du premier instant au dernier")
    void parDefaut() {
        ConsulterLesTentativesSurCompteInconnu.VueDesTentatives vue = consulter.pendant(EXPLOITATION, null, null,
                Pagination.premiere());

        assertThat(vue.au()).isEqualTo(LocalDate.of(2026, 11, 19));
        assertThat(vue.du()).isEqualTo(LocalDate.of(2026, 10, 21));
        assertThat(vue.fuseau()).isEqualTo("America/Toronto");
        assertThat(demandees.getFirst().debut()).isEqualTo(Instant.parse("2026-10-21T04:00:00Z"));
        assertThat(demandees.getFirst().fin()).isEqualTo(Instant.parse("2026-11-20T04:59:59.999999999Z"));
        assertThat(vue.total()).isEqualTo(26);
        assertThat(vue.pages()).isEqualTo(2);
        assertThat(vue.page()).isZero();
        assertThat(vue.taille()).isEqualTo(25);
        ConsulterLesTentativesSurCompteInconnu.VueTentative tentative = vue.tentatives().getFirst();
        assertThat(tentative.identifiant()).isEqualTo(new UUID(5, 1).toString());
        assertThat(tentative.survenueA()).isEqualTo(TENTATIVE.survenueA());
        assertThat(tentative.empreinte()).isEqualTo("ab".repeat(32));
        assertThat(tentative.voie()).isEqualTo("mot-de-passe");
        assertThat(tentative.repetitions()).isEqualTo(4);
    }

    @Test
    @DisplayName("une période choisie, d'un seul jour ou de 400 jours, se lit; seul le début donné part de lui")
    void periodeChoisie() {
        assertThat(consulter.pendant(EXPLOITATION, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 1),
                new Pagination(1, 10)).du()).isEqualTo(LocalDate.of(2026, 11, 1));
        LocalDate au = LocalDate.of(2026, 11, 19);
        assertThat(consulter.pendant(EXPLOITATION, au.minusDays(399), au, Pagination.premiere()).du())
                .isEqualTo(au.minusDays(399));
        assertThat(consulter.pendant(EXPLOITATION, LocalDate.of(2026, 11, 10), null, Pagination.premiere()).au())
                .isEqualTo(au);
    }

    @Test
    @DisplayName("une période inversée, ou de plus de 400 jours, est refusée sans lire le registre")
    void periodesRefusees() {
        LocalDate au = LocalDate.of(2026, 11, 19);
        Pagination premiere = Pagination.premiere();
        assertThatThrownBy(() -> consulter.pendant(EXPLOITATION, au.plusDays(1), au, premiere))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne peut pas suivre");
        assertThatThrownBy(() -> consulter.pendant(EXPLOITATION, au.minusDays(400), au, premiere))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("400 jours");
        assertThat(demandees).isEmpty();
    }

    @Test
    @DisplayName("refus par défaut : tout rôle d'établissement, même l'administration, est refusé")
    void refusParDefaut() {
        Pagination premiere = Pagination.premiere();
        for (Role role : List.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT)) {
            ContexteAutorisation autre = new ContexteAutorisation("x", ICI, Set.of(), Set.of(role));
            assertThatThrownBy(() -> consulter.pendant(autre, null, null, premiere)).isInstanceOf(AccesRefuse.class);
        }
        assertThat(demandees).isEmpty();
    }

    @Test
    @DisplayName("la lecture laisse sa trace au journal, sous un acte propre")
    void journalisee() throws NoSuchMethodException {
        Journalise trace = ConsulterLesTentativesSurCompteInconnu.class.getMethod("pendant", ContexteAutorisation.class,
                LocalDate.class, LocalDate.class, Pagination.class).getAnnotation(Journalise.class);
        assertThat(trace.value()).isEqualTo(ActeJournalise.CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU);
        assertThat(trace.value().estClinique()).isFalse();
    }
}
