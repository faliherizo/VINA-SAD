package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.communication.CourrierDesPartenairesSmtp;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleCourrielSmtp;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleJournalSeul;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Choix de la passerelle d'envoi externe.
 *
 * <p>Le <strong>journal seul est le défaut</strong>, et il se déclare indisponible : un déploiement
 * sans relais ne prétend pas notifier. C'est l'inverse du défaut d'origine, où le drapeau
 * « remis » était posé à vrai d'avance et où la plateforme affirmait que tout arrivait alors que
 * rien ne partait.
 *
 * <p>Le courriel s'active en désignant le canal <em>et</em> en configurant un relais SMTP. Si l'un
 * manque, le démarrage échoue : un repli silencieux sur le journal ferait croire à un établissement
 * qu'il notifie ses usagers, et il ne s'en apercevrait qu'en recevant l'appel de quelqu'un qui n'a
 * rien reçu depuis trois semaines.
 *
 * <p>SMS et téléphonie supposent un contrat avec un opérateur, que l'avis n'arrête pas. Ils se
 * brancheront sur ce même port : seule une classe s'ajoutera, et cette configuration gagnera une
 * branche. Rien du domaine ni de la couche application ne bougera — c'est ce que l'architecture
 * hexagonale achète, et le seul moment où on peut le vérifier est celui-ci.
 */
@Configuration
public class ConfigurationPasserelles {

    @Bean
    public PasserelleDEnvoi passerelleDEnvoi(
            @Value("${telesoin.notifications.canal:aucun}") String canal,
            @Value("${telesoin.notifications.expediteur:}") String expediteur,
            ObjectProvider<JavaMailSender> relais) {

        if (!"courriel".equalsIgnoreCase(canal.strip())) {
            return new PasserelleJournalSeul(CanalCommunication.COURRIEL);
        }

        JavaMailSender relaisConfigure = relais.getIfAvailable();
        if (relaisConfigure == null || expediteur == null || expediteur.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.notifications.canal=courriel exige un relais SMTP "
                            + "(spring.mail.host) et une adresse d'expédition "
                            + "(telesoin.notifications.expediteur). Aucun repli silencieux : un "
                            + "établissement qui croit notifier ses usagers ne doit pas l'apprendre "
                            + "par un appel.");
        }
        return new PasserelleCourrielSmtp(relaisConfigure, expediteur);
    }

    /**
     * Le courrier des invitations au portail partenaire (critère 8.6, ADR-0059), sur le même relais que les
     * usagers. Sans canal « courriel », il se dit indisponible : rien n'est tenté ni consigné.
     */
    @Bean
    public CourrierDesPartenaires courrierDesPartenaires(
            @Value("${telesoin.notifications.canal:aucun}") String canal,
            @Value("${telesoin.notifications.expediteur:}") String expediteur,
            ObjectProvider<JavaMailSender> relais) {
        if (!"courriel".equalsIgnoreCase(canal.strip())) {
            return new CourrierDesPartenairesSmtp(null, null);
        }
        return new CourrierDesPartenairesSmtp(relais.getIfAvailable(), expediteur);
    }
}
