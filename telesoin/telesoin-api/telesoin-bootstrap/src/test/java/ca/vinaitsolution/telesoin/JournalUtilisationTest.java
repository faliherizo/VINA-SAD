package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Journal d'utilisation — section 17.3 de l'avis et question 9.
 *
 * <p>Vérifie les trois propriétés qui font la valeur de ce journal : les actes sont bien captés au
 * niveau du cas d'utilisation quel que soit le canal, la définition de l'« intervenant actif » est
 * réellement paramétrable, et le journal reste cloisonné par établissement comme le reste.
 */
@EssaiDIntegration
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:telesoin-journal;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Journal d'utilisation")
class JournalUtilisationTest {

    @Autowired
    private ConsulterFileAlertes consulterFileAlertes;

    @Autowired
    private ConsulterUtilisation consulterUtilisation;

    private ContexteAutorisation intervenant(String identifiant, IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation(identifiant, etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private ContexteAutorisation pilote(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("pilote.evaluation", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    @Test
    @DisplayName("un acte passé par un cas d'utilisation est consigné, sans passer par le contrôleur")
    void lActeEstConsigneAuNiveauDuCasDUtilisation() {
        ContexteAutorisation capitale = intervenant("inf.journal", IdentifiantEtablissement.capitaleNationale());

        // Appel direct du cas d'utilisation : aucune requête HTTP n'est émise. C'est précisément ce
        // que la décision AD-11 garantit — un acte déclenché par un ordonnanceur ou un futur client
        // mobile serait tracé de la même façon.
        consulterFileAlertes.executer(capitale, Set.of(), Pagination.premiere());

        ConsulterUtilisation.Utilisation utilisation = consulterUtilisation.executer(
                pilote(IdentifiantEtablissement.capitaleNationale()), Duration.ofDays(1));

        assertThat(utilisation.actesTotaux()).isPositive();
        assertThat(utilisation.repartition())
                .extracting(ConsulterUtilisation.LigneActe::acte)
                .contains(ActeJournalise.CONSULTER_FILE_ALERTES.name());
    }

    @Test
    @DisplayName("consulter une file n'est pas un acte clinique : cela ne rend pas l'intervenant actif")
    void consulterNeSuffitPasAEtreActif() {
        IdentifiantEtablissement abitibi = IdentifiantEtablissement.abitibiTemiscamingue();
        consulterFileAlertes.executer(intervenant("inf.passif", abitibi), Set.of(), Pagination.premiere());

        ConsulterUtilisation.Utilisation utilisation =
                consulterUtilisation.executer(pilote(abitibi), Duration.ofDays(1));

        // La distinction est le cœur de la réponse à la question 9 : une ouverture de session ou une
        // consultation de liste mesure la présence, pas l'usage clinique.
        assertThat(utilisation.repartition())
                .filteredOn(ligne -> ligne.acte().equals(ActeJournalise.CONSULTER_FILE_ALERTES.name()))
                .allSatisfy(ligne -> assertThat(ligne.clinique()).isFalse());
    }

    @Test
    @DisplayName("la définition de l'intervenant actif est paramétrable et rappelée avec les chiffres")
    void laDefinitionEstParametrable() {
        ContexteAutorisation pilote = pilote(IdentifiantEtablissement.capitaleNationale());

        assertThat(consulterUtilisation.executer(pilote, Duration.ofDays(7)).definitionRetenue())
                .contains("7 derniers jours");
        assertThat(consulterUtilisation.executer(pilote, Duration.ofDays(30)).definitionRetenue())
                .contains("30 derniers jours");
        assertThat(consulterUtilisation.executer(pilote, Duration.ofDays(30)).joursDeReference())
                .isEqualTo(30);
    }

    @Test
    @DisplayName("refuse une période absurde plutôt que de produire un chiffre trompeur")
    void refuseUnePeriodeAbsurde() {
        ContexteAutorisation pilote = pilote(IdentifiantEtablissement.capitaleNationale());

        assertThatThrownBy(() -> consulterUtilisation.executer(pilote, Duration.ofDays(0)))
                .hasMessageContaining("strictement positive");
        assertThatThrownBy(() -> consulterUtilisation.executer(pilote, Duration.ofDays(5000)))
                .hasMessageContaining("dépasser");
    }

    @Test
    @DisplayName("le journal est cloisonné par établissement, comme le reste des données")
    void leJournalEstCloisonne() {
        consulterFileAlertes.executer(
                intervenant("inf.cloisonnement", IdentifiantEtablissement.capitaleNationale()),
                Set.of(), Pagination.premiere());

        ConsulterUtilisation.Utilisation abitibi = consulterUtilisation.executer(
                pilote(IdentifiantEtablissement.abitibiTemiscamingue()), Duration.ofDays(1));

        assertThat(abitibi.auteurs())
                .extracting(ConsulterUtilisation.LigneAuteur::auteur)
                .doesNotContain("inf.cloisonnement");
    }

    @Test
    @DisplayName("un intervenant ne peut pas consulter les indicateurs d'usage de ses collègues")
    void reserveAuxPilotes() {
        assertThatThrownBy(() -> consulterUtilisation.executer(
                intervenant("inf.curieuse", IdentifiantEtablissement.capitaleNationale()),
                Duration.ofDays(7)))
                .isInstanceOf(AccesRefuse.class);
    }
}
