package ca.vinaitsolution.telesoin.application.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.evaluation.DepotExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Extraction des jeux d'évaluation et dictionnaire qui les décrit.
 *
 * <p>Les deux cas d'utilisation n'étaient éprouvés que par HTTP, donc dans un contexte où le filtre
 * de sécurité décide en premier. C'est insuffisant : le jour où un appelant les invoquerait sans
 * passer par la couche web — une tâche planifiée, un autre module — la seule barrière restante
 * serait celle qui vit ici. Elle doit donc être vérifiée ici.
 */
@DisplayName("Extraction et dictionnaire d'évaluation")
class ExtractionEtDictionnaireTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final PeriodeExtraction PERIODE = new PeriodeExtraction(
            Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z"));

    private static ContexteAutorisation contexte(Role... roles) {
        return new ContexteAutorisation("qui", CIUSSS, Set.of(), Set.of(roles));
    }

    private static final SelUniqueDeDeveloppement DEVELOPPEMENT = new SelUniqueDeDeveloppement("sel-d-essai-assez-long");

    /** Enregistre ce qui lui a été demandé : c'est ce qui prouve que l'appel a bien eu lieu. */
    private static final class ExtractionEnMemoire implements DepotExtraction {

        private final List<String> appels = new ArrayList<>();

        @Override
        public void parcourir(ContexteAutorisation contexte, JeuDeDonnees jeu,
                              PeriodeExtraction periode, SelDePseudonymisation sel,
                              Consumer<List<String>> consommateur) {
            appels.add(jeu.name() + "@" + sel.version());
            consommateur.accept(List.of("une", "ligne"));
        }
    }

    @Test
    @DisplayName("l'extraction remet les lignes au consommateur, au fil de la lecture")
    void extractionEnFlux() {
        // Le cas d'utilisation ne renvoie rien : renvoyer une liste annulerait le bénéfice du flux.
        // Ce qui se vérifie est donc que le consommateur a bien été appelé.
        ExtractionEnMemoire depot = new ExtractionEnMemoire();
        List<List<String>> recues = new ArrayList<>();

        new ExtraireJeuDeDonnees(depot, DEVELOPPEMENT).executer(contexte(Role.ROLE_TS_EXTRACTION),
                JeuDeDonnees.MESURES, PERIODE, recues::add);

        assertThat(depot.appels).as("le sel de l'établissement, version comprise").containsExactly("MESURES@0");
        assertThat(recues).containsExactly(List.of("une", "ligne"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_EXTRACTION", "ROLE_TS_PILOTAGE"})
    @DisplayName("l'extraction est ouverte à l'évaluation et au pilotage")
    void extractionAutorisee(Role role) {
        ExtractionEnMemoire depot = new ExtractionEnMemoire();

        new ExtraireJeuDeDonnees(depot, DEVELOPPEMENT).executer(contexte(role), JeuDeDonnees.ALERTES, PERIODE,
                ligne -> { });

        assertThat(depot.appels).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_INTERVENANT", "ROLE_TS_USAGER",
            "ROLE_TS_PROCHE", "ROLE_TS_INSCRIPTION", "ROLE_TS_PARC", "ROLE_TS_ADMINISTRATION"})
    @DisplayName("l'extraction est refusée à qui n'évalue pas — sans qu'une ligne ne sorte")
    void extractionRefusee(Role role) {
        /*
         * Un refus qui laisserait passer une ligne avant de lever ne serait pas un refus : les
         * données seraient déjà chez l'appelant. La garde précède donc le parcours, et le double
         * est là pour le prouver — il n'a rien été demandé.
         */
        ExtractionEnMemoire depot = new ExtractionEnMemoire();
        List<List<String>> recues = new ArrayList<>();

        assertThatThrownBy(() -> new ExtraireJeuDeDonnees(depot, DEVELOPPEMENT).executer(contexte(role),
                JeuDeDonnees.MESURES, PERIODE, recues::add))
                .isInstanceOf(AccesRefuse.class);

        assertThat(depot.appels).isEmpty();
        assertThat(recues).isEmpty();
    }

    @Test
    @DisplayName("le dictionnaire décrit chaque jeu, colonnes comprises")
    void dictionnaireComplet() {
        // Le dictionnaire est engendré depuis le même catalogue que les colonnes extraites : c'est
        // ce qui empêche la documentation et l'extraction de diverger.
        List<ConsulterDictionnaire.JeuDecrit> jeux =
                new ConsulterDictionnaire().executer(contexte(Role.ROLE_TS_EXTRACTION));

        assertThat(jeux).hasSize(JeuDeDonnees.values().length);
        for (ConsulterDictionnaire.JeuDecrit jeu : jeux) {
            assertThat(jeu.nom()).isNotBlank();
            assertThat(jeu.description()).isNotBlank();
            assertThat(jeu.colonnes()).isNotEmpty();
            assertThat(jeu.colonnes())
                    .allSatisfy(colonne -> {
                        assertThat(colonne.nom()).isNotBlank();
                        assertThat(colonne.description()).isNotBlank();
                        assertThat(colonne.type()).isNotBlank();
                    });
        }
    }

    @Test
    @DisplayName("les colonnes décrites sont exactement celles extraites, dans le même ordre")
    void dictionnaireAlignéSurLExtraction() {
        /*
         * L'alignement est la seule propriété qui compte vraiment : une ligne extraite est une
         * liste de valeurs sans étiquette, et c'est le dictionnaire qui dit à quoi chacune
         * correspond. Décalé d'une colonne, il fait lire une saturation comme une tension.
         */
        List<ConsulterDictionnaire.JeuDecrit> jeux =
                new ConsulterDictionnaire().executer(contexte(Role.ROLE_TS_PILOTAGE));

        for (JeuDeDonnees jeu : JeuDeDonnees.values()) {
            ConsulterDictionnaire.JeuDecrit decrit = jeux.stream()
                    .filter(candidat -> candidat.nom().equals(jeu.nom()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Jeu non décrit : " + jeu));

            assertThat(decrit.colonnes().stream().map(ConsulterDictionnaire.ColonneDecrite::nom))
                    .as("colonnes du jeu %s", jeu)
                    .containsExactlyElementsOf(jeu.entetes());
        }
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_INTERVENANT", "ROLE_TS_USAGER",
            "ROLE_TS_PROCHE", "ROLE_TS_PARC"})
    @DisplayName("le dictionnaire est refusé à qui ne peut pas extraire")
    void dictionnaireRefuse(Role role) {
        // Le dictionnaire nomme et décrit les données extractibles : l'ouvrir plus largement que
        // l'extraction elle-même renseignerait sur ce qui existe à qui ne peut pas l'obtenir.
        assertThatThrownBy(() -> new ConsulterDictionnaire().executer(contexte(role)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une période inversée est refusée par le domaine, avant tout parcours")
    void periodeInversee() {
        assertThatThrownBy(() -> new PeriodeExtraction(PERIODE.fin(), PERIODE.debut()))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> new PeriodeExtraction(PERIODE.debut(),
                PERIODE.debut().plus(Duration.ofDays(10_000))))
                .isInstanceOf(RuntimeException.class);
    }
}
