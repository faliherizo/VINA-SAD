package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plateforme.VerifierLEnvironnementDeLaBase;
import ca.vinaitsolution.telesoin.domain.plateforme.BaseDeProductionHorsDeLaProduction;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnementInconnue;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Devis 16.12 (ADR-0086) : la garde lit la nature déclarée par la configuration, et laisse le refus de la vérification
 * interrompre le démarrage.
 */
@DisplayName("Garde de l'environnement au démarrage (Devis 16.12)")
class GardeDeLEnvironnementTest {

    private static final Instant LE = Instant.parse("2027-03-02T17:00:00Z");

    private final DepotEmpreinteDEnvironnement depot = mock(DepotEmpreinteDEnvironnement.class);
    private final ConfigurationDeLEnvironnement configuration = new ConfigurationDeLEnvironnement();
    private final VerifierLEnvironnementDeLaBase verifier = configuration.verifierLEnvironnementDeLaBase(depot,
            Clock.fixed(LE, ZoneOffset.UTC));

    private static EmpreinteDEnvironnement empreinte(NatureDEnvironnement nature) {
        return new EmpreinteDEnvironnement(nature, new UUID(16, 12), LE, "premier démarrage");
    }

    @Test
    @DisplayName("une base en attente est estampillée à la nature déclarée, et le démarrage continue")
    void estampille() {
        when(depot.lire()).thenReturn(Optional.empty());
        when(depot.estampiller(any())).thenAnswer(appel -> appel.getArgument(0));

        assertThatCode(() -> configuration.gardeDeLEnvironnement(verifier, "Recette").afterSingletonsInstantiated())
                .doesNotThrowAnyException();
        verify(depot).estampiller(org.mockito.ArgumentMatchers.argThat(
                proposee -> proposee.nature() == NatureDEnvironnement.TEST && proposee.estampilleeLe().equals(LE)));
    }

    @Test
    @DisplayName("une base de même nature est admise sans être réécrite")
    void admet() {
        when(depot.lire()).thenReturn(Optional.of(empreinte(NatureDEnvironnement.PRODUCTION)));

        assertThatCode(() -> new GardeDeLEnvironnement(verifier, "production").afterSingletonsInstantiated())
                .doesNotThrowAnyException();
        verify(depot, never()).estampiller(any());
    }

    @Test
    @DisplayName("une base de production sous une instance de formation interrompt le démarrage")
    void refuse() {
        when(depot.lire()).thenReturn(Optional.of(empreinte(NatureDEnvironnement.PRODUCTION)));

        assertThatThrownBy(() -> new GardeDeLEnvironnement(verifier, "formation").afterSingletonsInstantiated())
                .isInstanceOf(BaseDeProductionHorsDeLaProduction.class);
    }

    @Test
    @DisplayName("une nature mal écrite interrompt le démarrage avant toute lecture de la base")
    void natureInconnue() {
        assertThatThrownBy(() -> new GardeDeLEnvironnement(verifier, "prod").afterSingletonsInstantiated())
                .isInstanceOf(NatureDEnvironnementInconnue.class);
        verify(depot, never()).lire();
    }
}
