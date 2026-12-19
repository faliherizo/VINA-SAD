package ca.vinaitsolution.telesoin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Point d'entrée de la plateforme VINA TÉLÉSOIN. */
@SpringBootApplication(scanBasePackages = "ca.vinaitsolution.telesoin")
// considerNestedRepositories : les interfaces Spring Data sont regroupées dans la classe
// conteneur Repositories, ce qui les garde lisibles d'un seul coup d'œil. Sans ce drapeau,
// le scanner ignore les interfaces imbriquées.
@EnableJpaRepositories(
        basePackages = "ca.vinaitsolution.telesoin.infrastructure.persistance",
        considerNestedRepositories = true)
@EntityScan(basePackages = "ca.vinaitsolution.telesoin.infrastructure.persistance")
@EnableScheduling
public class ApplicationTelesoin {

    public static void main(String[] args) {
        SpringApplication.run(ApplicationTelesoin.class, args);
    }
}
