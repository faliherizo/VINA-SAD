package ca.vinaitsolution.telesoin.application.antivirus;

import ca.vinaitsolution.telesoin.application.doubles.AnalyseurDeFichiersSimule;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Analyseur antivirus simulé — contrat du port (ADR-0094)")
class AnalyseurDeFichiersSimuleTest extends ContratDeLAnalyseurDeFichiers {

    @Override
    protected AnalyseurDeFichiers analyseur() {
        return new AnalyseurDeFichiersSimule();
    }

    @Override
    protected AnalyseurDeFichiers analyseurIndisponible() {
        return new AnalyseurDeFichiersSimule().rendreIndisponible();
    }

    @Override
    protected boolean rendUnVerdict() {
        return true;
    }
}
