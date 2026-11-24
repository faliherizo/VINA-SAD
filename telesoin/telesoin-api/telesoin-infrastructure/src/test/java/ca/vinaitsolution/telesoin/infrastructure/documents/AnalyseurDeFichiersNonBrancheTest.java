package ca.vinaitsolution.telesoin.infrastructure.documents;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partenaire.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0089 : sans antivirus choisi par l'organisme, l'analyse dit « non analysé » et n'invente aucun verdict. */
@DisplayName("Analyseur de fichiers non branché (critère 8.4, ADR-0089)")
class AnalyseurDeFichiersNonBrancheTest {

    @Test
    @DisplayName("répond « non analysé », jamais « sain », quel que soit le fichier")
    void nonAnalyse() {
        PieceDeposeeParLePartenaire.Analyse analyse = new AnalyseurDeFichiersNonBranche().analyser("rapport.pdf",
                "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThat(analyse.detail()).isEqualTo(AnalyseurDeFichiersNonBranche.DETAIL).contains("Aucun analyseur");
    }
}
