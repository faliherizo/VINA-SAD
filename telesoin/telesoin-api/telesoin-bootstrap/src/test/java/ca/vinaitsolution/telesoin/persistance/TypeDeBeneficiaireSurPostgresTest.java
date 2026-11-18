package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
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
 * FONC-T03 — le type de bénéficiaire d'un consentement devient un référentiel (Liquibase 068), sans
 * perdre à quel titre un seul tiers a reçu l'accès.
 *
 * <p>La base est montée <strong>jusqu'à la veille de la 068</strong>, avec la démonstration; des
 * consentements y sont consignés dans l'ancien schéma — sous chacun des deux anciens codes, dans deux
 * établissements, l'un d'eux révoqué —, puis la 068 passe. Chaque consentement doit retrouver la
 * valeur de son établissement qui porte son ancien code, et le titre de correspondant que cette
 * valeur déclare doit être celui que le code tirait de l'énumération.
 */
@DisplayName("Type de bénéficiaire : migration vers le référentiel sur PostgreSQL (Liquibase 068)")
class TypeDeBeneficiaireSurPostgresTest extends SurPostgresReel {

    private static final String MAITRE = "db/changelog/db.changelog-master.yaml";
    private static final String MIGRATION = "068-type-de-beneficiaire.sql";
    /** Ancien code, et le titre que ConsulterLesCorrespondants en tirait avant la 068. */
    private static final Map<String, String> TITRES = Map.of(
            "PROCHE_AIDANT", "PROCHE_AIDANT", "PERSONNEL_MILIEU_VIE", "MILIEU_DE_VIE");

    @Autowired private DataSource source;
    @Autowired private JdbcTemplate base;

    @TempDir private Path repertoire;

    @Test
    @DisplayName("la base courante porte les types, leurs libellés et leur attribut; l'ancienne colonne a disparu")
    void schemaCourant() {
        assertThat(base.queryForObject("""
                select count(*) from information_schema.columns
                where table_name = 'consentement' and column_name = 'type_beneficiaire'""", Integer.class))
                .as("l'ancienne colonne de code a disparu").isZero();
        assertThat(base.queryForObject("""
                select is_nullable from information_schema.columns
                where table_name = 'consentement' and column_name = 'type_beneficiaire_valeur_id'""", String.class))
                .as("un consentement dit toujours à quel titre le tiers reçoit l'accès").isEqualTo("NO");
        assertThat(base.queryForList("""
                select v.code || '=' || a.valeur from valeur_referentiel v
                join libelle_referentiel fr on fr.valeur_id = v.id and fr.langue = 'fr-CA'
                join libelle_referentiel en on en.valeur_id = v.id and en.langue = 'en-CA'
                join attribut_referentiel a on a.valeur_id = v.id and a.cle = 'titreDuCorrespondant'
                where v.etablissement = 'SQ-CN' and v.type_cle = 'type-de-beneficiaire'""", String.class))
                .containsExactlyInAnyOrder("PROCHE_AIDANT=PROCHE_AIDANT", "PERSONNEL_MILIEU_VIE=MILIEU_DE_VIE");
    }

    @Test
    @DisplayName("chaque consentement accordé avant la 068 retrouve le type de son établissement et son titre, sans perte")
    void rattachementSansPerte() throws Exception {
        String nomDeBase = "migration_068_" + UUID.randomUUID().toString().substring(0, 8);
        base.execute("create database " + nomDeBase);

        try (Connection connexion = DriverManager.getConnection(urlDe(nomDeBase), "telesoin", "telesoin")) {
            migrer(connexion, maitreAvantLaMigration().getFileName().toString());
            JdbcTemplate ancienne = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            Map<UUID, String> demonstration = new LinkedHashMap<>();
            ancienne.queryForList("select id, type_beneficiaire from consentement").forEach(ligne ->
                    demonstration.put((UUID) ligne.get("id"), (String) ligne.get("type_beneficiaire")));
            Map<UUID, String> accordes = consignerDesConsentements(ancienne);
            UUID revoque = accordes.keySet().iterator().next();
            ancienne.update("update consentement set revoque_a = now(), motif_revocation = 'Retrait' where id = ?",
                    revoque);

            migrer(connexion, MAITRE);

            Map<UUID, String> attendus = new LinkedHashMap<>(demonstration);
            attendus.putAll(accordes);
            assertThat(demonstration).as("la démonstration porte déjà les deux codes")
                    .containsValues("PROCHE_AIDANT", "PERSONNEL_MILIEU_VIE");
            assertThat(ancienne.queryForObject("select count(*) from consentement", Integer.class))
                    .as("aucun consentement perdu").isEqualTo(attendus.size());
            attendus.forEach((consentement, code) -> assertThat(ancienne.queryForMap("""
                    select v.code, v.etablissement = c.etablissement as meme_etablissement, a.valeur as titre
                    from consentement c
                    join valeur_referentiel v on v.id = c.type_beneficiaire_valeur_id
                    join attribut_referentiel a on a.valeur_id = v.id and a.cle = 'titreDuCorrespondant'
                    where c.id = ?""", consentement))
                    .containsEntry("code", code)
                    .containsEntry("meme_etablissement", true)
                    .containsEntry("titre", TITRES.get(code)));
            assertThat(ancienne.queryForObject("select motif_revocation from consentement where id = ?",
                    String.class, revoque))
                    .as("un consentement révoqué reste au dossier, avec son type").isEqualTo("Retrait");
        } finally {
            base.execute("drop database if exists " + nomDeBase + " with (force)");
        }
    }

    /** Les deux anciens codes, dans deux établissements : la valeur rattachée doit être celle du bon. */
    private static Map<UUID, String> consignerDesConsentements(JdbcTemplate ancienne) {
        Map<UUID, String> accordes = new LinkedHashMap<>();
        for (String etablissement : List.of("SQ-CN", "SQ-AT")) {
            for (String code : TITRES.keySet()) {
                UUID consentement = UUID.randomUUID();
                ancienne.update("""
                        insert into consentement (id, usager_id, etablissement, beneficiaire, type_beneficiaire,
                                                  consultation_mesures, saisie_mesures, reception_notifications,
                                                  accorde_a, recueilli_par)
                        values (?, ?, ?, ?, ?, true, false, false, ?, 'inf.tremblay')""",
                        consentement, UUID.randomUUID(), etablissement, "tiers." + consentement, code,
                        Timestamp.from(Instant.parse("2026-11-01T14:00:00Z")));
                accordes.put(consentement, code);
            }
        }
        return accordes;
    }

    /**
     * Le journal maître amputé de la 068 et de ce qui la suit : la base de la veille de la migration.
     * Les fichiers inclus gardent leur chemin, si bien que le journal complet, ensuite, ne rejoue rien.
     */
    private Path maitreAvantLaMigration() throws Exception {
        String complet;
        try (var flux = getClass().getClassLoader().getResourceAsStream(MAITRE)) {
            complet = new String(flux.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        int coupure = complet.lastIndexOf("  - include:", complet.indexOf(MIGRATION));
        assertThat(coupure).as("la 068 figure au journal maître").isPositive();
        return Files.writeString(repertoire.resolve("avant-068.yaml"), complet.substring(0, coupure));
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
