package ca.vinaitsolution.telesoin.application.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.Justification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.Signature;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.6 (ADR-0070) : l'exécution réelle d'une visite est celle de son service rendu confirmé. */
@DisplayName("Exécution des visites lue dans les services rendus (critère 6.6)")
class ExecutionDesVisitesParLesServicesRendusTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(5, 1));
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private final ServicesRendusEnMemoire.Services services = new ServicesRendusEnMemoire.Services();
    private final ExecutionDesVisitesParLesServicesRendus executions =
            new ExecutionDesVisitesParLesServicesRendus(services);

    private UUID confirmer(ConstatDuService constat) {
        UUID occurrence = UUID.randomUUID();
        services.confirmer(ServiceRendu.confirmer(new ServiceRendu.Entete(UUID.randomUUID(), ICI, occurrence,
                UUID.randomUUID(), new IdentifiantEquipe(UUID.randomUUID()), Optional.empty()),
                new VersionDuServiceRendu(UUID.randomUUID(), 1, constat, new Signature("inf.a",
                        NEUF_HEURES.plusSeconds(7200), ModeDeConfirmation.PAR_L_INTERVENANT, Optional.empty()),
                        Optional.empty())));
        return occurrence;
    }

    @Test
    @DisplayName("une visite réalisée donne son début et sa fin; non réalisée ou non confirmée, elle est absente")
    void lire() {
        Intervalle periode = new Intervalle(NEUF_HEURES, NEUF_HEURES.plusSeconds(2700));
        UUID realisee = confirmer(new ConstatDuService(new Statut(new IdentifiantValeur(new UUID(6, 1)),
                NatureDeRealisation.REALISE), SOINS, Optional.of(new Realisation(periode, Duration.ofMinutes(45),
                "Domicile", Set.of())), Optional.empty()));
        UUID nonRealisee = confirmer(new ConstatDuService(new Statut(new IdentifiantValeur(new UUID(6, 2)),
                NatureDeRealisation.NON_REALISE), SOINS, Optional.empty(), Optional.of(new Justification(
                new IdentifiantValeur(new UUID(7, 1)), Optional.empty()))));
        UUID nonConfirmee = UUID.randomUUID();

        assertThat(executions.de(pilote, List.of(realisee, nonRealisee, nonConfirmee)))
                .containsOnlyKeys(realisee).containsEntry(realisee, periode);
        assertThat(executions.de(pilote, List.of())).isEmpty();
    }
}
