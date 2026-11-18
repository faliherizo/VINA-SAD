package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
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
 * FONC-T03 — le motif de fermeture d'une alerte devient un référentiel (Liquibase 066), sans perdre
 * une seule disposition documentée ni un seul faux positif.
 *
 * <p>La base est montée <strong>jusqu'à la veille de la 066</strong>, avec la démonstration; des
 * alertes y sont consignées dans l'ancien schéma — fermées sous chacun des huit anciens codes dans
 * deux établissements, plus une alerte encore ouverte —, puis la 066 passe. Chaque alerte fermée
 * doit retrouver la valeur de son établissement qui porte son ancien code, et le faux positif doit
 * être exactement celui que l'ancien code disait.
 */
@DisplayName("Motif de fermeture d'alerte : migration vers le référentiel sur PostgreSQL (Liquibase 066)")
class MotifDeFermetureSurPostgresTest extends SurPostgresReel {

    private static final String MAITRE = "db/changelog/db.changelog-master.yaml";
    private static final String MIGRATION = "066-motif-de-fermeture-d-alerte.sql";
    private static final List<String> MOTIFS = List.of("INTERVENTION_A_DOMICILE", "SUIVI_TELEPHONIQUE",
            "AJUSTEMENT_PROTOCOLE", "ORIENTATION_URGENCE", "ORIENTATION_MEDECIN", "AUCUNE_ACTION_REQUISE",
            "FAUX_POSITIF", "PROBLEME_TECHNIQUE");

    @Autowired private DataSource source;
    @Autowired private JdbcTemplate base;

    @TempDir private Path repertoire;

    @Test
    @DisplayName("la base courante porte les motifs, leurs libellés et leur attribut; l'ancienne colonne a disparu")
    void schemaCourant() {
        assertThat(base.queryForObject("""
                select count(*) from information_schema.columns
                where table_name = 'alerte' and column_name = 'disposition'""", Integer.class))
                .as("l'ancienne colonne de code a disparu").isZero();
        assertThat(base.queryForObject("""
                select count(*) from valeur_referentiel v
                join libelle_referentiel fr on fr.valeur_id = v.id and fr.langue = 'fr-CA'
                join libelle_referentiel en on en.valeur_id = v.id and en.langue = 'en-CA'
                join attribut_referentiel a on a.valeur_id = v.id and a.cle = 'estUnFauxPositif'
                where v.etablissement = 'SQ-CN' and v.type_cle = 'motif-de-fermeture-d-alerte'""", Integer.class))
                .isEqualTo(MOTIFS.size());
        assertThat(base.queryForList("""
                select v.code from valeur_referentiel v
                join attribut_referentiel a on a.valeur_id = v.id and a.cle = 'estUnFauxPositif' and a.valeur = 'true'
                where v.etablissement = 'SQ-CN' and v.type_cle = 'motif-de-fermeture-d-alerte'""", String.class))
                .as("seul l'ancien FAUX_POSITIF en porte l'attribut").containsExactly("FAUX_POSITIF");
    }

    @Test
    @DisplayName("chaque alerte fermée avant la 066 retrouve le motif de son établissement et son faux positif, sans perte")
    void rattachementSansPerte() throws Exception {
        String nomDeBase = "migration_066_" + UUID.randomUUID().toString().substring(0, 8);
        base.execute("create database " + nomDeBase);

        try (Connection connexion = DriverManager.getConnection(urlDe(nomDeBase), "telesoin", "telesoin")) {
            Path avant = maitreAvantLaMigration();
            migrer(connexion, avant.getFileName().toString());
            JdbcTemplate ancienne = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            int existantes = ancienne.queryForObject("select count(*) from alerte", Integer.class);
            int fauxPositifsExistants = ancienne.queryForObject(
                    "select count(*) from alerte where disposition = 'FAUX_POSITIF'", Integer.class);
            Map<UUID, String> fermees = consignerDesAlertesFermees(ancienne);
            UUID ouverte = consignerUneAlerte(ancienne, "SQ-CN", null);

            migrer(connexion, MAITRE);

            assertThat(ancienne.queryForObject("select count(*) from alerte", Integer.class))
                    .as("aucune alerte perdue").isEqualTo(existantes + fermees.size() + 1);
            fermees.forEach((alerte, attendu) -> assertThat(ancienne.queryForMap("""
                    select v.code, v.etablissement = a.etablissement as meme_etablissement, a.faux_positif
                    from alerte a
                    join valeur_referentiel v on v.id = a.disposition_valeur_id
                    where a.id = ?""", alerte))
                    .containsEntry("code", attendu)
                    .containsEntry("meme_etablissement", true)
                    .containsEntry("faux_positif", attendu.equals("FAUX_POSITIF")));
            assertThat(ancienne.queryForMap("select disposition_valeur_id, faux_positif from alerte where id = ?",
                    ouverte))
                    .as("une alerte ouverte reste sans motif, et n'est pas un faux positif")
                    .containsEntry("disposition_valeur_id", null)
                    .containsEntry("faux_positif", false);
            assertThat(ancienne.queryForObject("select count(*) from alerte where faux_positif", Integer.class))
                    .as("le décompte des faux positifs est celui de l'ancien code, démonstration comprise")
                    .isEqualTo(fauxPositifsExistants + 2);
        } finally {
            base.execute("drop database if exists " + nomDeBase + " with (force)");
        }
    }

    /** Les huit anciens codes, dans deux établissements : la valeur rattachée doit être celle du bon. */
    private static Map<UUID, String> consignerDesAlertesFermees(JdbcTemplate ancienne) {
        Map<UUID, String> fermees = new java.util.LinkedHashMap<>();
        for (String etablissement : List.of("SQ-CN", "SQ-AT")) {
            for (String motif : MOTIFS) {
                fermees.put(consignerUneAlerte(ancienne, etablissement, motif), motif);
            }
        }
        return fermees;
    }

    private static UUID consignerUneAlerte(JdbcTemplate ancienne, String etablissement, String disposition) {
        UUID alerte = UUID.randomUUID();
        Timestamp genereeA = Timestamp.from(Instant.parse("2026-11-01T14:00:00Z"));
        List<Object> valeurs = new ArrayList<>(List.of(alerte, UUID.randomUUID(), etablissement, genereeA));
        valeurs.add(disposition == null ? "GENEREE" : "FERMEE");
        valeurs.add(disposition);
        ancienne.update("""
                insert into alerte (id, usager_id, etablissement, code_regle, niveau, parametre, version_seuils,
                                    generee_a, etat, disposition)
                values (?, ?, ?, 'SPO2-BAS', 'URGENTE', 'SATURATION_OXYGENE', 1, ?, ?, ?)""",
                valeurs.toArray());
        return alerte;
    }

    /**
     * Le journal maître amputé de la 066 et de ce qui la suit : la base de la veille de la migration.
     * Les fichiers inclus gardent leur chemin, si bien que le journal complet, ensuite, ne rejoue rien.
     */
    private Path maitreAvantLaMigration() throws Exception {
        String complet;
        try (var flux = getClass().getClassLoader().getResourceAsStream(MAITRE)) {
            complet = new String(flux.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        int coupure = complet.lastIndexOf("  - include:", complet.indexOf(MIGRATION));
        assertThat(coupure).as("la 066 figure au journal maître").isPositive();
        return Files.writeString(repertoire.resolve("avant-066.yaml"), complet.substring(0, coupure));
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
