package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.travaux.AviserLesEtablissements;
import ca.vinaitsolution.telesoin.application.travaux.ConsulterLesExclusionsDeDisponibilite;
import ca.vinaitsolution.telesoin.application.travaux.ConsulterLesTravauxAnnonces;
import ca.vinaitsolution.telesoin.application.travaux.PlanifierLesTravaux;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.travaux.CalendrierOuvrable;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PolitiqueDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import ca.vinaitsolution.telesoin.infrastructure.travaux.CourrierDesTravauxSmtp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Travaux planifiés et avis aux établissements (Devis 14.8, 17.1, 13.8; US-586, ADR-0187).
 *
 * <p>Les jours fériés qui comptent le préavis sont ceux du soutien (ADR-0105) tant que {@code telesoin.travaux.jours-feries}
 * ne les remplace pas : une même liste, celle du contrat, pour les deux délais. L'environnement servi vient de la nature
 * que l'instance déclare (ADR-0086) : le bandeau d'une instance de production ne montre que les travaux de production.
 * Le courrier emprunte le relais des notifications; sans canal « courriel », il se dit indisponible et chaque avis est
 * consigné comme non tenté.
 */
@Configuration
public class ConfigurationTravauxPlanifies {

    @Bean
    public PolitiqueDesTravaux politiqueDesTravaux(
            @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau,
            @Value("${telesoin.travaux.jours-feries:${telesoin.billetterie.jours-feries:}}") String joursFeries) {
        return new PolitiqueDesTravaux(new CalendrierOuvrable(fuseau, jours(joursFeries)));
    }

    @Bean
    public CourrierDesTravaux courrierDesTravaux(
            @Value("${telesoin.notifications.canal:aucun}") String canal,
            @Value("${telesoin.notifications.expediteur:}") String expediteur,
            @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau,
            ObjectProvider<JavaMailSender> relais) {
        if (!"courriel".equalsIgnoreCase(canal.strip())) {
            return new CourrierDesTravauxSmtp(null, null, fuseau);
        }
        return new CourrierDesTravauxSmtp(relais.getIfAvailable(), expediteur, fuseau);
    }

    @Bean
    public PlanifierLesTravaux planifierLesTravaux(DepotFenetresDeTravaux depot, DepotEtablissements etablissements,
                                                   DepotContacts contacts, PolitiqueDesTravaux politique,
                                                   CourrierDesTravaux courrier, RegistreDesAvisDeTravaux registre,
                                                   Clock horloge) {
        AviserLesEtablissements avis = new AviserLesEtablissements(
                new AviserLesEtablissements.Sources(etablissements, contacts), courrier, registre, horloge);
        return new PlanifierLesTravaux(new PlanifierLesTravaux.Regles(depot, etablissements, politique, registre),
                avis, horloge, UUID::randomUUID);
    }

    @Bean
    public ConsulterLesExclusionsDeDisponibilite consulterLesExclusionsDeDisponibilite(
            DepotFenetresDeTravaux depot, PolitiqueDesTravaux politique) {
        return new ConsulterLesExclusionsDeDisponibilite(depot, politique);
    }

    @Bean
    public ConsulterLesTravauxAnnonces consulterLesTravauxAnnonces(
            DepotFenetresDeTravaux depot, Clock horloge,
            @Value("${telesoin.environnement.nature}") String nature) {
        return new ConsulterLesTravauxAnnonces(depot,
                EnvironnementDesTravaux.servi(NatureDEnvironnement.declaree(nature).estProduction()), horloge);
    }

    static Set<LocalDate> jours(String liste) {
        return Arrays.stream(liste.split(",")).map(String::strip).filter(jour -> !jour.isEmpty())
                .map(LocalDate::parse).collect(Collectors.toSet());
    }
}
