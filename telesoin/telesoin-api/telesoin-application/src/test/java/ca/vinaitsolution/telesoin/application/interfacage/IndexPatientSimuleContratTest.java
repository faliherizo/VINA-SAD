package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.application.doubles.IndexPatientSimule;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import org.junit.jupiter.api.DisplayName;

/** L'index patient simulé des essais de l'application tient le contrat de l'émetteur HL7 (US-651). */
@DisplayName("Index patient simulé — contrat de l'émetteur HL7 (ADR-0111, US-651)")
class IndexPatientSimuleContratTest extends ContratDeLEmetteurHl7 {

    @Override
    protected EmetteurHl7 emetteur() {
        return new IndexPatientSimule();
    }

    @Override
    protected EmetteurHl7 emetteurSansReponse() {
        IndexPatientSimule muet = new IndexPatientSimule();
        muet.muet = true;
        return muet;
    }
}
