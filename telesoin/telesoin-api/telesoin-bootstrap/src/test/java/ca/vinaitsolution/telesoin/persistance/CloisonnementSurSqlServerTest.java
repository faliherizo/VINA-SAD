package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionSqlServer;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContratDuCloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.SourceDeDonneesCloisonnee;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Cloisonnement par la Security Policy de SQL Server (critère 13.9, ADR-0223, US-609-b) : le contrat d'isolation
 * commun, joué sur SQL Server réel, plus ce qui est propre à SQL Server — toute table à colonne {@code etablissement}
 * est dans la politique, le rôle applicatif ne peut pas la lever, et l'administrateur lui-même y est soumis.
 *
 * <p>L'application se connecte sous un compte créé ici, membre du rôle {@code telesoin_application} de la 270, comme
 * l'utilisateur contenu qu'ajoute l'exploitation sur Azure SQL.
 */
@DisplayName("Cloisonnement par la Security Policy de SQL Server")
class CloisonnementSurSqlServerTest extends SurSqlServerReel implements ContratDuCloisonnementDeLaBase {

    private static final String POLITIQUE = "cloisonnement_par_etablissement";
    private static final String COMPTE = "telesoin_app_essai";
    // Compte jetable d'un conteneur d'essai, comme celui du contrat de vhp-persistance : pas un secret.
    private static final String MOT_DE_PASSE = "Essai_Cloisonnement_2026!";

    private static CloisonnementDeLaBase cloisonnement;
    private static DataSource application;

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        preparer();
        return cloisonnement;
    }

    @Override
    public DataSource sourceDeLApplication() {
        preparer();
        return application;
    }

    @Override
    public String contournementLibre() {
        return """
                exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = null;
                exec sys.sp_set_session_context @key = N'telesoin.contournement', @value = ?;
                """;
    }

    private static synchronized void preparer() {
        if (application != null) {
            return;
        }
        JdbcTemplate administrateur = new JdbcTemplate(source());
        administrateur.execute("""
                if schema_id('essai_cloisonnement') is null exec('create schema essai_cloisonnement');
                if object_id('essai_cloisonnement.element') is null
                    create table essai_cloisonnement.element (id varchar(40) not null primary key,
                        etablissement varchar(32) null, libelle nvarchar(200) not null);
                exec telesoin_cloisonnement.cloisonner N'essai_cloisonnement', N'element';
                if suser_id(N'%1$s') is null
                    create login %1$s with password = N'%2$s', check_policy = off;
                if database_principal_id(N'%1$s') is null
                    create user %1$s for login %1$s;
                alter role telesoin_application add member %1$s;
                grant select, insert, update, delete on schema::essai_cloisonnement to telesoin_application;
                """.formatted(COMPTE, MOT_DE_PASSE));
        cloisonnement = new CloisonnementDeLaBase(new ContexteSessionSqlServer());
        application = new SourceDeDonneesCloisonnee(sourceSous(COMPTE, MOT_DE_PASSE), cloisonnement);
    }

    @Test
    @DisplayName("toute table qui porte une colonne etablissement est dans la politique, active, à cinq prédicats")
    void chaqueTableCloisonneeASaPolitique() {
        preparer();
        List<String> sansPolitique = jdbc().queryForList("""
                select schema_name(t.schema_id) + '.' + t.name from sys.tables t
                  join sys.columns c on c.object_id = t.object_id and c.name = 'etablissement'
                 where t.is_ms_shipped = 0 and (select count(*) from sys.security_predicates p
                         join sys.security_policies s on s.object_id = p.object_id
                        where p.target_object_id = t.object_id and s.name = ? and s.is_enabled = 1) <> 5
                """, String.class, POLITIQUE);

        assertThat(sansPolitique).as("tables hors de la politique cloisonnement_par_etablissement").isEmpty();
        assertThat(jdbc().queryForObject("""
                select count(*) from sys.security_policies
                 where name = ? and is_enabled = 1 and is_schema_bound = 1
                """, Integer.class, POLITIQUE)).isOne();
    }

    @Test
    @DisplayName("une table ajoutée par un module porté est cloisonnée par le journal, sans le demander")
    void leJournalCloisonneLesNouvellesTables() {
        preparer();
        jdbc().execute("""
                if object_id('essai_cloisonnement.balayee') is null
                    create table essai_cloisonnement.balayee (id int not null primary key, etablissement varchar(32))
                """);

        migrer(source());

        assertThat(jdbc().queryForObject("""
                select count(*) from sys.security_predicates
                 where target_object_id = object_id('essai_cloisonnement.balayee')
                """, Integer.class)).isEqualTo(5);
    }

    @Test
    @DisplayName("seule une table à colonne etablissement se cloisonne")
    void tableSansEtablissementRefusee() {
        assertThatThrownBy(() -> jdbc().execute(
                "exec telesoin_cloisonnement.cloisonner N'dbo', N'compteur_de_debit'"))
                .isInstanceOf(DataAccessException.class).hasStackTraceContaining("rien à cloisonner");
    }

    @Test
    @DisplayName("le refus d'une écriture pour un autre établissement vient du prédicat de blocage, non d'un droit manquant")
    void refusParLePredicatDeBlocage() {
        JdbcTemplate application = new JdbcTemplate(sourceDeLApplication());
        var a = new ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement("C-BLOC-A");

        assertThatThrownBy(() -> cloisonnement().restreindreA(a, () -> application.update(
                "insert into essai_cloisonnement.element (id, etablissement, libelle) values (?, ?, 'intrusion')",
                "bloc-" + System.nanoTime(), "C-BLOC-B")))
                .isInstanceOf(DataAccessException.class).hasStackTraceContaining("block predicate");
    }

    @Test
    @DisplayName("le rôle applicatif ne peut ni lever la politique, ni écrire au journal des migrations")
    void leRoleApplicatifNePeutPasLeverLaPolitique() {
        JdbcTemplate applicatif = new JdbcTemplate(sourceDeLApplication());

        Integer peutModifier = cloisonnement().contourner(MotifDeContournement.ORDONNANCEUR, () ->
                applicatif.queryForObject("select has_perms_by_name(db_name(), 'DATABASE', "
                        + "'ALTER ANY SECURITY POLICY') + is_member('db_owner')", Integer.class));

        assertThat(peutModifier).isZero();
        assertThatThrownBy(() -> applicatif.execute("alter security policy telesoin_cloisonnement." + POLITIQUE
                + " with (state = off)")).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> applicatif.update("delete from DATABASECHANGELOG"))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc().queryForObject("select count(*) from sys.security_policies where name = ? "
                + "and is_enabled = 1", Integer.class, POLITIQUE)).isOne();
    }

    @Test
    @DisplayName("l'administrateur lui-même, sans contexte, ne lit aucune ligne d'établissement")
    void lAdministrateurEstSoumis() {
        JdbcTemplate application = new JdbcTemplate(sourceDeLApplication());
        String code = "ADM-" + System.nanoTime() % 100_000_000;
        cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> application.update(
                "insert into essai_cloisonnement.element (id, etablissement, libelle) values (?, ?, 'essai')",
                code, code));

        Integer visiblesSansContexte = jdbc().queryForObject(
                "select count(*) from essai_cloisonnement.element where etablissement = ?", Integer.class, code);

        assertThat(visiblesSansContexte).isZero();
    }
}
