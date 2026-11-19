package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.SituationDeLAcces;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Lot TI 12 — critère 16.7 du Devis sur la vraie base (Liquibase 083, ADR-0037) : l'accès, ses portées, ses
 * décisions et ses actes relus tels qu'écrits; une décision concurrente refusée par la clé; registres en
 * ajout seul.
 */
@DisplayName("Accès de soutien sur PostgreSQL (critère 16.7)")
class SoutienSurPostgresTest extends SurPostgresReel {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotAccesDeSoutien depot;
    @Autowired private RegistreDesActesDeSoutien actes;

    private static final Instant DEMANDE = Instant.now().truncatedTo(ChronoUnit.MICROS);

    private AccesDeSoutien demander(IdentifiantEtablissement ici) {
        AccesDeSoutien acces = AccesDeSoutien.demander(UUID.randomUUID(), ici, "soutien.pg",
                new DemandeDeSoutien("Diagnostic", "BIL-PG-1", Set.of(PorteeDuSoutien.CONFIGURATION,
                        PorteeDuSoutien.JOURNAL), 3), 8, DEMANDE);
        depot.demander(acces);
        return acces;
    }

    @Test
    @DisplayName("l'accès, ses portées, ses décisions et ses actes se relisent tels qu'écrits")
    void allerRetour() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        AccesDeSoutien demande = demander(ici);
        AccesDeSoutien approuve = demande.approuver("admin.pg", 2, DEMANDE.plusSeconds(60));
        depot.decider(approuve);
        AccesDeSoutien revoque = approuve.revoquer("admin.pg", "Close", DEMANDE.plusSeconds(120));
        depot.decider(revoque);
        actes.consigner(approuve.utiliser(UUID.randomUUID(), "soutien.pg", PorteeDuSoutien.JOURNAL,
                DEMANDE.plusSeconds(90)));

        AccesDeSoutien relu = depot.acces(demande.identifiant()).orElseThrow();
        assertThat(relu.demande()).isEqualTo(demande.demande());
        assertThat(relu.demandeLe()).isEqualTo(DEMANDE);
        assertThat(relu.decisions()).isEqualTo(revoque.decisions());
        assertThat(relu.situationLe(DEMANDE.plusSeconds(180))).isEqualTo(SituationDeLAcces.REVOQUE);
        assertThat(depot.de(ici)).extracting(AccesDeSoutien::identifiant).containsExactly(demande.identifiant());
        assertThat(depot.tous()).extracting(AccesDeSoutien::identifiant).contains(demande.identifiant());
        assertThat(actes.de(ici, demande.identifiant())).singleElement()
                .satisfies(acte -> assertThat(acte.portee()).isEqualTo(PorteeDuSoutien.JOURNAL));
        assertThat(actes.de(nouvelEtablissement(), demande.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("une seconde décision au même rang est refusée; un accès sans décision n'a rien à consigner")
    void decisionConcurrente() {
        AccesDeSoutien demande = demander(nouvelEtablissement());
        depot.decider(demande.refuser("admin.a", "Non", DEMANDE.plusSeconds(10)));

        assertThatThrownBy(() -> depot.decider(demande.approuver("admin.b", null, DEMANDE.plusSeconds(11))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autre personne");
        assertThatThrownBy(() -> depot.decider(demande)).isInstanceOf(RegleMetierViolee.class);
        assertThat(depot.acces(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("ajout seul : accès, portées, décisions et actes refusent modification et suppression")
    void ajoutSeul() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        AccesDeSoutien approuve = demander(ici).approuver("admin.pg", null, DEMANDE.plusSeconds(5));
        depot.decider(approuve);
        actes.consigner(approuve.utiliser(UUID.randomUUID(), "soutien.pg", PorteeDuSoutien.CONFIGURATION,
                DEMANDE.plusSeconds(6)));

        for (String table : new String[] {"acces_de_soutien", "acces_de_soutien_portee", "decision_sur_acces_de_soutien",
                "acte_sous_acces_de_soutien"}) {
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ici.code()))
                    .as(table).hasMessageContaining("ajout seul");
            assertThatThrownBy(() -> jdbc.update("update " + table + " set etablissement = etablissement "
                    + "where etablissement = ?", ici.code())).as(table).hasMessageContaining("ajout seul");
        }
        assertThatThrownBy(() -> jdbc.update("insert into decision_sur_acces_de_soutien (acces, rang, etablissement, "
                + "nature, par, decidee_le) values (?, 2, ?, 'APPROBATION', 'x', now())", approuve.identifiant(),
                ici.code())).as("rang 2 réservé à la révocation").hasMessageContaining("ck_decision_sur_acces_de_soutien");
    }
}
