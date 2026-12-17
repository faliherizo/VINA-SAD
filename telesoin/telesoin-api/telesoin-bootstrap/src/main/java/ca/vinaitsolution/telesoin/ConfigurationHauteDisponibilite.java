package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import ca.vinaitsolution.telesoin.application.debit.CompteurDeTentativesParQuota;
import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.infrastructure.analytique.EchecsDuFluxEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.debit.CompteurParFenetreEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.debit.ReglesDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurDeDebitRepository;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurParFenetreJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxRepository;
import ca.vinaitsolution.telesoin.infrastructure.securite.CompteurDeTentativesEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.ValiditeDesSessions;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.ValiditeDesSessionsDuConteneur;
import java.time.Clock;
import java.time.Duration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.properties.PropertyMapper;
import org.springframework.boot.web.server.Cookie;
import org.springframework.boot.web.server.Cookie.SameSite;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Haute disponibilité de l'API (Devis 17.5, 19.2; ADR-0049) : ce qu'il faut pour que plusieurs
 * instances servent ensemble sans se contredire.
 *
 * <ul>
 *   <li><strong>Sessions</strong> — en base (Spring Session JDBC, Liquibase 093), réglées par
 *       {@code application.yml} : une instance qui tombe ne déconnecte personne;</li>
 *   <li><strong>tâches planifiées</strong> — chacune sous un verrou en base (ShedLock) : une seule
 *       instance l'exécute à la fois, à l'horloge de la base;</li>
 *   <li>sur PostgreSQL comme sur SQL Server ({@code telesoin.persistance.sgbd}; ADR-0213, ADR-0224).</li>
 *   <li><strong>quotas et freins d'authentification</strong> — comptés en base pour toutes les
 *       instances ({@code telesoin.debit.compteur=partage}, défaut), ou par instance sur le poste de
 *       développement et dans les essais ({@code instance}); de même pour les échecs du flux analytique
 *       (ADR-0210).</li>
 * </ul>
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
public class ConfigurationHauteDisponibilite {

    static final String COMPTEUR = "telesoin.debit.compteur";

    /**
     * Le fournisseur reconnaît le SGBD au nom de produit que rend le pilote, et prend l'heure de la base dans sa
     * langue ({@code timezone('utc', CURRENT_TIMESTAMP)} sur PostgreSQL, {@code SYSUTCDATETIME()} sur SQL Server) : rien à
     * choisir ici (ADR-0224).
     */
    @Bean
    public LockProvider verrouDesTachesPlanifiees(JdbcTemplate jdbc) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(jdbc)
                .withTableName("verrou_ordonnanceur")
                .withColumnNames(new JdbcTemplateLockProvider.ColumnNames(
                        "nom", "verrouille_jusqua", "verrouille_a", "verrouille_par"))
                .usingDbTime()
                .build());
    }

    /**
     * Écriture des attributs de session par un upsert, dans la langue du SGBD servi : deux requêtes simultanées
     * d'une même session ne se heurtent plus sur la clé de l'attribut (ADR-0224). Sans effet sur le poste de
     * développement, qui garde la session en mémoire.
     */
    @Bean
    public EcritureDesAttributsDeSession ecritureDesAttributsDeSession(DialecteSql dialecte) {
        return new EcritureDesAttributsDeSession(dialecte);
    }

    /**
     * Le témoin de session, avec les réglages de {@code server.servlet.session.cookie} que Spring Boot appliquerait au
     * sien, et une durée de vie pour la seule application installée (ADR-0274).
     */
    @Bean
    public CookieSerializer temoinDeSession(ServerProperties serveur) {
        Cookie reglages = serveur.getServlet().getSession().getCookie();
        DefaultCookieSerializer ordinaire = new DefaultCookieSerializer();
        PropertyMapper reprise = PropertyMapper.get().alwaysApplyingWhenNonNull();
        reprise.from(reglages::getName).to(ordinaire::setCookieName);
        reprise.from(reglages::getSecure).to(ordinaire::setUseSecureCookie);
        reprise.from(reglages::getHttpOnly).to(ordinaire::setUseHttpOnlyCookie);
        reprise.from(reglages::getSameSite).as(SameSite::attributeValue).to(ordinaire::setSameSite);
        return new TemoinDeSessionSelonLeClient(ordinaire, serveur.getServlet().getSession().getTimeout());
    }

    /**
     * Validité des sessions des connexions temps réel : relue en base quand les sessions y sont
     * partagées, demandée au conteneur sinon.
     */
    @Bean
    public ValiditeDesSessions validiteDesSessions(ObjectProvider<SessionRepository<? extends Session>> magasin) {
        SessionRepository<? extends Session> partage = magasin.getIfAvailable();
        return partage == null ? new ValiditeDesSessionsDuConteneur() : new ValiditeDesSessionsPartagees(partage);
    }

    @Bean
    @ConditionalOnProperty(name = COMPTEUR, havingValue = "partage", matchIfMissing = true)
    public CompteurParFenetre compteurPartage(CompteurDeDebitRepository compteurs,
                                              PlatformTransactionManager transactions) {
        return new CompteurParFenetreJpa(compteurs, transactions);
    }

    @Bean
    @ConditionalOnProperty(name = COMPTEUR, havingValue = "instance")
    public CompteurParFenetre compteurDeLInstance() {
        return new CompteurParFenetreEnMemoire();
    }

    @Bean
    public ConsommerUnQuota consommerUnQuota(CompteurParFenetre compteur, FonctionDEmpreinte empreintes,
                                             Clock horloge) {
        return new ConsommerUnQuota(compteur, empreintes, horloge);
    }

    @Bean
    public ReglesDeQuota reglesDeQuota(
            @Value("${telesoin.quota.compte-requetes:1200}") int parCompte,
            @Value("${telesoin.quota.adresse-requetes:600}") int parAdresse,
            @Value("${telesoin.quota.fenetre-secondes:60}") long fenetre) {
        Duration duree = Duration.ofSeconds(fenetre);
        return new ReglesDeQuota(new Quota(parCompte, duree), new Quota(parAdresse, duree));
    }

    /** Frein des tentatives d'authentification compté pour toutes les instances (Devis 18.14). */
    @Bean
    @ConditionalOnProperty(name = COMPTEUR, havingValue = "partage", matchIfMissing = true)
    public CompteurDeTentatives tentativesPartagees(ConsommerUnQuota quotas) {
        return new CompteurDeTentativesParQuota(quotas);
    }

    @Bean
    @ConditionalOnProperty(name = COMPTEUR, havingValue = "instance")
    public CompteurDeTentatives tentativesDeLInstance(Clock horloge) {
        return new CompteurDeTentativesEnMemoire(horloge);
    }

    /** Échecs du flux analytique retenus pour toutes les instances (critère 11.3, Devis 17.5; ADR-0210). */
    @Bean
    @ConditionalOnProperty(name = COMPTEUR, havingValue = "partage", matchIfMissing = true)
    public EchecsDuFlux echecsDuFluxPartages(EchecsDuFluxRepository echecs) {
        return new EchecsDuFluxJpa(echecs);
    }

    @Bean
    @ConditionalOnProperty(name = COMPTEUR, havingValue = "instance")
    public EchecsDuFlux echecsDuFluxDeLInstance() {
        return new EchecsDuFluxEnMemoire();
    }
}
