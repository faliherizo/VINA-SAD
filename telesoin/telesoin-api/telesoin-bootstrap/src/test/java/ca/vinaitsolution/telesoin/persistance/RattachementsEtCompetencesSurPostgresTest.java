package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Lot E2 (ADR-0040) — les deux lectures dont dépend l'assignation, sur la vraie base : une intervention ne
 * se rattache qu'à la demande ou au plan de son propre usager, dans son établissement; une compétence
 * reconnue deux fois ne fait qu'une ligne, et une liste d'intervenants vide ne lit rien.
 */
@DisplayName("Rattachements d'une intervention et compétences des intervenants sur PostgreSQL (lot E2)")
class RattachementsEtCompetencesSurPostgresTest extends SurPostgresReel {

    @Autowired private RattachementsDeLUsager rattachements;
    @Autowired private DepotCompetencesDesIntervenants competences;
    @Autowired private JdbcTemplate jdbc;

    private IdentifiantEtablissement ici;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement();
        contexte = new ContexteAutorisation("planif.essai", ici, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private UUID usager(String marque) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'DOSSIER_CLINIQUE', ?, 'essai')",
                usager, ici.code(), "N" + UUID.randomUUID().toString().substring(0, 8), "Nom-" + marque,
                "Prenom-" + marque, java.sql.Date.valueOf(LocalDate.of(1950, 1, 2)), Timestamp.from(Instant.now()));
        return usager;
    }

    private UUID seul(String table, UUID usager) {
        return jdbc.queryForObject("select identifiant from " + table + " where usager_id = ?", UUID.class, usager);
    }

    @Test
    @DisplayName("la demande et le plan ne se rattachent qu'à leur usager, dans leur établissement")
    void rattachements() {
        UUID louise = usager("louise");
        UUID autre = usager("autre");
        DemandesDEssai.peupler(jdbc, ici, louise, "rattachement");
        PlansDInterventionDEssai.peupler(jdbc, ici, louise, "rattachement");
        UUID demande = seul("demande_service", louise);
        UUID plan = seul("plan_intervention", louise);

        assertThat(rattachements.demandeDe(contexte, demande, new IdentifiantUsager(louise))).isTrue();
        assertThat(rattachements.planDe(contexte, plan, new IdentifiantUsager(louise))).isTrue();
        assertThat(rattachements.demandeDe(contexte, demande, new IdentifiantUsager(autre))).isFalse();
        assertThat(rattachements.planDe(contexte, plan, new IdentifiantUsager(autre))).isFalse();
        assertThat(rattachements.demandeDe(contexte, UUID.randomUUID(), new IdentifiantUsager(louise))).isFalse();

        ContexteAutorisation ailleurs = new ContexteAutorisation("planif.essai", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
        assertThat(rattachements.demandeDe(ailleurs, demande, new IdentifiantUsager(louise))).isFalse();
        assertThat(rattachements.planDe(ailleurs, plan, new IdentifiantUsager(louise))).isFalse();
    }

    @Test
    @DisplayName("une compétence reconnue deux fois ne fait qu'une ligne; une liste vide ne lit rien; retirée, elle "
            + "ne l'est qu'une fois")
    void competences() {
        UUID valeur = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'competence', 'SOINS-DE-PLAIE', null, 99, true)", valeur, ici.code());
        IdentifiantValeur plaie = new IdentifiantValeur(valeur);
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.MICROS);
        CompetenceDIntervenant reconnue = new CompetenceDIntervenant(ici, "inf.tremblay", plaie, "pilote", maintenant);

        competences.attribuer(reconnue);
        competences.attribuer(reconnue);

        assertThat(competences.de(contexte, "inf.tremblay")).hasSize(1);
        assertThat(competences.reconnuesDeChacun(contexte, List.of("inf.tremblay", "inf.gagnon")))
                .containsEntry("inf.tremblay", List.of(reconnue))
                .containsEntry("inf.gagnon", List.of());
        assertThat(competences.reconnuesDeChacun(contexte, List.of())).isEmpty();
        assertThat(competences.retirer(contexte, "inf.tremblay", plaie)).as("retirée").isTrue();
        assertThat(competences.retirer(contexte, "inf.tremblay", plaie)).as("déjà retirée").isFalse();
        assertThat(competences.de(contexte, "inf.tremblay")).isEmpty();
    }

    @Test
    @DisplayName("US-582 : la date de validité s'écrit, se renouvelle, se relit en une fois et par échéance")
    void competencesAEcheance() {
        UUID valeur = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'competence', 'RCR', null, 98, true)", valeur, ici.code());
        IdentifiantValeur rcr = new IdentifiantValeur(valeur);
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.MICROS);
        LocalDate echeance = LocalDate.of(2026, 12, 10);

        competences.attribuer(new CompetenceDIntervenant(ici, "inf.gagnon", rcr, "pilote", maintenant,
                Optional.of(LocalDate.of(2026, 11, 20))));
        competences.attribuer(new CompetenceDIntervenant(ici, "inf.gagnon", rcr, "pilote", maintenant,
                Optional.of(echeance)));

        assertThat(competences.de(contexte, "inf.gagnon")).singleElement()
                .satisfies(lue -> assertThat(lue.valideJusquau()).contains(echeance));
        assertThat(competences.reconnuesDeChacun(contexte, List.of("inf.gagnon", "personne")))
                .containsEntry("personne", List.of())
                .hasEntrySatisfying("inf.gagnon", siennes -> assertThat(siennes).singleElement()
                        .satisfies(lue -> assertThat(lue.valideJusquau()).contains(echeance)));
        assertThat(competences.reconnuesDeChacun(contexte, List.of())).isEmpty();
        assertThat(competences.echeantAuPlusTard(contexte, echeance)).extracting(CompetenceDIntervenant::intervenant)
                .containsExactly("inf.gagnon");
        assertThat(competences.echeantAuPlusTard(contexte, echeance.minusDays(1))).isEmpty();
    }
}
