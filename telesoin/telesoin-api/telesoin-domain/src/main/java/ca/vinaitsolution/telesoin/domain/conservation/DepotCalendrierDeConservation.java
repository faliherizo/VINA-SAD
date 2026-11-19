package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Les versions des règles du calendrier, en ajout seul : une version ne se modifie ni ne se retire. */
public interface DepotCalendrierDeConservation {

    void ajouter(RegleDeConservation regle);

    List<RegleDeConservation> de(IdentifiantEtablissement etablissement);
}
