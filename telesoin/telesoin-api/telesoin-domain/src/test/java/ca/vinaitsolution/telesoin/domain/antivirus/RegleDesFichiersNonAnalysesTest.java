package ca.vinaitsolution.telesoin.domain.antivirus;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * ADR-0094 : une menace n'est jamais admise, un fichier sain toujours; seul le fichier non analysé dépend de la règle.
 */
@DisplayName("Règle des fichiers non analysés (ADR-0094)")
class RegleDesFichiersNonAnalysesTest {

    @ParameterizedTest(name = "{0} et {1} : admis = {2}")
    @CsvSource({
        "REFUSER, SAIN, true",
        "REFUSER, NON_ANALYSE, false",
        "REFUSER, MENACE, false",
        "ACCEPTER_EN_LE_SIGNALANT, SAIN, true",
        "ACCEPTER_EN_LE_SIGNALANT, NON_ANALYSE, true",
        "ACCEPTER_EN_LE_SIGNALANT, MENACE, false",
    })
    @DisplayName("ce que chaque règle admet, selon le verdict")
    void admet(RegleDesFichiersNonAnalyses regle, EtatDAnalyse etat, boolean admis) {
        assertThat(regle.admet(new Analyse(etat, null))).isEqualTo(admis);
    }
}
