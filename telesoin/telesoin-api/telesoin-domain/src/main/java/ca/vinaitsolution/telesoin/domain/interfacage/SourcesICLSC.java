package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;

/**
 * Port de la transmission à I-CLSC (critère 2.6, ADR-0064) : les faits qui attendent d'être transmis, et leur
 * réservation à un lot — un fait n'appartient qu'à un lot, et la base le garantit.
 */
public interface SourcesICLSC {

    /** Les faits non encore réservés, dont l'usager porte un identifiant I-CLSC, le plus ancien d'abord. */
    List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite);

    /** Réserve les faits du lot au message qui le porte au journal d'interface. */
    void reserver(LotICLSC lot, UUID message);
}
