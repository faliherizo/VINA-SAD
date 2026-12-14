package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSession;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.PorteeDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;

/**
 * Ce que les essais substituent, au sous-lot i-1, pour démarrer l'application entière sur Oracle (ADR-0260).
 *
 * <p>Le catalogue des contextes de session n'a pas d'entrée Oracle tant que la VPD n'existe pas (sous-lot i-2) :
 * {@code ConfigurationDuCloisonnement} refuse donc de démarrer sur Oracle, et c'est voulu — l'API ne sert pas une base
 * sans cloisonnement. Les essais qui démarrent l'application sur Oracle (démarrage, suites de contrat JPA) remplacent
 * ce seul bean par un cloisonnement dont le contexte de session ne pose rien ({@code @TestBean}) : ils éprouvent le
 * schéma, Hibernate et les dépôts, non l'isolation, qu'éprouvera {@code CloisonnementSurOracleTest} avec la VPD.
 */
final class ApplicationSurOracle {

    private ApplicationSurOracle() {
    }

    /** Fabrique du {@code @TestBean} {@code cloisonnementDeLaBase} des essais sur Oracle. */
    static CloisonnementDeLaBase cloisonnementSansVpd() {
        return new CloisonnementDeLaBase(new ContexteSessionSansVpd());
    }

    /** Aucun prédicat ne lit la portée : il n'y a rien à poser. */
    static final class ContexteSessionSansVpd implements ContexteSession {

        @Override
        public Sgbd sgbd() {
            return Sgbd.ORACLE;
        }

        @Override
        public void ouvrir(Connection connexion, PorteeDeLaBase portee) {
            // Sous-lot i-2 : VHP_CTX_PKG, comme ContexteSessionOracle de vhp-persistance.
        }
    }
}
