package ca.vinaitsolution.telesoin.infrastructure.antivirus;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.antivirus.ContratDeLAnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0089, ADR-0094 : sans antivirus désigné, l'analyse dit « non analysé » et n'invente aucun verdict. */
@DisplayName("Analyseur de fichiers non branché — contrat du port (ADR-0089, ADR-0094)")
class AnalyseurDeFichiersNonBrancheTest extends ContratDeLAnalyseurDeFichiers {

    @Override
    protected AnalyseurDeFichiers analyseur() {
        return new AnalyseurDeFichiersNonBranche();
    }

    @Override
    protected AnalyseurDeFichiers analyseurIndisponible() {
        return new AnalyseurDeFichiersNonBranche();
    }

    @Override
    protected boolean rendUnVerdict() {
        return false;
    }

    @Test
    @DisplayName("répond « non analysé », jamais « sain », et dit pourquoi")
    void nonAnalyse() {
        Analyse analyse = new AnalyseurDeFichiersNonBranche().analyser("rapport.pdf", PDF_SAIN);
        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThat(analyse.detail()).isEqualTo(AnalyseurDeFichiersNonBranche.DETAIL).contains("Aucun analyseur");
    }
}
