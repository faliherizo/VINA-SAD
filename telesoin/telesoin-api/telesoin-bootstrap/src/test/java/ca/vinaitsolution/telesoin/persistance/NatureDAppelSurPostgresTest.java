package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.CompositeResourceAccessor;
import liquibase.resource.DirectoryResourceAccessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * FONC-T03 — la nature d'appel devient un référentiel (Liquibase 060), sans perdre un seul appel.
 *
 * <p>Les appels existants ne se créent pas par la démonstration : ils naissent en exploitation. Pour
 * prouver le rattachement, la base est donc montée <strong>jusqu'à la veille de la 060</strong>,
 * avec la cohorte de démonstration; des appels y sont consignés dans l'ancien schéma (le code de
 * nature en clair), puis la 060 passe. Chaque appel doit retrouver la valeur de son établissement
 * qui porte son ancien code — et l'attribut qui en tient la décision.
 */
@DisplayName("Nature d'appel : migration vers le référentiel sur PostgreSQL (Liquibase 060)")
class NatureDAppelSurPostgresTest extends SurPostgresReel {

    private static final String MAITRE = "db/changelog/db.changelog-master.yaml";
    private static final String MIGRATION = "060-nature-d-appel.sql";
    private static final List<String> NATURES =
            List.of("SUIVI_PROGRAMME", "REPONSE_A_UNE_ALERTE", "DEMANDE_DE_LUSAGER", "ACCOMPAGNEMENT");

    @Autowired private DataSource source;
    @Autowired private JdbcTemplate base;

    @TempDir private Path repertoire;

    @Test
    @DisplayName("la base courante porte la valeur, son libellé et son attribut; l'ancienne colonne a disparu")
    void schemaCourant() {
        assertThat(base.queryForObject("""
                select count(*) from information_schema.columns
                where table_name = 'session_appel' and column_name = 'nature'""", Integer.class))
                .as("l'ancienne colonne de code a disparu").isZero();
        assertThat(base.queryForObject("""
                select count(*) from valeur_referentiel v
                join libelle_referentiel fr on fr.valeur_id = v.id and fr.langue = 'fr-CA'
                join libelle_referentiel en on en.valeur_id = v.id and en.langue = 'en-CA'
                join attribut_referentiel a on a.valeur_id = v.id and a.cle = 'reserveeALEquipe'
                where v.etablissement = 'SQ-CN' and v.type_cle = 'nature-d-appel'""", Integer.class))
                .isEqualTo(NATURES.size());
    }

    @Test
    @DisplayName("chaque appel consigné avant la 060 retrouve la nature de son établissement, sans perte")
    void rattachementSansPerte() throws Exception {
        String nomDeBase = "migration_060_" + UUID.randomUUID().toString().substring(0, 8);
        base.execute("create database " + nomDeBase);

        try (Connection connexion = DriverManager.getConnection(urlDe(nomDeBase), "telesoin", "telesoin")) {
            Path avant = maitreAvantLaMigration();
            migrer(connexion, avant.getFileName().toString());
            JdbcTemplate ancienne = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            Map<UUID, String> consignes = consignerDesAppels(ancienne);

            migrer(connexion, MAITRE);

            assertThat(ancienne.queryForObject("select count(*) from session_appel", Integer.class))
                    .as("aucun appel perdu").isEqualTo(consignes.size());
            consignes.forEach((appel, attendu) -> assertThat(ancienne.queryForMap("""
                    select v.code, v.etablissement = a.etablissement as meme_etablissement, at.valeur as reservee
                    from session_appel a
                    join valeur_referentiel v on v.id = a.nature_valeur_id
                    join attribut_referentiel at on at.valeur_id = v.id and at.cle = 'reserveeALEquipe'
                    where a.identifiant = ?""", appel))
                    .containsEntry("code", attendu)
                    .containsEntry("meme_etablissement", true)
                    .containsEntry("reservee", attendu.equals("DEMANDE_DE_LUSAGER") ? "false" : "true"));
            assertThat(ancienne.queryForObject("select count(*) from session_appel_participant", Integer.class))
                    .as("les participants suivent leur appel").isEqualTo(consignes.size());
        } finally {
            base.execute("drop database if exists " + nomDeBase + " with (force)");
        }
    }

    /** Les quatre natures, dans deux établissements : la valeur rattachée doit être celle du bon. */
    private static Map<UUID, String> consignerDesAppels(JdbcTemplate ancienne) {
        Map<UUID, String> consignes = new java.util.LinkedHashMap<>();
        Timestamp ouvertA = Timestamp.from(Instant.parse("2026-11-01T14:00:00Z"));
        for (String etablissement : List.of("SQ-CN", "SQ-AT")) {
            for (String nature : NATURES) {
                UUID appel = UUID.randomUUID();
                ancienne.update("""
                        insert into session_appel (identifiant, usager_id, etablissement, nature, avec_video,
                                                   ouvert_par, ouvert_a, etat)
                        values (?, ?, ?, ?, true, 'inf.tremblay', ?, 'TERMINE')""",
                        appel, UUID.randomUUID(), etablissement, nature, ouvertA);
                ancienne.update("insert into session_appel_participant (appel_id, participant) values (?, 'inf.tremblay')",
                        appel);
                consignes.put(appel, nature);
            }
        }
        return consignes;
    }

    /**
     * Le journal maître amputé de la 060 et de ce qui la suit : la base de la veille de la migration.
     * Les fichiers inclus gardent leur chemin, si bien que le journal complet, ensuite, ne rejoue rien.
     */
    private Path maitreAvantLaMigration() throws Exception {
        String complet;
        try (var flux = getClass().getClassLoader().getResourceAsStream(MAITRE)) {
            complet = new String(flux.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        int coupure = complet.lastIndexOf("  - include:", complet.indexOf(MIGRATION));
        assertThat(coupure).as("la 060 figure au journal maître").isPositive();
        return Files.writeString(repertoire.resolve("avant-060.yaml"), complet.substring(0, coupure));
    }

    private void migrer(Connection connexion, String journal) throws Exception {
        Database cible = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connexion));
        Liquibase liquibase = new Liquibase(journal, new CompositeResourceAccessor(
                new DirectoryResourceAccessor(repertoire), new ClassLoaderResourceAccessor()), cible);
        liquibase.update(new Contexts("demo"), new LabelExpression());
    }

    private String urlDe(String nomDeBase) throws Exception {
        try (Connection courante = source.getConnection()) {
            return courante.getMetaData().getURL().replaceFirst("/[^/?]+(\\?|$)", "/" + nomDeBase + "$1");
        }
    }
}
