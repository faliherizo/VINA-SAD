package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Aucun coffre externe configuré dans cet environnement (ADR-0115) : rien n'est déposé, et l'écran le dit. */
public class CoffreDesAncragesAbsent implements CoffreDesAncrages {

    @Override
    public boolean estConfigure() {
        return false;
    }

    @Override
    public void deposer(AncrageDuJournal ancrage) {
        throw new CoffreDesAncragesInjoignable("Aucun coffre des témoins du journal n'est configuré.");
    }

    @Override
    public List<AncrageDuJournal> deposes(IdentifiantEtablissement etablissement) {
        throw new CoffreDesAncragesInjoignable("Aucun coffre des témoins du journal n'est configuré.");
    }
}
