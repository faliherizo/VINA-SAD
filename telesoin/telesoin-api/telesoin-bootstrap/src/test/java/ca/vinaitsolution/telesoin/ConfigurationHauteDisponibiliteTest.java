package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.debit.CompteurDeTentativesParQuota;
import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.analytique.EchecsDuFluxEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.debit.CompteurParFenetreEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.debit.ReglesDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.journal.EmpreinteSha256;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurDeDebitRepository;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurParFenetreJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxRepository;
import ca.vinaitsolution.telesoin.infrastructure.securite.CompteurDeTentativesEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.ValiditeDesSessionsDuConteneur;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.session.MapSession;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.transaction.PlatformTransactionManager;

/** Câblage de la haute disponibilité (Devis 17.5, 19.2; ADR-0049). */
@DisplayName("Câblage de la haute disponibilité")
class ConfigurationHauteDisponibiliteTest {

    private final ConfigurationHauteDisponibilite configuration = new ConfigurationHauteDisponibilite();

    @Test
    @DisplayName("les quotas suivent les propriétés, et refusent une valeur absurde au démarrage")
    void quotas() {
        ReglesDeQuota regles = configuration.reglesDeQuota(1200, 600, 60);

        assertThat(regles.parCompte().limite()).isEqualTo(1200);
        assertThat(regles.parAdresse().limite()).isEqualTo(600);
        assertThat(regles.parAdresse().duree()).isEqualTo(Duration.ofMinutes(1));
        assertThatThrownBy(() -> configuration.reglesDeQuota(0, 600, 60)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le compteur et le frein des tentatives sont partagés ou propres à l'instance, selon la configuration")
    void compteurs() {
        ConsommerUnQuota quotas = configuration.consommerUnQuota(configuration.compteurDeLInstance(),
                new EmpreinteSha256(), Clock.systemUTC());

        assertThat(configuration.compteurDeLInstance()).isInstanceOf(CompteurParFenetreEnMemoire.class);
        assertThat(configuration.compteurPartage(mock(CompteurDeDebitRepository.class),
                mock(PlatformTransactionManager.class))).isInstanceOf(CompteurParFenetreJpa.class);
        assertThat(configuration.tentativesPartagees(quotas)).isInstanceOf(CompteurDeTentativesParQuota.class);
        assertThat(configuration.tentativesDeLInstance(Clock.systemUTC()))
                .isInstanceOf(CompteurDeTentativesEnMemoire.class);
        assertThat(configuration.ecritureDesAttributsDeSession(new DialectePostgres())).isNotNull();
        assertThat(configuration.verrouDesTachesPlanifiees(new JdbcTemplate(mock(DataSource.class)))).isNotNull();
    }

    @Test
    @DisplayName("les échecs du flux analytique sont partagés ou propres à l'instance, selon la configuration (ADR-0210)")
    void echecsDuFlux() {
        assertThat(configuration.echecsDuFluxPartages(mock(EchecsDuFluxRepository.class))).isInstanceOf(EchecsDuFluxJpa.class);
        assertThat(configuration.echecsDuFluxDeLInstance()).isInstanceOf(EchecsDuFluxEnMemoire.class);
    }

    @Test
    @DisplayName("la validité des sessions temps réel se demande au magasin partagé quand il existe, au conteneur sinon")
    @SuppressWarnings("unchecked")
    void validiteDesSessions() {
        ObjectProvider<SessionRepository<? extends Session>> aucun = mock(ObjectProvider.class);
        ObjectProvider<SessionRepository<? extends Session>> partage = mock(ObjectProvider.class);
        SessionRepository<MapSession> magasin = mock(SessionRepository.class);
        when(partage.getIfAvailable()).thenReturn((SessionRepository) magasin);

        assertThat(configuration.validiteDesSessions(aucun)).isInstanceOf(ValiditeDesSessionsDuConteneur.class);
        assertThat(configuration.validiteDesSessions(partage)).isInstanceOf(ValiditeDesSessionsPartagees.class);
    }

    @Test
    @DisplayName("une session partagée effacée ou expirée n'est plus en cours; présente et fraîche, elle l'est")
    @SuppressWarnings("unchecked")
    void sessionsPartagees() {
        SessionRepository<MapSession> magasin = mock(SessionRepository.class);
        ValiditeDesSessionsPartagees validite = new ValiditeDesSessionsPartagees(magasin);
        HttpSession copie = new MockHttpSession(null, "s-1");
        MapSession fraiche = new MapSession("s-1");
        MapSession expiree = new MapSession("s-1");
        expiree.setMaxInactiveInterval(Duration.ofSeconds(1));
        expiree.setLastAccessedTime(Instant.now().minus(Duration.ofHours(1)));

        assertThat(validite.enCours(copie, Instant.now())).as("effacée par une autre instance").isFalse();
        when(magasin.findById("s-1")).thenReturn(expiree);
        assertThat(validite.enCours(copie, Instant.now())).isFalse();
        when(magasin.findById("s-1")).thenReturn(fraiche);
        assertThat(validite.enCours(copie, Instant.now())).isTrue();
    }

    @Test
    @DisplayName("l'ordonnanceur des compteurs oublie les fenêtres closes")
    void ordonnanceur() {
        ConsommerUnQuota quotas = mock(ConsommerUnQuota.class);

        new OrdonnanceurDesCompteursDeDebit(quotas).oublierLesFenetresCloses();

        verify(quotas).oublierLesFenetresCloses();
    }
}
