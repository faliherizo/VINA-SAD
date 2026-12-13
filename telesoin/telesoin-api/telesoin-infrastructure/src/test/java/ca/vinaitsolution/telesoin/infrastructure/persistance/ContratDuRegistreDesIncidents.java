package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.IncidentDExploitation;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link JournalDesSignauxDAlerte} et {@link SourceDIncidents} (ADR-0100), exécuté contre chaque
 * réalisation — le double en mémoire et le registre JPA sur PostgreSQL et sur SQL Server : même comportement observable.
 *
 * <p>Rangé avec les essais de l'infrastructure, qui voient le double de l'application : le module de démarrage
 * l'exécute sur PostgreSQL sans emporter les essais de l'application dans ses règles d'architecture.
 *
 * <p>Chaque essai travaille sur ses propres empreintes, à une heure tirée au hasard dans un siècle lointain, et ne
 * juge que les incidents qu'il a créés : la base réelle est partagée par d'autres essais, et un incident jamais
 * rétabli reste « en cours » pour toute période postérieure à son début — c'est la règle, non un accident.
 */
public abstract class ContratDuRegistreDesIncidents {

    protected abstract JournalDesSignauxDAlerte journal();

    protected abstract SourceDIncidents source();

    private final Instant h0 = Instant.parse("2200-01-01T00:00:00Z")
            .plus(ThreadLocalRandom.current().nextLong(0, 500_000), ChronoUnit.HOURS);

    private static EmpreinteDAlerte empreinte() {
        return new EmpreinteDAlerte(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
    }

    private SignalDAlerte signal(EmpreinteDAlerte empreinte, EtatDuSignal etat, long debut, Long fin, long recu) {
        return new SignalDAlerte(empreinte, "TelesoinInstanceInjoignable", GraviteDIncident.P2, etat,
                "Une instance ne répond plus.", h0.plusSeconds(debut),
                Optional.ofNullable(fin).map(h0::plusSeconds), h0.plusSeconds(recu));
    }

    private FenetreTemporelle periode(long debut, long fin) {
        return new FenetreTemporelle(h0.plusSeconds(debut), h0.plusSeconds(fin));
    }

    /** Les incidents de la période qui portent l'une de ces empreintes, dans l'ordre rendu par la source. */
    private List<IncidentDExploitation> lus(FenetreTemporelle periode, EmpreinteDAlerte... empreintes) {
        List<EmpreinteDAlerte> siennes = List.of(empreintes);
        return source().survenusPendant(periode).stream()
                .filter(incident -> siennes.contains(incident.empreinte())).toList();
    }

    @Test
    @DisplayName("un signal nouveau est consigné; le même — empreinte, début, état — ne l'est pas deux fois")
    void idempotence() {
        EmpreinteDAlerte empreinte = empreinte();

        assertThat(journal().consigner(signal(empreinte, EtatDuSignal.DECLENCHE, 0, null, 10))).isTrue();
        assertThat(journal().consigner(signal(empreinte, EtatDuSignal.DECLENCHE, 0, null, 310))).isFalse();
        assertThat(journal().consigner(signal(empreinte, EtatDuSignal.RESOLU, 0, 600L, 610))).isTrue();
        assertThat(journal().consigner(signal(empreinte, EtatDuSignal.RESOLU, 0, 600L, 900))).isFalse();

        List<IncidentDExploitation> incidents = lus(periode(0, 3600), empreinte);
        assertThat(incidents).singleElement().satisfies(incident -> {
            assertThat(incident.empreinte()).isEqualTo(empreinte);
            assertThat(incident.notifications()).isEqualTo(2);
            assertThat(incident.retabliA()).contains(h0.plusSeconds(600));
            assertThat(incident.gravite()).isEqualTo(GraviteDIncident.P2);
            assertThat(incident.alerte()).isEqualTo("TelesoinInstanceInjoignable");
            assertThat(incident.resume()).isEqualTo("Une instance ne répond plus.");
        });
    }

    @Test
    @DisplayName("la période rend les incidents qui y ont eu cours, du plus récent au plus ancien, et eux seuls")
    void periodeDeLecture() {
        EmpreinteDAlerte avant = empreinte();
        EmpreinteDAlerte aCheval = empreinte();
        EmpreinteDAlerte dedans = empreinte();
        EmpreinteDAlerte apres = empreinte();
        journal().consigner(signal(avant, EtatDuSignal.RESOLU, 0, 100L, 100));
        journal().consigner(signal(aCheval, EtatDuSignal.DECLENCHE, 500, null, 500));
        journal().consigner(signal(dedans, EtatDuSignal.DECLENCHE, 1500, null, 1500));
        journal().consigner(signal(dedans, EtatDuSignal.RESOLU, 1500, 1800L, 1800));
        journal().consigner(signal(apres, EtatDuSignal.DECLENCHE, 5000, null, 5000));

        List<IncidentDExploitation> incidents = lus(periode(1000, 4000), avant, aCheval, dedans, apres);

        assertThat(incidents).extracting(IncidentDExploitation::empreinte).containsExactly(dedans, aCheval);
        assertThat(incidents.get(1).estEnCours()).isTrue();
    }

    @Test
    @DisplayName("une alerte revenue après sa résolution est un second incident; les instants se relisent à la "
            + "microseconde")
    void recidiveEtPrecision() {
        EmpreinteDAlerte empreinte = empreinte();
        Instant precis = h0.plusNanos(123_456_000);
        journal().consigner(new SignalDAlerte(empreinte, "A", GraviteDIncident.NON_QUALIFIEE, EtatDuSignal.DECLENCHE,
                "", precis, Optional.empty(), precis));
        journal().consigner(signal(empreinte, EtatDuSignal.DECLENCHE, 7200, null, 7200));

        List<IncidentDExploitation> incidents = lus(periode(0, 10_000), empreinte);

        assertThat(incidents).extracting(IncidentDExploitation::debutA).containsExactly(h0.plusSeconds(7200), precis);
        assertThat(incidents.get(1).gravite()).isEqualTo(GraviteDIncident.NON_QUALIFIEE);
        assertThat(incidents.get(1).resume()).isEmpty();
    }

    @Test
    @DisplayName("une période qui précède le début d'un incident ne le rend pas; la suivante, oui, tant qu'il dure")
    void avantLeDebut() {
        EmpreinteDAlerte empreinte = empreinte();
        journal().consigner(signal(empreinte, EtatDuSignal.DECLENCHE, 3600, null, 3600));

        assertThat(lus(periode(0, 60), empreinte)).isEmpty();
        assertThat(lus(periode(90_000, 90_060), empreinte)).hasSize(1);
    }
}
