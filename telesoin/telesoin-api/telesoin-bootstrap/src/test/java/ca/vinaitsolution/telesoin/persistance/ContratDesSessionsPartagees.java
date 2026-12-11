package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationHauteDisponibilite;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Contrat des sessions HTTP partagées (Spring Session JDBC, Devis 17.5; ADR-0049, ADR-0224), joué sur chaque SGBD
 * réel : le magasin de la bibliothèque, sous le nom de table de {@code application.yml} et avec l'écriture des
 * attributs que {@link ConfigurationHauteDisponibilite} lui donne. Un « nœud » est un magasin neuf sur la même base.
 */
public interface ContratDesSessionsPartagees {

    /** Nom de table de {@code spring.session.jdbc.table-name}. */
    String TABLE = "SPRING_SESSION";

    JdbcTemplate jdbc();

    DialecteSql dialecte();

    default JdbcIndexedSessionRepository noeud() {
        JdbcIndexedSessionRepository magasin = new JdbcIndexedSessionRepository(jdbc(),
                new TransactionTemplate(new DataSourceTransactionManager(jdbc().getDataSource())));
        magasin.setTableName(TABLE);
        new ConfigurationHauteDisponibilite().ecritureDesAttributsDeSession(dialecte()).customize(magasin);
        return magasin;
    }

    /** La session vue d'un nœud neuf, sous son type public : celui du magasin n'est pas accessible hors du paquet. */
    private Session relire(String id) {
        return noeud().findById(id);
    }

    private static String titulaire() {
        return "session." + UUID.randomUUID() + "@essai.vina";
    }

    private static <S extends Session> String ouvrir(FindByIndexNameSessionRepository<S> magasin, String titulaire) {
        S session = magasin.createSession();
        session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, titulaire);
        session.setAttribute("cadre", "infirmière");
        magasin.save(session);
        return session.getId();
    }

    private static <S extends Session> void poser(FindByIndexNameSessionRepository<S> magasin, String id, String nom,
                                                  Object valeur) {
        S session = magasin.findById(id);
        session.setAttribute(nom, valeur);
        magasin.save(session);
    }

    private static <S extends Session> void retirer(FindByIndexNameSessionRepository<S> magasin, String id,
                                                    String nom) {
        S session = magasin.findById(id);
        session.removeAttribute(nom);
        magasin.save(session);
    }

    private static <S extends Session> void vieillir(FindByIndexNameSessionRepository<S> magasin, String id) {
        S session = magasin.findById(id);
        session.setMaxInactiveInterval(Duration.ofSeconds(1));
        session.setLastAccessedTime(Instant.now().minus(Duration.ofHours(1)));
        magasin.save(session);
    }

    @Test
    @DisplayName("contrat : une session ouverte sur un nœud se relit sur l'autre, attributs et titulaire compris")
    default void sessionRelueSurLAutreNoeud() {
        String titulaire = titulaire();
        String id = ouvrir(noeud(), titulaire);

        JdbcIndexedSessionRepository autre = noeud();
        Session relue = autre.findById(id);
        assertThat(relue).isNotNull();
        assertThat((String) relue.getAttribute("cadre")).isEqualTo("infirmière");
        assertThat(autre.findByPrincipalName(titulaire)).containsOnlyKeys(id);
    }

    @Test
    @DisplayName("contrat : un attribut ajouté, modifié puis retiré sur un nœud l'est pour l'autre")
    default void attributs() {
        String id = ouvrir(noeud(), titulaire());

        poser(noeud(), id, "portee", "CISSS-A");
        assertThat((String) relire(id).getAttribute("portee")).isEqualTo("CISSS-A");
        poser(noeud(), id, "portee", "CISSS-B");
        assertThat((String) relire(id).getAttribute("portee")).isEqualTo("CISSS-B");
        retirer(noeud(), id, "portee");
        assertThat(relire(id).getAttributeNames()).doesNotContain("portee").contains("cadre");
    }

    /** Une requête qui a déjà lu sa copie de la session, et qui ajoutera l'attribut au signal. */
    private static <S extends Session> Callable<Void> ajoutAuSignal(FindByIndexNameSessionRepository<S> magasin,
            String id, String nom, CountDownLatch depart) {
        S copie = magasin.findById(id);
        return () -> {
            depart.await();
            copie.setAttribute(nom, UUID.randomUUID().toString());
            magasin.save(copie);
            return null;
        };
    }

    @Test
    @DisplayName("contrat : huit requêtes simultanées d'une session qui ajoutent le même attribut ne se heurtent pas, dix fois de suite")
    default void ajoutsConcurrents() throws Exception {
        String id = ouvrir(noeud(), titulaire());
        List<JdbcIndexedSessionRepository> noeuds = List.of(noeud(), noeud());
        ExecutorService fils = Executors.newFixedThreadPool(8);
        try {
            for (int tour = 0; tour < 10; tour++) {
                String nom = "jeton-" + tour;
                CountDownLatch depart = new CountDownLatch(1);
                List<Future<Void>> requetes = new ArrayList<>();
                for (int rang = 0; rang < 8; rang++) {
                    requetes.add(fils.submit(ajoutAuSignal(noeuds.get(rang % 2), id, nom, depart)));
                }
                depart.countDown();
                for (Future<Void> requete : requetes) {
                    requete.get(60, TimeUnit.SECONDS);
                }
            }
        } finally {
            fils.shutdownNow();
        }
        assertThat(relire(id).getAttributeNames()).contains("jeton-0", "jeton-9");
        assertThat(jdbc().queryForObject("select count(*) from " + TABLE + "_ATTRIBUTES a join " + TABLE
                + " s on s.PRIMARY_ID = a.SESSION_PRIMARY_ID where s.SESSION_ID = ? and a.ATTRIBUTE_NAME like 'jeton-%'",
                Integer.class, id)).as("une ligne par attribut, aucune collision sur la clé").isEqualTo(10);
    }

    @Test
    @DisplayName("contrat : une session fermée sur un nœud disparaît pour l'autre, attributs compris")
    default void fermeture() {
        String id = ouvrir(noeud(), titulaire());
        String cle = jdbc().queryForObject("select PRIMARY_ID from " + TABLE + " where SESSION_ID = ?", String.class,
                id);

        noeud().deleteById(id);

        assertThat(noeud().findById(id)).isNull();
        assertThat(jdbc().queryForObject("select count(*) from " + TABLE + "_ATTRIBUTES where SESSION_PRIMARY_ID = ?",
                Integer.class, cle)).as("effacés en cascade").isZero();
    }

    @Test
    @DisplayName("contrat : une session expirée n'est plus servie, et la purge l'efface")
    default void expiration() {
        String titulaire = titulaire();
        String id = ouvrir(noeud(), titulaire);
        vieillir(noeud(), id);

        assertThat(noeud().findById(id)).isNull();
        noeud().cleanUpExpiredSessions();
        assertThat(jdbc().queryForObject("select count(*) from " + TABLE + " where SESSION_ID = ?", Integer.class, id))
                .isZero();
        assertThat(noeud().findByPrincipalName(titulaire)).isEmpty();
    }
}
