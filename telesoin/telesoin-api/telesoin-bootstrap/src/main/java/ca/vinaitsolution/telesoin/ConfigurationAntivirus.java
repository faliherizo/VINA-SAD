package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.infrastructure.antivirus.AnalyseurClamAv;
import ca.vinaitsolution.telesoin.infrastructure.antivirus.AnalyseurDeFichiersNonBranche;
import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalEnClair;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalTls;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalVersLeService;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * L'analyse antivirus des fichiers reçus — pièces jointes au dossier (critère 3.7) et pièces déposées par les
 * partenaires (critère 8.4) — (ADR-0094). L'analyseur est une donnée de configuration : sans hôte
 * ({@code telesoin.antivirus.clamav.hote} vide), l'analyseur non branché répond « non analysé »; avec un hôte, le
 * service {@code clamd} est interrogé. La règle {@code telesoin.antivirus.si-non-analyse} dit ce qu'on fait d'un
 * fichier non analysé : {@code REFUSER} ou {@code ACCEPTER_EN_LE_SIGNALANT}.
 */
@Configuration
@EnableConfigurationProperties(ConfigurationAntivirus.ServiceClamAv.class)
public class ConfigurationAntivirus {

    /**
     * L'hôte, le port et les bornes du service ClamAV, tels que la configuration les donne. La taille maximale par
     * défaut (25 Mio) reste sous le {@code StreamMaxLength} par défaut de {@code clamd} et au-dessus du plafond des
     * pièces jointes : un fichier admis par sa catégorie est toujours transmis en entier.
     *
     * <p>{@code autorite} : fichier PEM de l'autorité des liens internes. Renseigné, {@code clamd} est joint en TLS
     * vérifié, nom d'hôte compris, par son relais TLS (ADR-0131); vide, en clair — refusé en production.
     */
    @ConfigurationProperties(prefix = "telesoin.antivirus.clamav")
    public record ServiceClamAv(@DefaultValue("") String hote, @DefaultValue("3310") int port,
                                @DefaultValue("PT2S") Duration delaiDeConnexion,
                                @DefaultValue("PT30S") Duration delaiDeReponse,
                                @DefaultValue("26214400") long tailleMaximale,
                                @DefaultValue("") String autorite) {

        /** Le service est-il joint en TLS ? */
        public boolean estChiffre() {
            return autorite != null && !autorite.isBlank();
        }

        CanalVersLeService canal() {
            return estChiffre() ? new CanalTls(AutoriteDesLiensInternes.depuis(Path.of(autorite.strip())))
                    : new CanalEnClair();
        }
    }

    @Bean
    public AnalyseurDeFichiers analyseurDeFichiers(ServiceClamAv service) {
        if (service.hote() == null || service.hote().isBlank()) {
            return new AnalyseurDeFichiersNonBranche();
        }
        return new AnalyseurClamAv(new AnalyseurClamAv.Service(service.hote().strip(), service.port(),
                service.delaiDeConnexion(), service.delaiDeReponse(), service.tailleMaximale()), service.canal());
    }

    @Bean
    public ControleAntivirus controleAntivirus(AnalyseurDeFichiers analyseur,
            @Value("${telesoin.antivirus.si-non-analyse:ACCEPTER_EN_LE_SIGNALANT}") RegleDesFichiersNonAnalyses regle) {
        return new ControleAntivirus(analyseur, regle);
    }
}
