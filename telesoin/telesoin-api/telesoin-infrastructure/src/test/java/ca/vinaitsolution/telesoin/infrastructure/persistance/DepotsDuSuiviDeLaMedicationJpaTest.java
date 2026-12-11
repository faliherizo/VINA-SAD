package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Seul un refus d'index unique devient un refus métier (ADR-0229) : une clé étrangère manquante est une erreur de
 * programmation, qui remonte telle quelle. La traduction de l'unicité, elle, est éprouvée sur les deux SGBD par
 * {@code ContratDuDepotDuSuiviDeLaMedication}.
 */
@DisplayName("Dépôts JPA du suivi de la médication : un refus autre que l'unicité remonte tel quel")
class DepotsDuSuiviDeLaMedicationJpaTest {

    private static final Instant LE = Instant.parse("2026-12-01T14:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("T-SUIVI");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final DataIntegrityViolationException CLE_ETRANGERE =
            new DataIntegrityViolationException("clé étrangère", new SQLException("absente", "23503"));

    @Test
    @DisplayName("une administration qui cite un médicament absent remonte le refus d'intégrité")
    void administrationSansMedicament() {
        AdministrationsDeMedicamentRepository administrations = mock(AdministrationsDeMedicamentRepository.class);
        when(administrations.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        AdministrationDeMedicament administration = new AdministrationDeMedicament(UUID.randomUUID(),
                new AdministrationDeMedicament.Visee(USAGER, ICI, UUID.randomUUID()),
                new AdministrationDeMedicament.Geste(IssueDAdministration.PREVUE, Optional.of(LE), Optional.empty(),
                        Optional.of("1 comprimé"), new IdentifiantValeur(UUID.randomUUID()), Optional.empty()),
                new AdministrationDeMedicament.Consignation("inf.annie", LE), Optional.empty(), Optional.empty());

        assertThatThrownBy(() -> new DepotAdministrationsDeMedicamentJpa(administrations).consigner(administration))
                .isSameAs(CLE_ETRANGERE);
    }

    @Test
    @DisplayName("une observation qui cite une adhésion absente remonte le refus d'intégrité")
    void observationSansAdhesion() {
        ObservationsDeLaMedicationRepository observations = mock(ObservationsDeLaMedicationRepository.class);
        when(observations.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        ObservationDeLaMedication observation = new ObservationDeLaMedication(UUID.randomUUID(),
                new ObservationDeLaMedication.Sujet(USAGER, ICI, Optional.empty()),
                new ObservationDeLaMedication.Constat(LE, new IdentifiantValeur(UUID.randomUUID()), Optional.empty(),
                        Optional.empty(), Optional.empty()),
                new ObservationDeLaMedication.Suites(Optional.empty(), Optional.empty()),
                new ObservationDeLaMedication.Consignation("inf.annie", LE), Optional.empty());

        assertThatThrownBy(() -> new DepotObservationsDeLaMedicationJpa(observations).consigner(observation))
                .isSameAs(CLE_ETRANGERE);
    }
}
