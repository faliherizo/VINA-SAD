package ca.vinaitsolution.telesoin.application.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'indicateur d'utilisation réelle de la plateforme.
 *
 * <p>C'est le chiffre que l'avis demande : combien d'intervenants s'en servent vraiment. Il ne se
 * lit pas sans sa règle — « actif » peut désigner qui s'est connecté, ou qui a posé un acte
 * clinique, et les deux nombres n'ont rien à voir. La définition voyage donc avec le résultat.
 *
 * <p>La distinction entre acte clinique et simple consultation porte tout : ouvrir une file
 * d'alertes n'est pas prendre en charge un usager, et compter les deux ensemble ferait paraître
 * actif un service qui ne fait que regarder.
 */
@DisplayName("Utilisation de la plateforme")
class ConsulterUtilisationTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Journal journal;
    private ConsulterUtilisation consulter;

    @BeforeEach
    void preparer() {
        journal = new DepotsEnMemoire.Journal();
        consulter = new ConsulterUtilisation(journal, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("pilote.clinique", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation pilote() {
        return contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);
    }

    private void consigner(IdentifiantEtablissement etablissement, String auteur,
                           ActeJournalise acte, Instant quand) {
        journal.consigner(new EntreeJournal(UUID.randomUUID(), etablissement, auteur,
                Set.of(Role.ROLE_TS_INTERVENANT), acte, USAGER, quand, 12L, true));
    }

    @Test
    @DisplayName("elle compte les intervenants actifs et distingue les actes cliniques")
    void compterLUtilisation() {
        consigner(CAPITALE, "inf.tremblay", ActeJournalise.CONSULTER_DOSSIER,
                MAINTENANT.minus(Duration.ofDays(1)));
        consigner(CAPITALE, "inf.tremblay", ActeJournalise.PRENDRE_EN_CHARGE_ALERTE,
                MAINTENANT.minus(Duration.ofDays(2)));
        consigner(CAPITALE, "inf.gagnon", ActeJournalise.CONSULTER_FILE_ALERTES,
                MAINTENANT.minus(Duration.ofDays(1)));

        ConsulterUtilisation.Utilisation utilisation = consulter.executer(pilote(), null);

        assertThat(utilisation.joursDeReference()).isEqualTo(7);
        assertThat(utilisation.debut()).isEqualTo(MAINTENANT.minus(Duration.ofDays(7)));
        assertThat(utilisation.fin()).isEqualTo(MAINTENANT);
        assertThat(utilisation.intervenantsActifs()).isEqualTo(2);
        assertThat(utilisation.actesTotaux()).isEqualTo(3);
        assertThat(utilisation.actesCliniques())
                .as("ouvrir une file d'alertes n'est pas prendre en charge un usager")
                .isEqualTo(2);
    }

    @Test
    @DisplayName("la définition retenue voyage avec les chiffres")
    void definitionRetenue() {
        /*
         * « Actif » peut désigner qui s'est connecté ou qui a posé un acte clinique, et les deux
         * nombres n'ont rien à voir. Un indicateur sans sa règle ne s'interprète pas — et se
         * compare encore moins d'un établissement à l'autre.
         */
        ConsulterUtilisation.Utilisation utilisation =
                consulter.executer(pilote(), Duration.ofDays(30));

        assertThat(utilisation.definitionRetenue())
                .contains("acte clinique traçable").contains("30 derniers jours");
    }

    @Test
    @DisplayName("la répartition et le palmarès des auteurs se lisent du plus fréquent au moins")
    void repartitionOrdonnee() {
        for (int rang = 0; rang < 3; rang++) {
            consigner(CAPITALE, "inf.tremblay", ActeJournalise.CONSULTER_DOSSIER,
                    MAINTENANT.minus(Duration.ofDays(1)));
        }
        consigner(CAPITALE, "inf.gagnon", ActeJournalise.CONSULTER_FILE_ALERTES,
                MAINTENANT.minus(Duration.ofDays(1)));

        ConsulterUtilisation.Utilisation utilisation = consulter.executer(pilote(), null);

        /*
         * La séquence entière, non le seul premier élément. L'écran dessine des barres
         * proportionnelles : l'acte le plus fréquent donne l'échelle, et une liste rendue dans
         * l'ordre du catalogue plutôt que du volume ferait lire « consultation de la file » comme
         * l'activité dominante d'un service qui passe son temps dans les dossiers.
         */
        assertThat(utilisation.repartition())
                .extracting(ConsulterUtilisation.LigneActe::occurrences)
                .containsExactly(3L, 1L);
        assertThat(utilisation.repartition().getFirst().acte())
                .isEqualTo(ActeJournalise.CONSULTER_DOSSIER.name());
        assertThat(utilisation.repartition().getFirst().occurrences()).isEqualTo(3);
        assertThat(utilisation.repartition().getFirst().clinique()).isTrue();
        assertThat(utilisation.repartition().getFirst().libelle()).isNotBlank();
        assertThat(utilisation.auteurs()).extracting(ConsulterUtilisation.LigneAuteur::auteur)
                .containsExactly("inf.tremblay", "inf.gagnon");
        assertThat(utilisation.auteurs().getFirst().actesCliniques()).isEqualTo(3);
    }

    @Test
    @DisplayName("un acte antérieur à la période n'est pas compté")
    void horsDeLaPeriode() {
        consigner(CAPITALE, "inf.tremblay", ActeJournalise.CONSULTER_DOSSIER,
                MAINTENANT.minus(Duration.ofDays(30)));

        assertThat(consulter.executer(pilote(), null).actesTotaux()).isZero();
        assertThat(consulter.executer(pilote(), Duration.ofDays(60)).actesTotaux()).isEqualTo(1);
    }

    @Test
    @DisplayName("les actes d'un autre établissement ne sont jamais comptés")
    void cloisonnementParEtablissement() {
        consigner(ABITIBI, "inf.abitibi", ActeJournalise.CONSULTER_DOSSIER,
                MAINTENANT.minus(Duration.ofDays(1)));

        assertThat(consulter.executer(pilote(), null).actesTotaux()).isZero();
        assertThat(consulter.executer(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), null)
                .actesTotaux()).isEqualTo(1);
    }

    @Test
    @DisplayName("une période nulle, négative ou démesurée est refusée")
    void periodeInvalide() {
        // Une période de zéro jour rendrait un indicateur qui ne mesure rien, et une période de dix
        // ans ferait paraître actifs des comptes fermés depuis longtemps.
        assertThatThrownBy(() -> consulter.executer(pilote(), Duration.ZERO))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("strictement positive");
        assertThatThrownBy(() -> consulter.executer(pilote(), Duration.ofDays(-1)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> consulter.executer(pilote(), Duration.ofDays(401)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("400");
    }

    @Test
    @DisplayName("quatre cents jours exactement sont acceptés : la borne est incluse")
    void borneAcceptee() {
        // C'est la durée de l'évaluation plus sa clôture. Repousser le refus d'un jour trop tôt
        // rendrait le bilan de fin de projet impossible à produire depuis l'écran.
        assertThat(consulter.executer(pilote(), Duration.ofDays(400)).joursDeReference())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("l'indicateur s'ouvre au pilotage et à l'évaluation, à personne d'autre")
    void habilitations() {
        assertThat(consulter.executer(contexte(CAPITALE, Role.ROLE_TS_EXTRACTION), null))
                .isNotNull();
        assertThatThrownBy(() -> consulter.executer(
                contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), null))
                .as("le nombre d'actes par intervenante n'est pas une donnée de travail clinique")
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> consulter.executer(contexte(CAPITALE), null))
                .isInstanceOf(AccesRefuse.class);
    }
}
