package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.ContratDuDepotDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Addenda 1, Q40 (ADR-0176, Liquibase 218), sur la vraie base : le contrat des dépôts du suivi de la médication commun
 * aux doubles en mémoire; l'ajout seul, les liens uniques, les contraintes et le cloisonnement tenus par la base;
 * chaque colonne décrite; aucune colonne du circuit pharmaceutique; l'acte délégué ajouté aux natures que la base
 * accepte; et les administrations versées à la chronologie du dossier, que l'export complet emporte.
 */
@DisplayName("Médication en SAD sur PostgreSQL (addenda 1, Q40; ADR-0176)")
class MedicationEnSadSurPostgresTest extends SurPostgresReel {

    private static final List<String> TABLES = List.of("administration_de_medicament", "observation_de_la_medication");

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotAdministrationsDeMedicament administrations;
    @Autowired private DepotObservationsDeLaMedication observations;
    @Autowired private ConsulterLaChronologie chronologie;

    private UUID valeur(IdentifiantEtablissement etablissement, String type) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type,
                "CONTRAT-" + id.toString().substring(0, 8).toUpperCase());
        return id;
    }

    @Nested
    @DisplayName("Contrat des dépôts du suivi de la médication")
    class Contrat extends ContratDuDepotDuSuiviDeLaMedication {

        @Override
        protected DepotAdministrationsDeMedicament administrations() {
            return administrations;
        }

        @Override
        protected DepotObservationsDeLaMedication observations() {
            return observations;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }

        @Override
        protected UUID medicament(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
            return UUID.randomUUID();
        }

        @Override
        protected IdentifiantValeur voie(IdentifiantEtablissement etablissement) {
            return new IdentifiantValeur(valeur(etablissement, "voie-d-administration"));
        }

        @Override
        protected IdentifiantValeur adhesion(IdentifiantEtablissement etablissement) {
            return new IdentifiantValeur(valeur(etablissement, "adhesion-a-la-medication"));
        }
    }

    private AdministrationDeMedicament donnee(IdentifiantEtablissement ici, IdentifiantUsager usager) {
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        return new AdministrationDeMedicament(UUID.randomUUID(), new AdministrationDeMedicament.Visee(usager, ici,
                UUID.randomUUID()), new AdministrationDeMedicament.Geste(IssueDAdministration.DONNEE, Optional.empty(),
                Optional.of(le.minusSeconds(60)), Optional.of("1 comprimé"),
                new IdentifiantValeur(valeur(ici, "voie-d-administration")), Optional.empty()),
                new AdministrationDeMedicament.Consignation("inf.annie", le), Optional.empty(), Optional.empty());
    }

    @Test
    @DisplayName("la base refuse de réécrire et d'effacer; les tables sont cloisonnées, décrites, sans circuit pharmaceutique")
    void ajoutSeulEtCloisonnement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        administrations.consigner(donnee(ici, usager));

        assertThatThrownBy(() -> jdbc.update("update administration_de_medicament set dose = '2' where usager_id = ?",
                usager.valeur())).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from administration_de_medicament where usager_id = ?",
                usager.valeur())).isInstanceOf(DataAccessException.class);
        for (String table : TABLES) {
            assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = ?", Boolean.class,
                    table)).as(table).isTrue();
            assertThat(jdbc.queryForObject("select count(*) from pg_attribute a join pg_class c on c.oid = a.attrelid "
                    + "where c.relname = ? and a.attnum > 0 and not a.attisdropped "
                    + "and col_description(c.oid, a.attnum) is null", Long.class, table))
                    .as("colonnes sans commentaire : " + table).isZero();
            assertThat(jdbc.queryForList("select column_name from information_schema.columns where table_name = ?",
                    String.class, table)).isNotEmpty().noneMatch(colonne -> colonne.contains("valid")
                    || colonne.contains("prepar") || colonne.contains("distribu") || colonne.contains("pharmac"));
        }
    }

    @Test
    @DisplayName("la base tient l'issue : une prise donnée sans heure ni dose est refusée, même hors du domaine")
    void contraintes() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID voie = valeur(ici, "voie-d-administration");
        assertThatThrownBy(() -> jdbc.update("insert into administration_de_medicament (identifiant, etablissement, "
                + "usager_id, medicament_id, issue, voie_valeur_id, consignee_par, consignee_le) values (?, ?, ?, ?, "
                + "'DONNEE', ?, 'essai', now())", UUID.randomUUID(), ici.code(), UUID.randomUUID(), UUID.randomUUID(),
                voie)).isInstanceOf(DataAccessException.class).hasMessageContaining("ck_administration_donnee");
        assertThatThrownBy(() -> jdbc.update("insert into regle_de_consignation (identifiant, etablissement, nature, "
                + "reference, motif_correction_exige, definie_par, definie_a) values (?, ?, 'PREPARATION_PHARMACEUTIQUE', "
                + "'volet', false, 'essai', now())", UUID.randomUUID(), ici.code()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_regle_de_consignation_nature");
        jdbc.update("insert into regle_de_consignation (identifiant, etablissement, nature, reference, "
                + "motif_correction_exige, definie_par, definie_a) values (?, ?, 'ADMINISTRATION_DE_MEDICAMENT', ?, false, "
                + "'essai', now())", UUID.randomUUID(), ici.code(), voie.toString());
    }

    @Test
    @DisplayName("les administrations sont datées à la chronologie du dossier, sous « Médication »")
    void chronologie() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        AdministrationDeMedicament donnee = donnee(ici, usager);
        administrations.consigner(donnee);
        ContexteAutorisation pilote = new ContexteAutorisation("pilote.essai", ici, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));

        assertThat(chronologie.executer(pilote, usager)).anySatisfy(entree -> {
            assertThat(entree.identifiant()).isEqualTo(donnee.identifiant().toString());
            assertThat(entree.nature()).isEqualTo(ConsulterLaChronologie.Nature.MEDICATION);
            assertThat(entree.titre()).startsWith("Administration donnée");
            assertThat(entree.detail()).isEqualTo("1 comprimé");
        });
    }
}
