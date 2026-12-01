package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;

/**
 * Port de la transmission à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : les statistiques qui attendent d'être
 * transmises, et leur réservation au message qui les porte — une statistique n'appartient qu'à un message, et la base
 * le garantit.
 */
public interface SourcesICLSC {

    /**
     * Les statistiques non encore réservées, le plus ancien d'abord : interventions directes ou indirectes SAD
     * réalisées par un intervenant assigné, et leurs corrections, d'un usager qui porte un identifiant I-CLSC
     * (addenda 1, Q22 et Q23).
     */
    List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite);

    /**
     * Réserve la statistique au message qui la porte au journal d'interface.
     *
     * @param controle identifiant de contrôle du message HL7 (MSH-10)
     */
    void reserver(IdentifiantEtablissement etablissement, FaitICLSC fait, String controle, UUID message);
}
