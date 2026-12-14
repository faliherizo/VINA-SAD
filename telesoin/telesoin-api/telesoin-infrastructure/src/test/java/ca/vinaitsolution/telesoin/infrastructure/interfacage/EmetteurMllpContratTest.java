package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.application.interfacage.ContratDeLEmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.net.SocketFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;

/** Le contrat de l'émetteur HL7 joué contre l'émetteur MLLP, vers un récepteur MLLP d'essai (US-651). */
@DisplayName("Émetteur MLLP vers un récepteur d'essai — contrat du port (ADR-0066, US-651)")
class EmetteurMllpContratTest extends ContratDeLEmetteurHl7 {

    private final RecepteurMllpDEssai recepteur = new RecepteurMllpDEssai();

    @AfterEach
    void arreter() throws IOException {
        recepteur.close();
    }

    private static EmetteurMllp vers(int port) {
        return new EmetteurMllp(new EmetteurMllp.Destination("127.0.0.1", port, StandardCharsets.UTF_8,
                Duration.ofSeconds(5), SocketFactory.getDefault(), EmetteurMllp.ACCUSE_MAXIMAL_PAR_DEFAUT));
    }

    @Override
    protected EmetteurHl7 emetteur() {
        return vers(recepteur.port());
    }

    @Override
    protected EmetteurHl7 emetteurSansReponse() {
        return vers(1);
    }
}
