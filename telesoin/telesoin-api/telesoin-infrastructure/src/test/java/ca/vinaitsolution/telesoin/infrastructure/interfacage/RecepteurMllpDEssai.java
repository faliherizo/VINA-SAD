package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import javax.net.ServerSocketFactory;

/**
 * Un système HL7 v2 du réseau, en doublure (US-651) : il écoute en MLLP sur la boucle locale et accuse chaque message
 * reçu ({@code MSA|AA|<identifiant de contrôle>}), comme le ferait un DCI ou un index. L'écoute est celle de
 * production ({@link EcouteurMllp}); seule la réponse est fixée par l'essai.
 */
final class RecepteurMllpDEssai implements AutoCloseable {

    private final EcouteurMllp ecouteur;

    RecepteurMllpDEssai() {
        FluxHl7 flux = new FluxHl7("recepteur-d-essai", IdentifiantEtablissement.capitaleNationale(), Set.of("TELESOIN"));
        try {
            ecouteur = new EcouteurMllp(flux, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 65_536,
                    ServerSocketFactory.getDefault(), (f, taille) -> "trop volumineux"),
                    (f, recu) -> accuser(recu)).demarrer();
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }

    private static String accuser(String recu) {
        String identifiant = MessageHl7.analyser(recu).identifiantDeControle().orElse("");
        return "MSH|^~\\&|VINA-RECEPTEUR|ESSAI|TELESOIN||20270301100000||ACK|A-" + identifiant + "|P|2.5\r"
                + "MSA|AA|" + identifiant + "\r";
    }

    int port() {
        return ecouteur.port();
    }

    @Override
    public void close() throws IOException {
        ecouteur.close();
    }
}
