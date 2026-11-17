package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal.CompteurAuteur;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Journal d'utilisation sur PostgreSQL.
 *
 * <p>Le Contrat (10.12) exige des journaux qui démontrent la <strong>date</strong> et
 * l'<strong>auteur</strong> de chaque opération : ce sont les deux propriétés que l'aller-retour
 * vérifie en premier.
 */
@DisplayName("Journal d'utilisation sur PostgreSQL")
class DepotJournalSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotJournal depot;

    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;
    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private final Instant debut = t0.minus(Duration.ofHours(1));
    private final Instant fin = t0.plus(Duration.ofHours(1));

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("gestionnaire", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private EntreeJournal entree(String auteur, ActeJournalise acte, boolean reussi, Instant quand,
                                 Set<Role> roles, IdentifiantUsager usager) {
        return new EntreeJournal(UUID.randomUUID(), etablissement, auteur, roles, acte, usager,
                quand, 12, reussi);
    }

    private EntreeJournal entree(String auteur, ActeJournalise acte, boolean reussi) {
        return entree(auteur, acte, reussi, t0, Set.of(Role.ROLE_TS_INTERVENANT), null);
    }

    @Test
    @DisplayName("une entrée se relit avec sa date, son auteur, ses rôles et l'usager concerné")
    void allerRetour() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        depot.consigner(entree("inf.tremblay", ActeJournalise.CONSULTER_DOSSIER, true, t0,
                Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION), usager));

        EntreeJournal relue = depot.consulter(contexte, debut, fin, new Pagination(0, 10))
                .elements().getFirst();

        assertThat(relue.auteur()).isEqualTo("inf.tremblay");
        assertThat(relue.survenuA()).isEqualTo(t0);
        assertThat(relue.rolesDeLAuteur())
                .containsExactlyInAnyOrder(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        assertThat(relue.usagerConcerne()).isEqualTo(usager);
        assertThat(relue.acte()).isEqualTo(ActeJournalise.CONSULTER_DOSSIER);
        assertThat(relue.dureeMillisecondes()).isEqualTo(12);
        assertThat(relue.reussi()).isTrue();
    }

    @Test
    @DisplayName("une entrée système sans rôle ni usager se relit sans rôle ni usager")
    void sansRoleNiUsager() {
        depot.consigner(entree("systeme", ActeJournalise.CONSULTER_COHORTE, true, t0, Set.of(), null));

        EntreeJournal relue = depot.consulter(contexte, debut, fin, new Pagination(0, 10))
                .elements().getFirst();

        assertThat(relue.rolesDeLAuteur()).isEmpty();
        assertThat(relue.usagerConcerne()).isNull();
    }

    @Test
    @DisplayName("la consultation est bornée dans le temps, triée du plus récent, et cloisonnée")
    void consultationBorneeTrieeCloisonnee() {
        depot.consigner(entree("a", ActeJournalise.CONSULTER_DOSSIER, true, t0, Set.of(), null));
        depot.consigner(entree("b", ActeJournalise.CONSULTER_DOSSIER, true,
                t0.plus(Duration.ofMinutes(1)), Set.of(), null));
        depot.consigner(entree("hors-periode", ActeJournalise.CONSULTER_DOSSIER, true,
                t0.minus(Duration.ofDays(3)), Set.of(), null));
        ContexteAutorisation autre = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));

        var page = depot.consulter(contexte, debut, fin, new Pagination(0, 10));

        assertThat(page.elements()).extracting(EntreeJournal::auteur).containsExactly("b", "a");
        assertThat(page.total()).isEqualTo(2);
        assertThat(depot.consulter(autre, debut, fin, new Pagination(0, 10)).elements()).isEmpty();
    }

    @Test
    @DisplayName("un auteur actif a réussi au moins un acte clinique dans la période")
    void auteursActifs() {
        depot.consigner(entree("clinique.reussi", ActeJournalise.CONSULTER_DOSSIER, true));
        depot.consigner(entree("clinique.reussi", ActeJournalise.CONSULTER_ALERTE, true));
        depot.consigner(entree("clinique.echoue", ActeJournalise.CONSULTER_DOSSIER, false));
        depot.consigner(entree("non.clinique", ActeJournalise.CONSULTER_COHORTE, true));

        assertThat(depot.compterAuteursActifs(contexte, debut, fin)).isEqualTo(1);
    }

    @Test
    @DisplayName("la répartition compte chaque acte de la période")
    void repartition() {
        depot.consigner(entree("a", ActeJournalise.CONSULTER_DOSSIER, true));
        depot.consigner(entree("b", ActeJournalise.CONSULTER_DOSSIER, false));
        depot.consigner(entree("a", ActeJournalise.CONSULTER_COHORTE, true));

        assertThat(depot.repartitionParActe(contexte, debut, fin))
                .containsEntry(ActeJournalise.CONSULTER_DOSSIER, 2L)
                .containsEntry(ActeJournalise.CONSULTER_COHORTE, 1L)
                .hasSize(2);
    }

    @Test
    @DisplayName("par auteur : actes cliniques réussis puis total, du plus actif au moins actif")
    void parAuteur() {
        depot.consigner(entree("peu", ActeJournalise.CONSULTER_COHORTE, true));
        depot.consigner(entree("beaucoup", ActeJournalise.CONSULTER_DOSSIER, true));
        depot.consigner(entree("beaucoup", ActeJournalise.CONSULTER_ALERTE, true));
        depot.consigner(entree("beaucoup", ActeJournalise.CONSULTER_DOSSIER, false));

        assertThat(depot.actesParAuteur(contexte, debut, fin, 10)).containsExactly(
                new CompteurAuteur("beaucoup", 2, 3), new CompteurAuteur("peu", 0, 1));
        assertThat(depot.actesParAuteur(contexte, debut, fin, 1)).hasSize(1);
    }
}
