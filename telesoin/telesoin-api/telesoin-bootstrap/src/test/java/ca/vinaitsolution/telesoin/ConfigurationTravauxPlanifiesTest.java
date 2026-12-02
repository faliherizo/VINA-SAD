package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** US-586 (ADR-0187) — jours fériés du préavis, et courrier des avis selon le canal configuré. */
@DisplayName("Configuration des travaux planifiés (US-586)")
class ConfigurationTravauxPlanifiesTest {

    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");
    private final ConfigurationTravauxPlanifies configuration = new ConfigurationTravauxPlanifies();

    @Test
    @DisplayName("les jours fériés se lisent d'une liste séparée par des virgules; une liste vide n'en donne aucun")
    void joursFeries() {
        assertThat(ConfigurationTravauxPlanifies.jours(" 2027-06-24, ,2027-07-01 "))
                .containsExactlyInAnyOrder(LocalDate.parse("2027-06-24"), LocalDate.parse("2027-07-01"));
        assertThat(configuration.politiqueDesTravaux(MONTREAL, "").calendrier().joursFeries()).isEmpty();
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
