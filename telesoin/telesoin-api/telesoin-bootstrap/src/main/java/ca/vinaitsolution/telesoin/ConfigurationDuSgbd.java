package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.CatalogueDesDialectes;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SGBD servi par l'API (ADR-0213, US-609) : une donnée de configuration, {@code telesoin.persistance.sgbd}, jamais
 * une condition dans les adaptateurs. Un nom inconnu arrête le démarrage.
 */
@Configuration
public class ConfigurationDuSgbd {

    @Bean
    public DialecteSql dialecteSql(@Value("${telesoin.persistance.sgbd:postgresql}") String sgbd) {
        return CatalogueDesDialectes.livres().pour(sgbd);
    }
}
