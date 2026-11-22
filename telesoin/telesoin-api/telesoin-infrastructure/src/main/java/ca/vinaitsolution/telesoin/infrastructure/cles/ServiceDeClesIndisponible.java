package ca.vinaitsolution.telesoin.infrastructure.cles;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Aucun coffre configuré (développement sans bac à sable) : tout ce qui exige une clé est refusé, nommément, plutôt
 * que chiffré par une clé de fortune. La production exige un coffre au démarrage (ADR-0060).
 */
public class ServiceDeClesIndisponible implements ServiceDeCles {

    static final String MESSAGE = "Aucun service de clés n'est configuré (telesoin.cles.coffre) : le chiffrement au "
            + "repos est indisponible.";

    @Override
    public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
        throw new IllegalStateException(MESSAGE);
    }

    @Override
    public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
        throw new IllegalStateException(MESSAGE);
    }

    @Override
    public String pivoter(IdentifiantEtablissement etablissement) {
        throw new IllegalStateException(MESSAGE);
    }

    @Override
    public void detruire(IdentifiantEtablissement etablissement) {
        throw new IllegalStateException(MESSAGE);
    }
}
