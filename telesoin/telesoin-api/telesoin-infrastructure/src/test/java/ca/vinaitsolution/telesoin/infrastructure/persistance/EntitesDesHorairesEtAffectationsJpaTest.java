package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Identifiants, clé composite et chemin d'erreur des dépôts JPA du lot h-4 (US-609-h4, ADR-0229) que les SGBD ne
 * provoquent pas à la demande : l'identifiant que Spring Data voit est celui de la clé primaire; la clé d'un programme
 * d'usager vaut par ses seules composantes; seul un refus d'index unique devient le refus métier des heures autorisées,
 * une clé étrangère manquante remonte telle quelle. La relecture, les factories et le refus d'unicité eux-mêmes sont
 * éprouvés par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA des horaires et des affectations : identifiant, clé composite, refus autres que l'unicité")
class EntitesDesHorairesEtAffectationsJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();

    private static <T> T avec(T ligne, String nom, Object valeur) throws ReflectiveOperationException {
        Field champ = ligne.getClass().getDeclaredField(nom);
        champ.setAccessible(true);
        champ.set(ligne, valeur);
        return ligne;
    }

    @Test
    @DisplayName("chaque entité à identifiant simple rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        assertThat(avec(new AbsenceDIntervenantJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ExceptionDHoraireJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new PlageDExceptionDHoraireJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new HoraireTypeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new QuartDHoraireTypeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new PauseDHoraireTypeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new SecteurDHoraireTypeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new AttributionDeCasJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new FinDAttributionDeCasJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new AutorisationDHeuresJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new AvisDAffectationJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new CompetenceDIntervenantJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new SuspensionDeServicesJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RepriseDeServicesJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new OccurrenceSuspendueJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new TransfertDeChargeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ElementTransfereJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new JustificationDEcartJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RattachementDeLUsagerJpa(), "usagerId", UN).getId()).isEqualTo(UN);
        assertThat(new PriseDeConnaissanceDAvisJpa()).isNotNull();
    }

    @Test
    @DisplayName("la clé d'un programme d'usager vaut par son usager et son programme")
    void cleDUnProgramme() {
        ProgrammeDeLUsagerJpa.Cle cle = new ProgrammeDeLUsagerJpa.Cle(UN, DEUX);

        assertThat(cle).isEqualTo(new ProgrammeDeLUsagerJpa.Cle(UN, DEUX))
                .hasSameHashCodeAs(new ProgrammeDeLUsagerJpa.Cle(UN, DEUX))
                .isNotEqualTo(new ProgrammeDeLUsagerJpa.Cle(DEUX, DEUX))
                .isNotEqualTo(new ProgrammeDeLUsagerJpa.Cle(UN, UN))
                .isNotEqualTo(new ProgrammeDeLUsagerJpa.Cle()).isNotEqualTo(UN);
        assertThat(new ProgrammeDeLUsagerJpa(UN, "T-H4", DEUX).getId()).isEqualTo(cle);
    }

    @Test
    @DisplayName("heures autorisées : une autorisation qui cite un service absent remonte le refus d'intégrité")
    void autorisationSansService() {
        DataIntegrityViolationException cleEtrangere =
                new DataIntegrityViolationException("clé étrangère", new SQLException("absente", "23503"));
        AutorisationsDHeuresRepository repository = mock(AutorisationsDHeuresRepository.class);
        when(repository.saveAndFlush(any())).thenThrow(cleEtrangere);
        AutorisationDHeures autorisation = new AutorisationDHeures(UUID.randomUUID(),
                new IdentifiantUsager(UN), new IdentifiantEtablissement("T-H4"), new AutorisationDHeures.Termes(
                new AutorisationDHeures.HeuresParPeriode(new BigDecimal("12"), Periodicite.SEMAINE),
                new AutorisationDHeures.Validite(LocalDate.of(2026, 11, 2), Optional.empty()),
                new AutorisationDHeures.Visee(new IdentifiantValeur(DEUX), Optional.empty())),
                new AutorisationDHeures.Decision(LocalDate.of(2026, 11, 2), Optional.empty(), "inf.roy",
                        Instant.parse("2026-11-02T14:00:00Z")), Optional.empty());

        assertThatThrownBy(() -> new DepotAutorisationsDHeuresJpa(repository).autoriser(autorisation))
                .isSameAs(cleEtrangere);
    }
}
