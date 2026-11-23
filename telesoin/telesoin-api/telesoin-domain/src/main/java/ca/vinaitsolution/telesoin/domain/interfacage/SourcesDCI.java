package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;

/** Port du versement au DCI (critère 19.10, ADR-0066) : les notes à verser, et leur réservation à un message. */
public interface SourcesDCI {

    /** Les notes consignées non encore réservées, la plus ancienne d'abord. */
    List<NoteATransmettre> enAttente(IdentifiantEtablissement etablissement, int limite);

    /** Réserve la note au message qui la porte au journal d'interface : une note, un message. */
    void reserver(IdentifiantEtablissement etablissement, UUID note, UUID message);
}
