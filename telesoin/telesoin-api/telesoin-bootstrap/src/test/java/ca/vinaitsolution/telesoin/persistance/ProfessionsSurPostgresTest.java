package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * FONC-T03 — la profession devient le référentiel « profession » (Liquibase 061), sur la vraie
 * base : semence avec libellés et attributs, profils existants rattachés sans perte, intégrité.
 */
@DisplayName("Professions en référentiel sur PostgreSQL (Liquibase 061)")
class ProfessionsSurPostgresTest extends SurPostgresReel {

    private static final String CHANGELOG = "db/changelog/db.changelog-master.yaml";

    @Autowired private JdbcTemplate base;
    @Autowired private DepotProfils profils;

    @Value("${spring.datasource.url}") private String url;
    @Value("${spring.datasource.username}") private String utilisateur;
    @Value("${spring.datasource.password}") private String motDePasse;

    @Test
    @DisplayName("chaque établissement reçoit les douze métiers, en deux langues, avec les attributs de l'énumération")
    void semence() {
        List<Map<String, Object>> valeurs = base.queryForList("""
                select v.code,
                       (select l.libelle from libelle_referentiel l where l.valeur_id = v.id and l.langue = 'fr-CA') fr,
                       (select l.libelle from libelle_referentiel l where l.valeur_id = v.id and l.langue = 'en-CA') en,
                       (select a.valeur from attribut_referentiel a where a.valeur_id = v.id and a.cle = 'estSoignante') soignante,
                       (select a.valeur from attribut_referentiel a where a.valeur_id = v.id and a.cle = 'estGenerique') generique
                from valeur_referentiel v
                where v.etablissement = 'SQ-CN' and v.type_cle = 'profession'
                order by v.ordre""");

        assertThat(valeurs).hasSize(12).allSatisfy(valeur -> {
            assertThat(valeur.get("fr")).isNotNull();
            assertThat(valeur.get("en")).isNotNull();
        });
        assertThat(valeurs).filteredOn(valeur -> "true".equals(valeur.get("soignante")))
                .extracting(valeur -> valeur.get("code"))
                .containsExactly("INFIRMIERE", "MEDECIN", "INHALOTHERAPEUTE", "NUTRITIONNISTE",
                        "PHYSIOTHERAPEUTE", "PHARMACIEN");
        assertThat(valeurs).filteredOn(valeur -> "true".equals(valeur.get("generique")))
                .extracting(valeur -> valeur.get("code")).containsExactly("AUTRE");
        assertThat(valeurs).allSatisfy(valeur -> assertThat(valeur.get("soignante")).isIn("true", "false"));
        assertThat(base.queryForObject("""
                select count(*) from information_schema.columns
                where table_name = 'profil_utilisateur' and column_name = 'profession'""", Integer.class))
                .as("l'ancienne colonne de code a disparu").isZero();
    }

    @Test
    @DisplayName("un profil vierge s'enregistre sans métier; un métier référencé ne se supprime pas")
    void integrite() {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        ProfilUtilisateur vierge = ProfilUtilisateur.parDefaut("photo.seule", etablissement);
        vierge.deposerLaPhoto(new ProfilUtilisateur.Photo(new byte[] {1}, "image/webp", Instant.now()), Instant.now());
        profils.enregistrer(vierge);
        assertThat(profils.parIdentifiant("photo.seule", etablissement).orElseThrow().profession()).isEmpty();

        UUID medecin = base.queryForObject("""
                select id from valeur_referentiel where etablissement = 'SQ-CN' and type_cle = 'profession'
                and code = 'MEDECIN'""", UUID.class);
        ProfilUtilisateur declare = ProfilUtilisateur.parDefaut("dre.integrite", IdentifiantEtablissement.capitaleNationale());
        declare.decrire("Dre Intégrité", new IdentifiantValeur(medecin), null, Instant.now());
        profils.enregistrer(declare);

        assertThat(profils.parIdentifiant("dre.integrite", IdentifiantEtablissement.capitaleNationale())
                .orElseThrow().profession()).contains(new IdentifiantValeur(medecin));
        assertThatThrownBy(() -> base.update("delete from valeur_referentiel where id = ?", medecin))
                .as("une valeur référencée par un profil ne se supprime pas, même directement en base")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> base.update("update profil_utilisateur set profession_valeur_id = ? "
                        + "where identifiant_utilisateur = 'dre.integrite'", UUID.randomUUID()))
                .as("un métier inconnu du référentiel est refusé par la base")
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /**
     * La démonstration ne contient aucun profil : la preuve « sans perte » se fait donc sur une base
     * neuve du même serveur, migrée jusqu'à la veille de 061, garnie de profils à l'ancienne, puis
     * migrée jusqu'au bout.
     */
    @Test
    @DisplayName("les profils existants, à l'ancien code, sont rattachés à leur valeur sans perte")
    void migrationSansPerte() throws Exception {
        String nom = "migration_061_" + UUID.randomUUID().toString().substring(0, 8);
        base.execute("create database " + nom);
        String urlNeuve = url.replaceFirst("/[^/?]+(\\?|$)", "/" + nom + "$1");
        try (Connection connexion = DriverManager.getConnection(urlNeuve, utilisateur, motDePasse)) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connexion));
            Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database);
            Contexts demo = new Contexts("demo");
            List<ChangeSet> aVenir = liquibase.listUnrunChangeSets(demo, new LabelExpression());
            int avant061 = (int) aVenir.stream().takeWhile(changeset -> !changeset.getId().startsWith("061-")).count();
            liquibase.update(avant061, demo, new LabelExpression());

            JdbcTemplate ancienne = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            ancienne.update("""
                    insert into profil_utilisateur (identifiant_utilisateur, etablissement, nom_affichage, profession,
                                                    precision_profession)
                    values ('inh.roy', 'SQ-CN', 'Marc Roy', 'INHALOTHERAPEUTE', null),
                           ('plan.cote', 'SQ-CN', 'Camille Côté', 'AUTRE', 'Agente de planification'),
                           ('inf.abitibi', 'SQ-AT', 'Lise Abitibi', 'INFIRMIERE', 'soins à domicile')""");

            liquibase.update(demo);

            List<Map<String, Object>> rattaches = ancienne.queryForList("""
                    select p.identifiant_utilisateur, p.etablissement, p.precision_profession, v.code, v.etablissement as etab_valeur
                    from profil_utilisateur p join valeur_referentiel v on v.id = p.profession_valeur_id
                    order by p.identifiant_utilisateur""");
            assertThat(rattaches).extracting(ligne -> ligne.get("identifiant_utilisateur") + ":" + ligne.get("code")
                            + ":" + ligne.get("precision_profession"))
                    .containsExactly("inf.abitibi:INFIRMIERE:soins à domicile", "inh.roy:INHALOTHERAPEUTE:null",
                            "plan.cote:AUTRE:Agente de planification");
            assertThat(rattaches).as("chaque profil pointe une valeur de son propre établissement")
                    .allSatisfy(ligne -> assertThat(ligne.get("etab_valeur")).isEqualTo(ligne.get("etablissement")));
        } finally {
            base.execute("drop database if exists " + nom + " with (force)");
        }
    }
}
