package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Les gardes du schéma métier sur SQL Server réel (Liquibase 304 et 305; US-609-g, ADR-0228) : ce que PostgreSQL
 * admet par ses fonctions plpgsql, SQL Server l'admet, et rien de plus.
 *
 * <p>Le mécanisme s'éprouve sur des tables d'essai (schéma {@code essai_gardes}) mises en ajout seul ou en clôture
 * unique par les procédures mêmes du journal : suppression de fin de contrat, de dossier d'usager, de pièce jointe,
 * établissement lu chez un parent, refus des paramètres incohérents. Les déclencheurs écrits à la main (tentatives,
 * journal d'utilisation, historisation des rattachements) s'éprouvent sur leurs tables réelles. Tout se passe sous le
 * contournement {@code fin-de-contrat}, celui de l'effaceur : il lève le cloisonnement, jamais une garde.
 */
@DisplayName("Gardes du schéma métier, sur SQL Server (fin de contrat, destruction, clôture unique, historisation)")
class GardesDuSchemaMetierSurSqlServerTest extends SurSqlServerReel {

    private static boolean prepare;

    private static synchronized void preparer() {
        if (prepare) {
            return;
        }
        JdbcTemplate administrateur = new JdbcTemplate(source());
        administrateur.execute("""
                if schema_id('essai_gardes') is null exec('create schema essai_gardes');
                if object_id('essai_gardes.ligne') is null
                    create table essai_gardes.ligne (id int not null primary key, etablissement varchar(32) not null,
                        usager_id uniqueidentifier null, piece_id uniqueidentifier null, libelle nvarchar(40) not null);
                if object_id('essai_gardes.enfant') is null
                    create table essai_gardes.enfant (id int not null primary key, ligne_id int not null,
                        libelle nvarchar(40) not null);
                if object_id('essai_gardes.cloturable') is null
                    create table essai_gardes.cloturable (id int not null primary key, etablissement varchar(32) not null,
                        libelle nvarchar(40) not null, annulee_par nvarchar(40) null, annulee_a datetime2(6) null);
                if object_id('essai_gardes.sans_etablissement') is null
                    create table essai_gardes.sans_etablissement (id int not null primary key);
                """);
        administrateur.execute("""
                exec telesoin_inalterabilite.mettre_en_ajout_seul N'essai_gardes', N'ligne', N'La ligne d''essai',
                    'fin-de-contrat', @usager = N'usager_id', @piece = N'piece_id';
                exec telesoin_inalterabilite.mettre_en_ajout_seul N'essai_gardes', N'enfant', N'L''enfant d''essai',
                    'fin-de-contrat', @usager = N'usager_id', @parent = N'ligne', @vers_parent = N'ligne_id',
                    @cle_du_parent = N'id';
                exec telesoin_inalterabilite.mettre_en_cloture_unique N'essai_gardes', N'cloturable', N'La ligne close',
                    N'annulee_a', N'annulee_par, annulee_a';
                """);
        prepare = true;
    }

    /** Une connexion de l'effaceur : contournement fin-de-contrat, annonce posée par l'essai, retirée au retour. */
    private static void commeLEffaceur(Consumer<JdbcTemplate> geste) {
        preparer();
        try (Connection connexion = source().getConnection()) {
            JdbcTemplate effaceur = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            effaceur.update("exec sys.sp_set_session_context @key = N'telesoin.contournement', @value = N'fin-de-contrat'");
            try {
                geste.accept(effaceur);
            } finally {
                effaceur.update("exec sys.sp_set_session_context @key = N'telesoin.contournement', @value = null");
                annoncer(effaceur, null);
            }
        } catch (SQLException echec) {
            throw new IllegalStateException(echec);
        }
    }

    private static void annoncer(JdbcTemplate effaceur, Object instruction) {
        effaceur.update("exec sys.sp_set_session_context @key = N'telesoin.destruction_en_cours', @value = ?",
                instruction == null ? null : instruction.toString());
    }

    private static String etablissement(JdbcTemplate jdbc, String etat) {
        String code = "GA-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into dbo.etablissement (code, nom, inscrit_a, inscrit_par, etat) "
                + "values (?, ?, sysutcdatetime(), 'essai', ?)", code, "Gardes " + code, etat);
        return code;
    }

    private static UUID instruction(JdbcTemplate jdbc, String etablissement, String portee, UUID usager) {
        UUID identifiant = UUID.randomUUID();
        jdbc.update("insert into dbo.instruction_destruction (identifiant, etablissement, portee, usager, donnee_par, "
                + "recue_le, echeance, consignee_par, consignee_a) values (?, ?, ?, ?, 'Organisme', "
                + "cast(sysutcdatetime() as date), cast(sysutcdatetime() as date), 'essai', sysutcdatetime())",
                identifiant.toString(), etablissement, portee, usager == null ? null : usager.toString());
        return identifiant;
    }

    private static int ligne(JdbcTemplate jdbc, String etablissement, UUID usager, UUID piece) {
        int id = (int) (System.nanoTime() & 0x3fffffff);
        jdbc.update("insert into essai_gardes.ligne (id, etablissement, usager_id, piece_id, libelle) "
                + "values (?, ?, ?, ?, 'essai')", id, etablissement, usager == null ? null : usager.toString(),
                piece == null ? null : piece.toString());
        return id;
    }

    private static void supprimer(JdbcTemplate jdbc, String table, int id) {
        jdbc.update("delete from essai_gardes." + table + " where id = ?", id);
    }

    @Test
    @DisplayName("fin de contrat : suppression admise pour l'établissement clôturé annoncé, et pour lui seul")
    void finDeContrat() {
        commeLEffaceur(jdbc -> {
            String clos = etablissement(jdbc, "CLOTURE");
            String actif = etablissement(jdbc, "ACTIF");
            int aDetruire = ligne(jdbc, clos, null, null);
            int voisine = ligne(jdbc, actif, null, null);

            assertThatThrownBy(() -> supprimer(jdbc, "ligne", aDetruire)).isInstanceOf(DataAccessException.class)
                    .hasStackTraceContaining("La ligne d'essai est en ajout seul : DELETE refusé sur ligne.");
            annoncer(jdbc, "pas-une-instruction");
            assertThatThrownBy(() -> supprimer(jdbc, "ligne", aDetruire)).isInstanceOf(DataAccessException.class);

            UUID instruction = instruction(jdbc, clos, "ETABLISSEMENT", null);
            // PostgreSQL n'admet que ^[0-9a-f-]{36}$ : la même instruction en capitales n'est pas une annonce.
            annoncer(jdbc, instruction.toString().toUpperCase(java.util.Locale.ROOT));
            assertThatThrownBy(() -> supprimer(jdbc, "ligne", aDetruire)).isInstanceOf(DataAccessException.class);
            annoncer(jdbc, instruction);
            assertThatThrownBy(() -> jdbc.update("update essai_gardes.ligne set libelle = 'x' where id = ?",
                    aDetruire)).hasStackTraceContaining("UPDATE refusé");
            assertThatThrownBy(() -> supprimer(jdbc, "ligne", voisine)).isInstanceOf(DataAccessException.class);
            supprimer(jdbc, "ligne", aDetruire);

            assertThat(jdbc.queryForObject("select count(*) from essai_gardes.ligne where id in (?, ?)",
                    Integer.class, aDetruire, voisine)).isOne();
        });
    }

    @Test
    @DisplayName("fin de contrat : un établissement encore actif, ou une destruction déjà journalisée, n'admet rien")
    void finDeContratCloseOuPrematuree() {
        commeLEffaceur(jdbc -> {
            String actif = etablissement(jdbc, "ACTIF");
            int ligneActive = ligne(jdbc, actif, null, null);
            annoncer(jdbc, instruction(jdbc, actif, "ETABLISSEMENT", null));
            assertThatThrownBy(() -> supprimer(jdbc, "ligne", ligneActive)).isInstanceOf(DataAccessException.class);

            String clos = etablissement(jdbc, "CLOTURE");
            int ligneClose = ligne(jdbc, clos, null, null);
            UUID terminee = instruction(jdbc, clos, "ETABLISSEMENT", null);
            jdbc.update("insert into dbo.journal_effacement (instruction, etablissement, executee_par, debut, fin, "
                    + "methode, conserver_jusqu_au, fuseau, sessions) values (?, ?, 'essai', sysutcdatetime(), "
                    + "sysutcdatetime(), 'essai', cast(sysutcdatetime() as date), 'America/Toronto', 'NON_TRAITEES')",
                    terminee.toString(), clos);
            annoncer(jdbc, terminee);
            assertThatThrownBy(() -> supprimer(jdbc, "ligne", ligneClose)).isInstanceOf(DataAccessException.class);
        });
    }

    @Test
    @DisplayName("destruction d'un dossier : les lignes de cet usager seulement, dans son établissement")
    void destructionDUnUsager() {
        commeLEffaceur(jdbc -> {
            String actif = etablissement(jdbc, "ACTIF");
            UUID usager = UUID.randomUUID();
            int sienne = ligne(jdbc, actif, usager, null);
            int autre = ligne(jdbc, actif, UUID.randomUUID(), null);
            annoncer(jdbc, instruction(jdbc, actif, "USAGER", usager));

            assertThatThrownBy(() -> supprimer(jdbc, "ligne", autre)).isInstanceOf(DataAccessException.class);
            supprimer(jdbc, "ligne", sienne);

            assertThat(jdbc.queryForObject("select count(*) from essai_gardes.ligne where id = ?", Integer.class,
                    sienne)).isZero();
        });
    }

    @Test
    @DisplayName("destruction de pièces jointes : la pièce visée de l'usager seulement")
    void destructionDePieces() {
        commeLEffaceur(jdbc -> {
            String actif = etablissement(jdbc, "ACTIF");
            UUID usager = UUID.randomUUID();
            UUID piece = UUID.randomUUID();
            int visee = ligne(jdbc, actif, usager, piece);
            int epargnee = ligne(jdbc, actif, usager, UUID.randomUUID());
            UUID instruction = instruction(jdbc, actif, "PIECES_JOINTES", usager);
            jdbc.update("insert into dbo.piece_visee_par_destruction (instruction, piece_id, etablissement, usager) "
                    + "values (?, ?, ?, ?)", instruction.toString(), piece.toString(), actif, usager.toString());
            annoncer(jdbc, instruction);

            assertThatThrownBy(() -> supprimer(jdbc, "ligne", epargnee)).isInstanceOf(DataAccessException.class);
            assertThatCode(() -> supprimer(jdbc, "ligne", visee)).doesNotThrowAnyException();
        });
    }

    @Test
    @DisplayName("une ligne sans établissement le lit chez son parent")
    void etablissementDuParent() {
        commeLEffaceur(jdbc -> {
            String clos = etablissement(jdbc, "CLOTURE");
            String actif = etablissement(jdbc, "ACTIF");
            int parentClos = ligne(jdbc, clos, null, null);
            int parentActif = ligne(jdbc, actif, null, null);
            jdbc.update("insert into essai_gardes.enfant (id, ligne_id, libelle) values (?, ?, 'a'), (?, ?, 'b')",
                    parentClos, parentClos, parentActif, parentActif);
            annoncer(jdbc, instruction(jdbc, clos, "ETABLISSEMENT", null));

            assertThatThrownBy(() -> supprimer(jdbc, "enfant", parentActif))
                    .hasStackTraceContaining("L'enfant d'essai est en ajout seul");
            supprimer(jdbc, "enfant", parentClos);
            supprimer(jdbc, "ligne", parentClos);
        });
    }

    @Test
    @DisplayName("clôture unique : une seule mise à jour, qui renseigne la clôture et ne touche à rien d'autre")
    void clotureUnique() {
        commeLEffaceur(jdbc -> {
            String actif = etablissement(jdbc, "ACTIF");
            int id = (int) (System.nanoTime() & 0x3fffffff);
            jdbc.update("insert into essai_gardes.cloturable (id, etablissement, libelle) values (?, ?, 'ouverte')", id,
                    actif);

            assertThatThrownBy(() -> jdbc.update("update essai_gardes.cloturable set libelle = 'réécrite' where id = ?", id))
                    .hasStackTraceContaining("La ligne close se clôt une seule fois");
            assertThatThrownBy(() -> jdbc.update(
                    "update essai_gardes.cloturable set annulee_par = 'x' where id = ?", id))
                    .isInstanceOf(DataAccessException.class);
            assertThatThrownBy(() -> jdbc.update("update essai_gardes.cloturable set annulee_a = sysutcdatetime(), "
                    + "libelle = 'autre' where id = ?", id)).isInstanceOf(DataAccessException.class);
            jdbc.update("update essai_gardes.cloturable set annulee_par = 'essai', annulee_a = sysutcdatetime() "
                    + "where id = ?", id);
            assertThatThrownBy(() -> jdbc.update("update essai_gardes.cloturable set annulee_par = 'encore' where id = ?",
                    id)).isInstanceOf(DataAccessException.class);
            assertThatThrownBy(() -> supprimer(jdbc, "cloturable", id)).hasStackTraceContaining("DELETE refusé");
        });
    }

    @Test
    @DisplayName("clôture unique : supprimée par la destruction de fin de contrat de son établissement")
    void clotureUniqueEnFinDeContrat() {
        commeLEffaceur(jdbc -> {
            String clos = etablissement(jdbc, "CLOTURE");
            int id = (int) (System.nanoTime() & 0x3fffffff);
            jdbc.update("insert into essai_gardes.cloturable (id, etablissement, libelle) values (?, ?, 'ouverte')", id,
                    clos);
            annoncer(jdbc, instruction(jdbc, clos, "ETABLISSEMENT", null));

            supprimer(jdbc, "cloturable", id);
        });
    }

    @Test
    @DisplayName("les procédures refusent un paramètre incohérent en le nommant")
    void refusDesProcedures() {
        preparer();
        JdbcTemplate jdbc = jdbc();
        List<String[]> refus = List.of(
                new String[] {"exec telesoin_inalterabilite.mettre_en_ajout_seul N'essai_gardes', N'ligne', N'x', "
                        + "'jamais', @usager = N'usager_id'", "ne nomme ni usager"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_ajout_seul N'essai_gardes', N'enfant', N'x', "
                        + "'fin-de-contrat', @parent = N'absent', @vers_parent = N'ligne_id', @cle_du_parent = N'id'",
                        "Parent inconnu"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_ajout_seul N'essai_gardes', N'ligne', N'x', "
                        + "'fin-de-contrat', @usager = N'patient'", "Colonne inconnue"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_ajout_seul N'essai_gardes', "
                        + "N'sans_etablissement', N'x', 'fin-de-contrat'", "Colonne inconnue"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_cloture_unique N'essai_gardes', N'absente', "
                        + "N'x', N'annulee_a', N'annulee_a'", "Table inconnue"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_cloture_unique N'essai_gardes', N'cloturable', "
                        + "N'', N'annulee_a', N'annulee_a'", "Libellé du registre obligatoire"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_cloture_unique N'essai_gardes', N'cloturable', "
                        + "N'x', N'fermee_a', N'annulee_a'", "Colonne inconnue"},
                new String[] {"exec telesoin_inalterabilite.mettre_en_cloture_unique N'essai_gardes', "
                        + "N'sans_etablissement', N'x', N'id', N'id'", "Colonne inconnue"});

        for (String[] cas : refus) {
            assertThatThrownBy(() -> jdbc.execute(cas[0])).as(cas[0]).hasStackTraceContaining(cas[1]);
        }
    }

    @Test
    @DisplayName("tentatives sur compte inconnu : en ajout seul, épurables passé treize mois")
    void tentativesSurCompteInconnu() {
        commeLEffaceur(jdbc -> {
            String ancienne = UUID.randomUUID().toString();
            String recente = UUID.randomUUID().toString();
            jdbc.update("insert into dbo.tentative_sur_compte_inconnu (identifiant, survenue_a, empreinte, voie) values "
                    + "(?, dateadd(month, -14, sysutcdatetime()), 'e1', 'MOT_DE_PASSE'), "
                    + "(?, sysutcdatetime(), 'e2', 'MOT_DE_PASSE')", ancienne, recente);

            assertThatThrownBy(() -> jdbc.update(
                    "update dbo.tentative_sur_compte_inconnu set voie = 'x' where identifiant = ?", ancienne))
                    .hasStackTraceContaining("tentatives sur compte inconnu est en ajout seul");
            assertThatThrownBy(() -> jdbc.update(
                    "delete from dbo.tentative_sur_compte_inconnu where identifiant = ?", recente))
                    .isInstanceOf(DataAccessException.class);
            jdbc.update("delete from dbo.tentative_sur_compte_inconnu where identifiant = ?", ancienne);
        });
    }

    @Test
    @DisplayName("le journal d'utilisation ne se modifie pas; il ne se supprime que par la fin de contrat")
    void journalDUtilisation() {
        commeLEffaceur(jdbc -> {
            String clos = etablissement(jdbc, "CLOTURE");
            String id = UUID.randomUUID().toString();
            jdbc.update("insert into dbo.journal_utilisation (id, etablissement, auteur, acte, survenu_a, duree_ms, "
                    + "reussi) values (?, ?, 'essai', 'CONSULTATION', sysutcdatetime(), 3, 1)", id, clos);

            assertThatThrownBy(() -> jdbc.update("update dbo.journal_utilisation set duree_ms = 4 where id = ?", id))
                    .hasStackTraceContaining("Le journal d'utilisation est en ajout seul : UPDATE refusé.");
            assertThatThrownBy(() -> jdbc.update("delete from dbo.journal_utilisation where id = ?", id))
                    .hasStackTraceContaining("DELETE refusé");
            annoncer(jdbc, instruction(jdbc, clos, "ETABLISSEMENT", null));
            jdbc.update("delete from dbo.journal_utilisation where id = ?", id);
        });
    }

    @Test
    @DisplayName("historisation : chaque changement de territoire d'un usager s'inscrit, une réécriture identique non")
    void historisationDesRattachements() {
        commeLEffaceur(jdbc -> {
            String actif = etablissement(jdbc, "ACTIF");
            String usager = UUID.randomUUID().toString();
            jdbc.update("insert into dbo.rattachement_usager (usager_id, etablissement, code_territoire) "
                    + "values (?, ?, null)", usager, actif);
            jdbc.update("update dbo.rattachement_usager set code_territoire = 'T-1' where usager_id = ?", usager);
            jdbc.update("update dbo.rattachement_usager set code_territoire = 'T-1' where usager_id = ?", usager);
            jdbc.update("delete from dbo.rattachement_usager where usager_id = ?", usager);

            List<String> historique = jdbc.queryForList("""
                    select concat(operation, ':', coalesce(territoire_avant, '-'), '>', coalesce(territoire_apres, '-'))
                      from dbo.historique_rattachement_usager where usager_id = ? order by identifiant
                    """, String.class, usager);
            assertThat(historique).containsExactly("INSERT:->-", "UPDATE:->T-1", "DELETE:T-1>-");
        });
    }

    @Test
    @DisplayName("les neuf vues analytiques se lisent, et ne montrent rien sans compte de lecture")
    void vuesAnalytiques() {
        preparer();
        List<String> vues = jdbc().queryForList("""
                select name from sys.views where schema_id = schema_id('analytique') and name not like 'essai%'
                 order by name
                """, String.class);

        assertThat(vues).containsExactly("demandes", "evaluations", "heures_autorisees", "mandats", "notes",
                "occurrences", "orientations", "plans", "services_rendus");
        for (String vue : vues) {
            assertThat(jdbc().queryForObject("select count(*) from analytique." + vue, Integer.class)).as(vue).isZero();
        }
        // Comme sur PostgreSQL (272), libelle() lit la langue « fr-CA », celle de tous les libellés (309).
        commeLEffaceur(jdbc -> {
            String soins = jdbc.queryForObject("select top 1 cast(v.id as varchar(36)) from dbo.valeur_referentiel v "
                    + "where v.code = N'SURVEILLANCE'", String.class);
            assertThat(jdbc.queryForObject("select analytique.libelle(?)", String.class, soins))
                    .as("valeur des données de référence").isNotBlank()
                    .isEqualTo(jdbc.queryForObject("select libelle from dbo.libelle_referentiel where valeur_id = ? "
                            + "and langue = N'fr-CA'", String.class, soins));
            // Toute valeur de référence a son libellé fr-CA : une valeur neuve, sans libellé, dans le même référentiel.
            String valeur = java.util.UUID.randomUUID().toString();
            jdbc.update("insert into dbo.valeur_referentiel (id, etablissement, type_cle, code, ordre, actif) "
                    + "select ?, etablissement, type_cle, ?, 999, 1 from dbo.valeur_referentiel where id = ?", valeur,
                    "ESSAI-" + valeur.substring(0, 8), soins);
            assertThat(jdbc.queryForObject("select analytique.libelle(?)", String.class, valeur)).isNull();
            jdbc.update("insert into dbo.libelle_referentiel (valeur_id, langue, libelle) values (?, N'fr', N'Évalué')",
                    valeur);
            assertThat(jdbc.queryForObject("select analytique.libelle(?)", String.class, valeur))
                    .as("une autre langue ne compte pas").isNull();
            jdbc.update("insert into dbo.libelle_referentiel (valeur_id, langue, libelle) values (?, N'fr-CA', "
                    + "N'Évalué')", valeur);
            assertThat(jdbc.queryForObject("select analytique.libelle(?)", String.class, valeur)).isEqualTo("Évalué");
            assertThat(jdbc.queryForObject("select analytique.libelle(newid())", String.class)).isNull();
        });
    }
}
