package ca.vinaitsolution.telesoin;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Devis 16.9 (ADR-0116) : la connexion à PostgreSQL est chiffrée et authentifiée, ou l'application ne démarre pas. */
@Configuration(proxyBeanMethods = false)
public class ConfigurationDuTransportVersLaBase {

    @Bean
    public GardeDuTransportVersLaBase gardeDuTransportVersLaBase(DataSource source,
            @Value("${spring.datasource.url:}") String adresse,
            @Value("${spring.liquibase.url:}") String adresseDesMigrations,
            @Value("${telesoin.base.tls-exige:false}") boolean exige) {
        List<String> adresses = Stream.of(adresse, adresseDesMigrations).filter(Objects::nonNull)
                .filter(valeur -> !valeur.isBlank()).toList();
        return new GardeDuTransportVersLaBase(source, adresses, exige);
    }
}
