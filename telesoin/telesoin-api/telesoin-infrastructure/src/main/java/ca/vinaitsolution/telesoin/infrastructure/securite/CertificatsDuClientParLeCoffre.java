package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.CertificatsDuClient;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import java.time.Instant;
import java.util.Optional;

/** Échéance du certificat du client, lue au coffre (ADR-0249). Rien si le certificat manque ou est illisible. */
public class CertificatsDuClientParLeCoffre implements CertificatsDuClient {

    private final CoffreDeSecrets coffre;

    public CertificatsDuClientParLeCoffre(CoffreDeSecrets coffre) {
        this.coffre = coffre;
    }

    @Override
    public Optional<Instant> echeance(ReferenceDeSecret reference) {
        return coffre.reveler(reference).flatMap(CertificatsDuClientParLeCoffre::lisible)
                .map(CertificatDuClient::echeance);
    }

    private static Optional<CertificatDuClient> lisible(String pem) {
        try {
            return Optional.of(CertificatDuClient.lire(pem));
        } catch (AttestationRefusee illisible) {
            // L'essai de connexion dit pourquoi; ici, seulement qu'aucune échéance n'est connue.
            return Optional.empty();
        }
    }
}
