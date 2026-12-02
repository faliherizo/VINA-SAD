package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.evaluation.ConsulterDictionnaire;
import ca.vinaitsolution.telesoin.application.evaluation.ExtraireJeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Extraction des jeux de données d'évaluation — section 16 de l'avis et question 14.
 *
 * <p>Ces tests portent sur les trois propriétés dont dépend l'exploitabilité des données : le
 * dictionnaire décrit exactement les colonnes produites, les pseudonymes sont stables d'une
 * extraction à l'autre, et une extraction sans période est refusée plutôt que d'être servie.
 */
@EssaiDIntegration
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:telesoin-extraction;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "telesoin.evaluation.sel-pseudonymisation=sel-de-test-suffisamment-long"})
@ActiveProfiles("dev")
@DisplayName("Extraction des données d'évaluation")
class ExtractionDonneesTest {

    @Autowired
    private ExtraireJeuDeDonnees extraireJeuDeDonnees;

    @Autowired
    private ConsulterDictionnaire consulterDictionnaire;

    private ContexteAutorisation evaluateur() {
        return new ContexteAutorisation("equipe.evaluation",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_EXTRACTION));
    }

    private PeriodeExtraction toutLeProjet() {
        Instant fin = Instant.now();
        return new PeriodeExtraction(fin.minus(Duration.ofDays(365)), fin);
    }

    private List<List<String>> extraire(JeuDeDonnees jeu) {
        List<List<String>> lignes = new ArrayList<>();
        extraireJeuDeDonnees.executer(evaluateur(), jeu, toutLeProjet(), lignes::add);
        return lignes;
    }

    @Nested
    @DisplayName("Dictionnaire")
    class Dictionnaire {

        @Test
        @DisplayName("décrit chaque colonne de chaque jeu, sans exception")
        void decritChaqueColonne() {
            List<ConsulterDictionnaire.JeuDecrit> dictionnaire =
                    consulterDictionnaire.executer(evaluateur());

            assertThat(dictionnaire).hasSize(JeuDeDonnees.values().length);
            assertThat(dictionnaire).allSatisfy(jeu -> {
                assertThat(jeu.colonnes()).isNotEmpty();
                assertThat(jeu.colonnes()).allSatisfy(colonne -> {
                    assertThat(colonne.description()).isNotBlank();
                    assertThat(colonne.type()).isNotBlank();
                });
            });
        }

        @Test
        @DisplayName("le nombre de colonnes décrites correspond aux colonnes extraites")
        void leDictionnaireCorrespondAuxDonnees() {
            // C'est l'intérêt d'engendrer le dictionnaire depuis le catalogue plutôt que de le
            // rédiger à part : les deux ne peuvent pas diverger.
            for (JeuDeDonnees jeu : JeuDeDonnees.values()) {
                List<List<String>> lignes = extraire(jeu);
                assertThat(lignes).allSatisfy(ligne ->
                        assertThat(ligne).hasSameSizeAs(jeu.entetes()));
            }
        }
    }

    @Nested
    @DisplayName("Pseudonymisation")
    class Pseudonymisation {

        @Test
        @DisplayName("est stable : deux extractions successives se recoupent")
        void estStable() {
            List<List<String>> premiere = extraire(JeuDeDonnees.SUIVIS);
            List<List<String>> seconde = extraire(JeuDeDonnees.SUIVIS);

            assertThat(premiere).isNotEmpty();
            assertThat(premiere.stream().map(List::getFirst).toList())
                    .isEqualTo(seconde.stream().map(List::getFirst).toList());
        }

        @Test
        @DisplayName("ne laisse apparaître aucun identifiant d'usager en clair")
        void aucunIdentifiantEnClair() {
            for (JeuDeDonnees jeu : JeuDeDonnees.values()) {
                assertThat(extraire(jeu)).allSatisfy(ligne ->
                        assertThat(ligne.getFirst())
                                .as("la première colonne doit être un pseudonyme, pas un UUID")
                                .doesNotMatch("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-.*"));
            }
        }

        @Test
        @DisplayName("refuse un sel trop court, qui rendrait le condensat réversible")
        void refuseUnSelTropCourt() {
            IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());

            assertThatThrownBy(() -> Pseudonyme.de(usager, "court"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins");
        }

        @Test
        @DisplayName("deux usagers différents ne partagent pas le même pseudonyme")
        void pseudonymesDistincts() {
            String sel = "sel-de-test-suffisamment-long";
            assertThat(Pseudonyme.de(new IdentifiantUsager(UUID.randomUUID()), sel))
                    .isNotEqualTo(Pseudonyme.de(new IdentifiantUsager(UUID.randomUUID()), sel));
        }
    }

    @Nested
    @DisplayName("Bornes et autorisation")
    class BornesEtAutorisation {

        @Test
        @DisplayName("refuse une extraction sans période")
        void refuseSansPeriode() {
            assertThatThrownBy(() -> new PeriodeExtraction(null, Instant.now()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("période");
        }

        @Test
        @DisplayName("refuse une période démesurée plutôt que de servir une extraction ingérable")
        void refuseUnePeriodeDemesuree() {
            Instant fin = Instant.now();
            assertThatThrownBy(() -> new PeriodeExtraction(fin.minus(Duration.ofDays(2000)), fin))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("découpez");
        }

        @Test
        @DisplayName("refuse une période inversée")
        void refuseUnePeriodeInversee() {
            Instant maintenant = Instant.now();
            assertThatThrownBy(() ->
                    new PeriodeExtraction(maintenant, maintenant.minus(Duration.ofDays(1))))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("réserve l'extraction aux rôles habilités")
        void reserveAuxRolesHabilites() {
            ContexteAutorisation intervenant = new ContexteAutorisation("inf.curieuse",
                    IdentifiantEtablissement.capitaleNationale(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT));

            assertThatThrownBy(() -> extraireJeuDeDonnees.executer(intervenant, JeuDeDonnees.MESURES,
                    toutLeProjet(), ligne -> { }))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("cloisonne l'extraction par établissement")
        void cloisonneParEtablissement() {
            ContexteAutorisation abitibi = new ContexteAutorisation("equipe.evaluation",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_EXTRACTION));

            List<List<String>> lignes = new ArrayList<>();
            extraireJeuDeDonnees.executer(abitibi, JeuDeDonnees.SUIVIS, toutLeProjet(), lignes::add);

            // Le pseudonyme, puis la version du sel sous laquelle il est calculé (ADR-0101; 0 : développement).
            int rangDeLEtablissement = JeuDeDonnees.SUIVIS.entetes().indexOf("etablissement");
            int rangDeLaVersion = JeuDeDonnees.SUIVIS.entetes().indexOf("version_du_sel");
            assertThat(lignes).allSatisfy(ligne -> {
                assertThat(ligne.get(rangDeLEtablissement)).isEqualTo("SQ-AT");
                assertThat(ligne.get(rangDeLaVersion)).isEqualTo("0");
            });
        }
    }

    @Test
    @DisplayName("les mesures extraites portent le délai de transmission, donnée de connectivité")
    void lesMesuresPortentLeDelaiDeTransmission() {
        List<List<String>> mesures = extraire(JeuDeDonnees.MESURES);
        int rangDuDelai = JeuDeDonnees.MESURES.entetes().indexOf("delai_transmission_secondes");

        assertThat(mesures).isNotEmpty();
        assertThat(mesures).allSatisfy(ligne ->
                assertThat(ligne.get(rangDuDelai)).matches("-?\\d+"));
    }
}
