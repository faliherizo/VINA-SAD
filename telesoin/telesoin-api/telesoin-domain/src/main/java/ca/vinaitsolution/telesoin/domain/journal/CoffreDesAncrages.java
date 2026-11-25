package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port du coffre externe, en écriture unique, des témoins du journal (Devis 16.14, ADR-0115).
 *
 * <p>Contrat : un témoin déposé ne se modifie ni ne se retire avant l'échéance du verrou; redéposer le même témoin
 * n'en ajoute pas un second; {@link #deposes} rend tout ce qui a été déposé, y compris ce qu'un marqueur de
 * suppression masquerait.
 */
public interface CoffreDesAncrages {

    /** Faux si aucun coffre n'est configuré : rien n'est alors déposé, et l'écran le dit. */
    boolean estConfigure();

    /** @throws CoffreDesAncragesInjoignable si le coffre ne répond pas, refuse, ou n'est pas verrouillé */
    void deposer(AncrageDuJournal ancrage);

    /** @throws CoffreDesAncragesInjoignable si le coffre ne répond pas ou refuse */
    List<AncrageDuJournal> deposes(IdentifiantEtablissement etablissement);
}
