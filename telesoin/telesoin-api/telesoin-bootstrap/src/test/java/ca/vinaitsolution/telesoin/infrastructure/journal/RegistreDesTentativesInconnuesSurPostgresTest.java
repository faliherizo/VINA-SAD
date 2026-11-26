package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import java.nio.charset.StandardCharsets;
import java.security.Provider;
import java.security.SecureRandom;
import java.security.Security;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Le registre des tentatives sur compte inconnu face à ce qui ne se produit pas dans le parcours ordinaire : deux
 * instances qui tirent la clé ensemble, et une JVM sans HMAC-SHA256 (Devis 18.13, US-474).
 *
 * <p>Chaque essai a son schéma, aux tables copiées de celles des migrations : la clé de la base partagée est déjà tirée
 * et, en ajout seul, ne se retire pas; or le premier tirage est précisément ce qui s'éprouve ici.
 */
@DisplayName("Registre des tentatives sur compte inconnu, tirage de la clé et HMAC (Devis 18.13, US-474)")
class RegistreDesTentativesInconnuesSurPostgresTest extends SurPostgresReel {

    private static final String CLE_DEVANCIERE = "ab".repeat(32);

    private SingleConnectionDataSource source;
    private JdbcClient jdbc;

    @BeforeEach
    void schemaVierge() {
        String schema = "tentatives_" + UUID.randomUUID().toString().replace("-", "");
        String adresse = conteneur().getJdbcUrl();
        // Une seule connexion, ouverte d'avance : l'authentification SCRAM de PostgreSQL emploie HMAC-SHA256.
        source = new SingleConnectionDataSource(adresse + (adresse.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                conteneur().getUsername(), conteneur().getPassword(), true);
        jdbc = JdbcClient.create(source);
        jdbc.sql("create schema " + schema).update();
        jdbc.sql("create table tentative_sur_compte_inconnu (like public.tentative_sur_compte_inconnu including all)")
                .update();
        jdbc.sql("create table cle_des_tentatives (like public.cle_des_tentatives including all)").update();
    }

    @AfterEach
    void fermer() {
        source.destroy();
    }

    @Test
    @DisplayName("devancée entre sa lecture et son inscription, l'instance garde la clé de l'autre et n'échoue pas")
    void tirageConcurrent() throws Exception {
        SecureRandom devancee = new SecureRandom() {
            @Override
            public void nextBytes(byte[] octets) {
                jdbc.sql("insert into cle_des_tentatives (rang, cle) values (1, ?)").param(CLE_DEVANCIERE).update();
                super.nextBytes(octets);
            }
        };

        String empreinte = new RegistreDesTentativesInconnues(jdbc, devancee)
                .consigner(" Personne.X ", "mot-de-passe", Instant.now());

        assertThat(jdbc.sql("select cle from cle_des_tentatives").query(String.class).list())
                .containsExactly(CLE_DEVANCIERE);
        assertThat(empreinte).isEqualTo(hmac(CLE_DEVANCIERE, "personne.x"));
        assertThat(jdbc.sql("select empreinte from tentative_sur_compte_inconnu").query(String.class).list())
                .containsExactly(empreinte);
    }

    @Test
    @DisplayName("sans HMAC-SHA256 dans la JVM, la tentative échoue à grand bruit plutôt que d'être consignée en clair")
    void hmacAbsent() {
        RegistreDesTentativesInconnues registre = new RegistreDesTentativesInconnues(jdbc, new SecureRandom());
        Provider[] tous = Security.getProviders();
        List<Provider> fournisseursHmac = Arrays.asList(Security.getProviders("Mac.HmacSHA256"));
        fournisseursHmac.forEach(fournisseur -> Security.removeProvider(fournisseur.getName()));
        try {
            assertThatThrownBy(() -> registre.consigner("personne.x", "mot-de-passe", Instant.now()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("HMAC-SHA256");
        } finally {
            for (int rang = 0; rang < tous.length; rang++) {
                if (fournisseursHmac.contains(tous[rang])) {
                    Security.insertProviderAt(tous[rang], rang + 1);
                }
            }
        }

        assertThat(Security.getProviders()).containsExactly(tous);
        assertThat(jdbc.sql("select count(*) from tentative_sur_compte_inconnu").query(Long.class).single()).isZero();
    }

    private static String hmac(String cle, String identifiant) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(HexFormat.of().parseHex(cle), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(identifiant.getBytes(StandardCharsets.UTF_8)));
    }
}
