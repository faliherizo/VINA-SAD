package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Socle des suites de contrat des dépôts JPA (US-609-h, ADR-0229) : une suite par port, jouée sur PostgreSQL réel
 * ({@link ContratJpaSurPostgres}) et sur SQL Server réel ({@link ContratJpaSurSqlServer}, tranche « sqlserver »),
 * l'application entière démarrée sur chacun, sous son compte d'exécution et son cloisonnement.
 *
 * <p>Le fil de l'essai prépare ses données comme une migration ({@link PrepareCommeLesMigrations}); chaque appel au
 * dépôt essayé passe, lui, par {@link #sousLaPortee(Class, Object)} : il s'exécute restreint à l'établissement qu'il
 * vise, comme sous le cas d'utilisation qui l'appelle en service. La sécurité au niveau des lignes (PostgreSQL) et la
 * Security Policy (SQL Server) restent donc actives pour tout ce que le contrat vérifie.
 *
 * <p>Le socle prouve lui-même, sur chaque SGBD, que le cloisonnement tient sous JPA : la connexion d'une transaction
 * JPA reçoit la portée du fil avant sa première requête, et une requête qui nomme un autre établissement ne le voit
 * pas.
 */
public interface BaseDuContratJpa {

    /** Le cloisonnement de l'application démarrée. */
    CloisonnementDeLaBase cloisonnement();

    /** Le gestionnaire d'entités de l'application démarrée. */
    EntityManager entites();

    /** Les transactions de l'application démarrée. */
    TransactionTemplate transactions();

    /** Accès JDBC de l'application, pour préparer et relire les données de l'essai sous le fil de migration. */
    JdbcTemplate jdbcDeLApplication();

    /** Le dialecte du SGBD servi : les identifiants des données d'essai lui sont confiés. */
    DialecteSql dialecte();

    /** Un établissement neuf, inscrit au registre, où le contrat n'a encore rien écrit. */
    IdentifiantEtablissement etablissementNeuf();

    /** Ce dépôt, dont chaque appel s'exécute restreint à l'établissement qu'il vise. */
    default <P> P sousLaPortee(Class<P> port, P depot) {
        return PorteeDesAppels.envelopper(port, depot, cloisonnement());
    }

    /** Ce traitement, restreint à cet établissement. */
    default <T> T sous(IdentifiantEtablissement etablissement, Supplier<T> traitement) {
        return cloisonnement().restreindreA(etablissement, traitement);
    }

    /**
     * Une valeur de référentiel neuve de cet établissement, avec son rang s'il en a un : écrite comme une migration,
     * par le fil de l'essai.
     */
    default IdentifiantValeur valeurDeReferentiel(IdentifiantEtablissement etablissement, String type, Integer rang) {
        UUID id = UUID.randomUUID();
        jdbcDeLApplication().update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, "
                        + "ordre, actif) values (?, ?, ?, ?, null, 99, ?)", dialecte().versBase(id),
                etablissement.code(), type, "CONTRAT-" + id.toString().substring(0, 8).toUpperCase(), Boolean.TRUE);
        if (rang != null) {
            jdbcDeLApplication().update("insert into attribut_referentiel (valeur_id, cle, valeur) values (?, ?, ?)",
                    dialecte().versBase(id), ReferentielsDesDemandes.RANG, rang.toString());
        }
        return new IdentifiantValeur(id);
    }

    private long reglagesVisiblesDe(IdentifiantEtablissement vise, String module) {
        return transactions().execute(statut -> entites().createQuery("""
                select count(r) from ReglageDeModuleJpa r where r.etablissement = :etablissement and r.moduleCle = :module
                """, Long.class).setParameter("etablissement", vise.code()).setParameter("module", module)
                .getSingleResult());
    }

    private void ecrireUnReglage(IdentifiantEtablissement pour, String module, String reglage) {
        transactions().executeWithoutResult(statut -> entites().createQuery("""
                insert into ReglageDeModuleJpa (etablissement, moduleCle, reglage, valeur)
                values (:etablissement, :module, :reglage, 'contrat')
                """).setParameter("etablissement", pour.code()).setParameter("module", module)
                .setParameter("reglage", reglage).executeUpdate());
    }

    @Test
    @DisplayName("socle : sous JPA, un établissement ne lit ni n'écrit les lignes d'un autre, même en les nommant")
    default void leCloisonnementTientSousJpa() {
        IdentifiantEtablissement a = etablissementNeuf();
        IdentifiantEtablissement b = etablissementNeuf();
        String module = "contrat." + UUID.randomUUID().toString().substring(0, 8);
        sous(a, () -> {
            ecrireUnReglage(a, module, "permis");
            return null;
        });

        assertThat(sous(a, () -> reglagesVisiblesDe(a, module))).as("lu par son établissement").isOne();
        assertThat(sous(b, () -> reglagesVisiblesDe(a, module))).as("lu depuis un autre établissement").isZero();
        assertThatThrownBy(() -> sous(b, () -> {
            ecrireUnReglage(a, module, "intrus");
            return null;
        })).as("écrit pour un autre établissement").isInstanceOf(RuntimeException.class)
                .satisfies(refus -> assertThat(PorteeDesAppels.causes(refus))
                        .containsAnyOf("row-level security", "block predicate"));
    }
}
