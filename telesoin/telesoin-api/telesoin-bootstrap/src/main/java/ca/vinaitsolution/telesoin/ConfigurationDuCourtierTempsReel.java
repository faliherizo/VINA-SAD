package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.persistance.PresencesTempsReelRepository;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.CourtierDesDiffusions;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.CourtierEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisVersUnCourtierExterne;
import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Le courtier des diffusions temps réel (ADR-0131) : en mémoire sans hôte ({@code telesoin.tempsreel.courtier.hote}
 * vide), relais STOMP vers le courtier externe partagé par les instances sinon.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ConfigurationDuCourtierTempsReel.CourtierTempsReel.class)
public class ConfigurationDuCourtierTempsReel {

    /**
     * L'accès au courtier externe tel que la configuration le donne. {@code autorite} : fichier PEM de l'autorité
     * des liens internes; renseigné, le lien est en TLS vérifié, nom d'hôte compris; vide, en clair — refusé en
     * production ({@link GardeDesLiensInternes}).
     */
    @ConfigurationProperties(prefix = "telesoin.tempsreel.courtier")
    public record CourtierTempsReel(@DefaultValue("") String hote, @DefaultValue("61613") int port,
                                    @DefaultValue("") String utilisateur, @DefaultValue("") String motDePasse,
                                    @DefaultValue("") String autorite) {

        /** Un courtier externe est-il désigné ? */
        public boolean estExterne() {
            return hote != null && !hote.isBlank();
        }

        /** Le lien vers le courtier est-il chiffré ? */
        public boolean estChiffre() {
            return autorite != null && !autorite.isBlank();
        }

        @Override
        public String toString() {
            return "CourtierTempsReel[hote=" + hote + ", port=" + port + ", chiffre=" + estChiffre() + "]";
        }
    }

    @Bean
    public CourtierDesDiffusions courtierDesDiffusions(CourtierTempsReel courtier) {
        if (!courtier.estExterne()) {
            return new CourtierEnMemoire();
        }
        Optional<AutoriteDesLiensInternes> autorite = courtier.estChiffre()
                ? Optional.of(AutoriteDesLiensInternes.depuis(Path.of(courtier.autorite().strip())))
                : Optional.empty();
        return new RelaisVersUnCourtierExterne(new RelaisVersUnCourtierExterne.Acces(courtier.hote().strip(),
                courtier.port(), courtier.utilisateur(), courtier.motDePasse(), autorite));
    }

    /**
     * La présence suit le courtier (ADR-0191) : en mémoire avec lui quand une instance sert seule; partagée en base
     * dès qu'un courtier externe relie plusieurs instances — sinon chacune ne verrait que ses propres connexions.
     * L'identifiant d'instance est tiré au démarrage; à l'arrêt ordonné, les connexions de l'instance s'effacent. Les
     * instructions sont en JPQL, communes aux SGBD (US-609-h11), les instants ceux de l'horloge de l'application
     * (ADR-0224).
     */
    @Bean
    public RegistreDePresence registreDePresence(CourtierTempsReel courtier, PresencesTempsReelRepository presences,
            Clock horloge, @Value("${telesoin.tempsreel.presence.validite:PT60S}") Duration validite) {
        if (!courtier.estExterne()) {
            return new RegistreDePresenceEnMemoire();
        }
        return new RegistreDePresenceEnBase(presences, horloge,
                new RegistreDePresenceEnBase.Reglage(UUID.randomUUID().toString(), validite));
    }
}
