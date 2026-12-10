package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 6.6 (ADR-0207) : le tracé de la route exécutée ne se recueille que si l'établissement l'a allumé, minimisé,
 * rangé au jour de la tournée, et oublié au terme de la conservation. Aujourd'hui : mardi 24 novembre 2026, 15 h à
 * Toronto.
 */
@DisplayName("Recueil du tracé de la route exécutée (critère 6.6, ADR-0207)")
class RecueillirLaTraceExecuteeTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-24T20:00:00Z");
    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT, TORONTO);

    private final RoutesEnMemoire.TracesExecutees traces = new RoutesEnMemoire.TracesExecutees();
    private ReglesDeLaTraceExecutee reglage = new ReglesDeLaTraceExecutee(true, 3, 50);
    private final RecueillirLaTraceExecutee recueillir = new RecueillirLaTraceExecutee(traces, CALENDRIER,
            etablissement -> reglage);

    private static ContexteAutorisation intervenante(String... permissions) {
        return new ContexteAutorisation("inf.a", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT), Set.of(permissions));
    }

    private static ContexteAutorisation autorisee() {
        return intervenante(SynchroniserLesSaisies.SYNCHRONISER);
    }

    /** Un relevé, en heure de Toronto, ce jour-là. */
    private static TraceExecutee.Releve releve(LocalDate jour, int heure, int minute, double latitude) {
        return new TraceExecutee.Releve(jour.atTime(heure, minute).atZone(TORONTO).toInstant(), latitude, -68.523,
                10);
    }

    @Test
    @DisplayName("éteint, l'envoi est refusé et rien n'est gardé")
    void eteint() {
        reglage = ReglesDeLaTraceExecutee.eteinte();
        List<TraceExecutee.Releve> lot = List.of(releve(MARDI, 9, 0, 48.4489));
        ContexteAutorisation inf = autorisee();

        assertThatThrownBy(() -> recueillir.recueillir(inf, lot)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ne recueille pas le tracé");
        assertThat(traces.de(inf, "inf.a", MARDI)).isEmpty();
    }

    @Test
    @DisplayName("allumé, les positions de la personne se gardent minimisées, au jour de la tournée; un renvoi n'ajoute rien")
    void allume() {
        List<TraceExecutee.Releve> lot = List.of(releve(MARDI, 9, 0, 48.4489), releve(MARDI, 9, 1, 48.44891),
                releve(MARDI, 9, 30, 48.4300), new TraceExecutee.Releve(MAINTENANT.minusSeconds(60), 48.43, -68.54,
                        900));

        assertThat(recueillir.recueillir(autorisee(), lot))
                .isEqualTo(new RecueillirLaTraceExecutee.VueRecueil(4, 2));
        List<PositionDeTrace> gardees = traces.de(autorisee(), "inf.a", MARDI);
        assertThat(gardees).extracting(PositionDeTrace::releveeA).containsExactly(
                MARDI.atTime(9, 0).atZone(TORONTO).toInstant(), MARDI.atTime(9, 30).atZone(TORONTO).toInstant());
        assertThat(gardees.getFirst().point())
                .isEqualTo(TraceExecutee.surLaGrille(48.4489, -68.523, 50));

        assertThat(recueillir.recueillir(autorisee(), lot).conservees()).as("renvoi sans effet").isZero();
    }

    @Test
    @DisplayName("un relevé daté dans l'avenir ou d'un jour hors de la conservation est écarté; les jours passés s'oublient")
    void horsConservation() {
        traces.ajouter(autorisee(), "inf.b", MARDI.minusDays(5), List.of(new PositionDeTrace(
                MARDI.minusDays(5).atTime(9, 0).atZone(TORONTO).toInstant(),
                TraceExecutee.surLaGrille(48.4489, -68.523, 50))));
        List<TraceExecutee.Releve> lot = new ArrayList<>(List.of(releve(MARDI.minusDays(3), 9, 0, 48.4489),
                releve(MARDI.minusDays(2), 9, 0, 48.4489), new TraceExecutee.Releve(MAINTENANT.plusSeconds(600),
                        48.4489, -68.523, 10), new TraceExecutee.Releve(MAINTENANT.plusSeconds(240), 48.4489,
                        -68.523, 10)));
        lot.add(null);

        assertThat(recueillir.recueillir(autorisee(), lot).conservees()).isEqualTo(2);
        assertThat(traces.de(autorisee(), "inf.a", MARDI.minusDays(3))).isEmpty();
        assertThat(traces.de(autorisee(), "inf.a", MARDI.minusDays(2))).hasSize(1);
        assertThat(traces.de(autorisee(), "inf.a", MARDI)).as("dérive d'horloge tolérée : cinq minutes")
                .hasSize(1);
        assertThat(traces.de(autorisee(), "inf.b", MARDI.minusDays(5))).as("oublié au-delà de trois jours").isEmpty();
    }

    @Test
    @DisplayName("refuse sans la permission de synchroniser, et un lot vide ou démesuré")
    void refus() {
        List<TraceExecutee.Releve> un = List.of(releve(MARDI, 9, 0, 48.4489));
        ContexteAutorisation sansPermission = intervenante();
        ContexteAutorisation inf = autorisee();
        List<TraceExecutee.Releve> demesure = Collections.nCopies(
                RecueillirLaTraceExecutee.POSITIONS_PAR_LOT_MAXIMUM + 1, un.getFirst());

        assertThatThrownBy(() -> recueillir.recueillir(sansPermission, un)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> recueillir.recueillir(inf, List.of())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("de 1 à 2000 positions");
        assertThatThrownBy(() -> recueillir.recueillir(inf, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> recueillir.recueillir(inf, demesure)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le réglage se lit dans les paramètres en vigueur du module « terrain »")
    void reglageDuModule() {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                ReglesDeLaTourneeDeLEtablissement.MODULE, "1", Set.of(), Set.of("tournee"), false).avecParametres(
                ChampDeConfiguration.booleen(ReglesDeLaTourneeDeLEtablissement.TRACE_EXECUTEE, false),
                ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.TRACE_CONSERVATION, 1, 90, 30),
                ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.TRACE_PAS, 50, 1000, 50))));
        Clock horloge = Clock.fixed(MAINTENANT, TORONTO);
        ParametresDEssai fixes = new ParametresDEssai(horloge).avec(ICI, ReglesDeLaTourneeDeLEtablissement.MODULE,
                ReglesDeLaTourneeDeLEtablissement.TRACE_EXECUTEE, "true");

        assertThat(ReglesDeLaTourneeDeLEtablissement.traceSelon(new ParametresDEtablissement(catalogue, fixes,
                horloge)).apply(ICI)).isEqualTo(new ReglesDeLaTraceExecutee(true, 30, 50));
        assertThat(ReglesDeLaTourneeDeLEtablissement.traceSelon(new ParametresDEtablissement(catalogue,
                new ParametresDEssai(horloge), horloge)).apply(ICI)).isEqualTo(ReglesDeLaTraceExecutee.eteinte());
    }
}
