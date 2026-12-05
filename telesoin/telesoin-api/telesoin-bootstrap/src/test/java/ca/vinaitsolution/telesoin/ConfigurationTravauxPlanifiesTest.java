package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** US-586 (ADR-0187, ADR-0192) — jours fériés du préavis, et courrier des avis selon le canal configuré. */
@DisplayName("Configuration des travaux planifiés (US-586)")
class ConfigurationTravauxPlanifiesTest {

    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");
    private final ConfigurationTravauxPlanifies configuration = new ConfigurationTravauxPlanifies();

    @Test
    @DisplayName("le préavis saute les jours fériés de la liste que l'exploitation tient (ADR-0192)")
    void joursFeries() {
        JoursFeries feries = JoursFeries.parmi(Set.of(LocalDate.parse("2027-06-24")));
        assertThat(configuration.politiqueDesTravaux(MONTREAL, feries).calendrier().joursFeries()).isSameAs(feries);
    }

    @Test
    @DisplayName("sans canal « courriel », le courrier se dit indisponible; avec lui, il emprunte le relais")
    void courrier() {
        StaticListableBeanFactory fabrique = new StaticListableBeanFactory();
        fabrique.addBean("relais", new JavaMailSenderImpl());
        ObjectProvider<JavaMailSender> relais = fabrique.getBeanProvider(JavaMailSender.class);

        CourrierDesTravaux sansCanal = configuration.courrierDesTravaux("aucun", "telesoin@vina.ca", MONTREAL, relais);
        assertThat(sansCanal.estDisponible()).isFalse();
        CourrierDesTravaux avecCanal = configuration.courrierDesTravaux(" Courriel ", "telesoin@vina.ca", MONTREAL,
                relais);
        assertThat(avecCanal.estDisponible()).isTrue();
    }
}
