package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.PlateformeVhpEnMemoire;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("État des modules VHP, gardé brièvement (US-639)")
class EtatDesModulesVhpEnCacheTest {

    private static final LocataireVhp TENANT = new LocataireVhp(UUID.randomUUID());
    private static final Instant T0 = Instant.parse("2026-12-15T09:00:00Z");

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();
    private final Clock horloge = mock(Clock.class);

    private EtatDesModulesVhp cache(Duration duree) {
        a(0);
        return new EtatDesModulesVhpEnCache(plateforme, horloge, duree);
    }

    private void a(long secondes) {
        when(horloge.instant()).thenReturn(T0.plusSeconds(secondes));
    }

    @Test
    @DisplayName("un état connu se garde une minute, puis se relit : la désactivation prend alors effet")
    void etatConnu() {
        EtatDesModulesVhp cache = cache(Duration.ofMinutes(1));
        plateforme.activer(TENANT);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);
        plateforme.desactiver(TENANT);

        a(59);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);
        assertThat(plateforme.lectures()).isEqualTo(1);
        a(60);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.INACTIF);
    }

    @Test
    @DisplayName("une panne ne prolonge pas un état échu; elle se garde dix secondes, puis l'accès revient")
    void panne() {
        EtatDesModulesVhp cache = cache(Duration.ofMinutes(1));
        plateforme.activer(TENANT);
        cache.etat(TENANT);
        plateforme.enPanne(true);

        a(60);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.INVERIFIABLE);
        plateforme.enPanne(false);
        a(69);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.INVERIFIABLE);
        a(70);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);
    }

    @Test
    @DisplayName("une durée réglée sous dix secondes vaut aussi pour une panne")
    void dureeCourte() {
        EtatDesModulesVhp cache = cache(Duration.ofSeconds(2));
        plateforme.enPanne(true);
        cache.etat(TENANT);
        plateforme.enPanne(false);

        a(2);
        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.INACTIF);
    }

    @Test
    @DisplayName("chaque tenant a son propre état")
    void parTenant() {
        EtatDesModulesVhp cache = cache(Duration.ofMinutes(1));
        plateforme.activer(TENANT);

        assertThat(cache.etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);
        assertThat(cache.etat(new LocataireVhp(UUID.randomUUID()))).isEqualTo(EtatDuModuleVhp.INACTIF);
    }

    @Test
    @DisplayName("des requêtes simultanées ne font qu'une lecture")
    void uneSeuleLecture() throws Exception {
        a(0);
        AtomicInteger lectures = new AtomicInteger();
        CountDownLatch depart = new CountDownLatch(1);
        EtatDesModulesVhp cache = new EtatDesModulesVhpEnCache(locataire -> {
            lectures.incrementAndGet();
            return EtatDuModuleVhp.ACTIF;
        }, horloge, Duration.ofMinutes(1));
        Callable<EtatDuModuleVhp> requete = () -> {
            depart.await();
            return cache.etat(TENANT);
        };
        try (ExecutorService fils = Executors.newFixedThreadPool(8)) {
            var reponses = List.of(fils.submit(requete), fils.submit(requete), fils.submit(requete),
                    fils.submit(requete), fils.submit(requete), fils.submit(requete));
            depart.countDown();
            for (var reponse : reponses) {
                assertThat(reponse.get()).isEqualTo(EtatDuModuleVhp.ACTIF);
            }
        }
        assertThat(lectures).hasValue(1);
    }
}
