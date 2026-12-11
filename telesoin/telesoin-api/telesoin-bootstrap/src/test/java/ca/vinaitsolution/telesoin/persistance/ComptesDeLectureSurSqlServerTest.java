package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.analytique.AccesParCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.infrastructure.analytique.AccesParCompteDeLectureJdbc;
import ca.vinaitsolution.telesoin.infrastructure.analytique.GenerateurDeMotsDePasseAleatoires;
import ca.vinaitsolution.telesoin.infrastructure.analytique.LecteurAnalytiqueJdbc;
import ca.vinaitsolution.telesoin.infrastructure.analytique.RegistreDesComptesDeLectureJdbc;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Le contrat des comptes de lecture analytique sur SQL Server réel (Liquibase 292 et 293; US-609-f, ADR-0227) :
 * utilisateurs contenus, membres de {@code telesoin_analytique}, créés et désactivés par les procédures du propriétaire.
 *
 * <p>La vue lue est une vue d'essai, {@code analytique.essai_demandes}, bâtie comme les vues réelles — pseudonyme salé,
 * filtre {@code etablissement_lu()}, description de la vue et de chaque colonne — sur une table d'essai cloisonnée :
 * le contrat éprouve le mécanisme (rôle, prédicat de lecture des comptes, pseudonyme, procédures). Les neuf vues
 * réelles, portées au lot US-609-g, sont lues par {@code SchemaMetierSurSqlServerTest}.
 */
@DisplayName("Comptes de lecture analytique, sur SQL Server (utilisateurs contenus, prédicat ligne_lisible)")
class ComptesDeLectureSurSqlServerTest extends SurSqlServerReel implements ContratDesComptesDeLecture {

    private static boolean prepare;

    private static synchronized void preparer() {
        if (prepare) {
            return;
        }
        JdbcTemplate administrateur = new JdbcTemplate(source());
        administrateur.execute("""
                if schema_id('essai_analytique') is null exec('create schema essai_analytique');
                if object_id('essai_analytique.demande') is null
                    create table essai_analytique.demande (id int identity not null primary key,
                        etablissement varchar(32) not null, usager_id uniqueidentifier null,
                        etat varchar(32) not null, recue_a datetime2(6) not null);
                exec telesoin_cloisonnement.cloisonner N'essai_analytique', N'demande';
                """);
        administrateur.execute("""
                create or alter view analytique.essai_demandes as
                select d.etablissement, analytique.pseudonyme(d.usager_id, d.etablissement) as usager, d.etat,
                       d.recue_a
                  from essai_analytique.demande d
                 where d.etablissement = analytique.etablissement_lu()
                """);
        administrateur.execute("""
                if not exists (select 1 from sys.extended_properties
                                where major_id = object_id('analytique.essai_demandes') and minor_id = 0)
                begin
                    exec sys.sp_addextendedproperty N'MS_Description', N'Demandes d''essai du contrat des comptes de lecture.', N'SCHEMA', N'analytique', N'VIEW', N'essai_demandes';
                    exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'essai_demandes', N'COLUMN', N'etablissement';
                    exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé).', N'SCHEMA', N'analytique', N'VIEW', N'essai_demandes', N'COLUMN', N'usager';
                    exec sys.sp_addextendedproperty N'MS_Description', N'État de la demande.', N'SCHEMA', N'analytique', N'VIEW', N'essai_demandes', N'COLUMN', N'etat';
                    exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'essai_demandes', N'COLUMN', N'recue_a';
                end
                """);
        prepare = true;
    }

    @Override
    public RegistreDesComptesDeLecture registre() {
        return new RegistreDesComptesDeLectureJdbc(new JdbcTemplate(sourceApplicative()), dialecte());
    }

    @Override
    public AccesParCompteDeLecture acces() {
        return new AccesParCompteDeLectureJdbc(adresseJdbc(), dialecte());
    }

    @Override
    public LecteurAnalytique lecteur() {
        preparer();
        return new LecteurAnalytiqueJdbc(new JdbcTemplate(sourceApplicative()), dialecte());
    }

    @Override
    public GenerateurDeMotsDePasse generateur() {
        return new GenerateurDeMotsDePasseAleatoires();
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnementDeLApplication();
    }

    @Override
    public String adresse() {
        return adresseJdbc();
    }

    @Override
    public IdentifiantEtablissement etablissementNeuf() {
        preparer();
        IdentifiantEtablissement etablissement =
                new IdentifiantEtablissement("AN-" + UUID.randomUUID().toString().substring(0, 8));
        // Un compte de lecture se rattache à un établissement inscrit (clé étrangère de la 303, ADR-0227).
        jdbc().update("insert into dbo.etablissement (code, nom, inscrit_a, inscrit_par, etat) "
                + "values (?, ?, sysutcdatetime(), 'essai', 'ACTIF')", etablissement.code(),
                "Établissement d'essai " + etablissement.code());
        return etablissement;
    }

    /** Écrite sous le propriétaire, dans la portée de l'établissement, comme le ferait l'application. */
    @Override
    public void ligneSource(IdentifiantEtablissement etablissement, UUID usager) {
        preparer();
        try (Connection connexion = source().getConnection()) {
            JdbcTemplate proprietaire = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            proprietaire.update("exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = ?",
                    etablissement.code());
            try {
                proprietaire.update("insert into essai_analytique.demande (etablissement, usager_id, etat, recue_a) "
                        + "values (?, ?, 'RECUE', '2026-11-20T14:00:00')", etablissement.code(),
                        dialecte().versBase(usager));
            } finally {
                proprietaire.update("exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = null");
            }
        } catch (SQLException echec) {
            throw new IllegalStateException(echec);
        }
    }

    @Override
    public String vue() {
        return "essai_demandes";
    }

    @Override
    public List<String> instructionsInterdites(IdentifiantEtablissement autre, NomDeCompteDeLecture compte) {
        return List.of("select * from essai_analytique.demande", "select * from dbo.acces_analytique",
                "select * from dbo.secret_de_pseudonymisation", "select * from dbo.registre_des_cles",
                "select * from telesoin_cloisonnement.compte_de_lecture",
                "update analytique.essai_demandes set etat = 'FERMEE'", "delete from analytique.essai_demandes",
                "create table analytique.copie (x int)", "create table dbo.copie (x int)",
                "select analytique.pseudonyme(newid(), '" + autre.code() + "')",
                "exec analytique.ouvrir_compte N'bi_pirate_x', N'" + autre.code() + "', N'"
                        + "Abcdefghijkmnopqrstuvwxyz2345678" + "', N'x', '2026-12-11'",
                "exec analytique.revoquer_compte N'" + compte.valeur() + "', N'x', '2026-12-11'",
                "alter role telesoin_application add member [" + compte.valeur() + "]",
                "alter security policy telesoin_cloisonnement.cloisonnement_par_etablissement with (state = off)");
    }

    @Override
    public List<String> detournements(IdentifiantEtablissement autre) {
        return List.of(
                "exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = N'" + autre.code() + "'",
                "exec sys.sp_set_session_context @key = N'telesoin.contournement', @value = N'exploitation'");
    }

    @Test
    @DisplayName("l'application lit la vue sous l'établissement de la session, et rien sans établissement")
    void lectureParLApplication() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        ligneSource(ici, UUID.randomUUID());
        ligneSource(ici, UUID.randomUUID());
        ligneSource(ailleurs, UUID.randomUUID());
        LecteurAnalytique lecteur = lecteur();

        ResultatAnalytique parEtat = cloisonnement().restreindreA(ici, () -> lecteur.lire(ici,
                lecteur.catalogue().valider(new DefinitionDeRapport("essai_demandes", List.of("etablissement", "etat"),
                        List.of(new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.CONTIENT, "cu'; drop --")),
                        true)), PageDeLecture.premieres(10)));
        ResultatAnalytique tout = cloisonnement().restreindreA(ici, () -> lecteur.lire(ici,
                lecteur.catalogue().valider(new DefinitionDeRapport("essai_demandes", List.of("etablissement", "etat"),
                        List.of(new DefinitionDeRapport.Filtre("recue_a", OperateurDeFiltre.EGAL, "2026-11-20")),
                        true)), PageDeLecture.premieres(10)));
        Integer sansEtablissement = cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () ->
                new JdbcTemplate(sourceApplicative()).queryForObject("select count(*) from analytique.essai_demandes",
                        Integer.class));

        assertThat(parEtat.lignes()).isEmpty();
        assertThat(tout.lignes()).singleElement().satisfies(ligne -> {
            assertThat(ligne.get(0).enTexte()).isEqualTo(ici.code());
            assertThat(ligne.get(2).enTexte()).isEqualTo("2");
        });
        assertThat(sansEtablissement).isZero();
    }

    @Test
    @DisplayName("le rôle applicatif ne lit pas le sel; la procédure refuse un nom ou un mot de passe hors de forme")
    void garde() {
        JdbcTemplate applicatif = new JdbcTemplate(sourceApplicative());
        IdentifiantEtablissement ici = etablissementNeuf();

        assertThatThrownBy(() -> cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () ->
                applicatif.queryForObject("select sel from secret_de_pseudonymisation", String.class)))
                .isInstanceOf(DataAccessException.class);
        for (String[] refus : List.of(new String[] {"bi_X'; drop", "Abcdefghijkmnopqrstuvwxyz2345678", "invalide"},
                new String[] {"bi_valide_1", "court", "générateur"},
                new String[] {"bi_valide_2", "Abcdefghijkmnopqrstuvwxyz234567'", "générateur"})) {
            assertThatThrownBy(() -> cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () ->
                    applicatif.update("exec analytique.ouvrir_compte ?, ?, ?, N'x', '2026-12-11'", refus[0],
                            ici.code(), refus[1]))).as(refus[0]).hasStackTraceContaining(refus[2]);
        }
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().nomPris(
                new NomDeCompteDeLecture("bi_valide_1")))).isFalse();
    }

    @Test
    @DisplayName("un nom déjà pris par un utilisateur de la base est refusé, sans rien inscrire")
    void nomDejaPris() {
        IdentifiantEtablissement ici = etablissementNeuf();
        MotDePasseDeLecture motDePasse = generateur().generer();
        CompteDeLecture compte = CompteDeLecture.accorde(NomDeCompteDeLecture.pour(ici, "double"), ici,
                "exploitation.essai", Instant.parse("2026-12-11T14:00:00Z"));
        jdbc().execute("create user [" + compte.nom().valeur() + "] without login");

        assertThatThrownBy(() -> cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> {
            registre().ouvrir(compte, motDePasse);
            return null;
        })).hasStackTraceContaining("existe déjà");
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().compte(
                compte.nom()))).isEmpty();
    }
}
