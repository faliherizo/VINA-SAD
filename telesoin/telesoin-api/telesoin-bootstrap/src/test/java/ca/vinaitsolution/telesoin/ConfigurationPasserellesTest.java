package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleCourrielSmtp;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleJournalSeul;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Choix de la passerelle d'envoi.
 *
 * <p>Ce qui est éprouvé ici est une règle d'exploitation, non une règle métier : <strong>aucun repli
 * silencieux</strong>. Un établissement qui désigne le courriel sans relais doit voir son
 * application refuser de démarrer, et non se rabattre sur le journal — il croirait notifier ses
 * usagers et ne l'apprendrait qu'en recevant l'appel de quelqu'un qui n'a rien reçu depuis trois
 * semaines.
 */
@DisplayName("Choix de la passerelle d'envoi")
class ConfigurationPasserellesTest {

    private final ConfigurationPasserelles configuration = new ConfigurationPasserelles();

    /** Fournisseur minimal : la configuration n'a besoin que de « ce relais existe-t-il ». */
    private static ObjectProvider<JavaMailSender> fournisseur(JavaMailSender relais) {
        return new ObjectProvider<>() {
            @Override
            public JavaMailSender getObject() {
                return relais;
            }

            @Override
            public JavaMailSender getObject(Object... arguments) {
                return relais;
            }

            @Override
            public JavaMailSender getIfAvailable() {
                return relais;
            }

            @Override
            public JavaMailSender getIfUnique() {
                return relais;
            }
        };
    }

    @Test
    @DisplayName("sans canal désigné, le journal seul — qui ne prétend pas notifier")
    void defautJournalSeul() {
        PasserelleDEnvoi passerelle =
                configuration.passerelleDEnvoi("aucun", "", fournisseur(null));

        assertThat(passerelle).isInstanceOf(PasserelleJournalSeul.class);
        assertThat(passerelle.estDisponible()).isFalse();
        assertThat(passerelle.canal()).isEqualTo(CanalCommunication.COURRIEL);
    }

    @Test
    @DisplayName("le courriel désigné et configuré donne la passerelle SMTP")
    void courrielConfigure() {
        PasserelleDEnvoi passerelle = configuration.passerelleDEnvoi("courriel",
                "telesoin@sq-cn.ca", fournisseur(new JavaMailSenderImpl()));

        assertThat(passerelle).isInstanceOf(PasserelleCourrielSmtp.class);
        assertThat(passerelle.estDisponible()).isTrue();
    }

    @Test
    @DisplayName("le courriel désigné sans relais fait échouer le démarrage, sans repli")
    void relaisManquant() {
        assertThatThrownBy(() -> configuration.passerelleDEnvoi("courriel", "telesoin@sq-cn.ca",
                fournisseur(null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("spring.mail.host")
                .hasMessageContaining("Aucun repli silencieux");
    }

    @Test
    @DisplayName("le courriel désigné sans adresse d'expédition échoue de même")
    void expediteurManquant() {
        // Un courriel sans expéditeur est refusé par la plupart des relais, et l'échec surviendrait
        // au premier message plutôt qu'au démarrage — c'est-à-dire à l'aube, sans personne pour le
        // voir.
        assertThatThrownBy(() -> configuration.passerelleDEnvoi("courriel", "  ",
                fournisseur(new JavaMailSenderImpl())))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("le nom du canal tolère la casse et les espaces, non l'à-peu-près")
    void nomDuCanal() {
        // « Courriel » et « courriel » désignent la même chose ; « courriels » ne désigne rien, et
        // retomber sur le journal est alors le bon comportement — visible, puisqu'il se déclare
        // indisponible.
        assertThat(configuration.passerelleDEnvoi("  Courriel ", "telesoin@sq-cn.ca",
                fournisseur(new JavaMailSenderImpl()))).isInstanceOf(PasserelleCourrielSmtp.class);
        assertThat(configuration.passerelleDEnvoi("courriels", "telesoin@sq-cn.ca",
                fournisseur(new JavaMailSenderImpl()))).isInstanceOf(PasserelleJournalSeul.class);
    }

    @Test
    @DisplayName("le courrier des partenaires suit le même canal : indisponible sans courriel, SMTP sinon (8.6)")
    void courrierDesPartenaires() {
        assertThat(configuration.courrierDesPartenaires("aucun", "telesoin@sq-cn.ca",
                fournisseur(new JavaMailSenderImpl())).estDisponible()).isFalse();
        assertThat(configuration.courrierDesPartenaires("courriel", "telesoin@sq-cn.ca",
                fournisseur(new JavaMailSenderImpl())).estDisponible()).isTrue();
        assertThat(configuration.courrierDesPartenaires("courriel", "telesoin@sq-cn.ca", fournisseur(null))
                .estDisponible()).isFalse();
    }
}
