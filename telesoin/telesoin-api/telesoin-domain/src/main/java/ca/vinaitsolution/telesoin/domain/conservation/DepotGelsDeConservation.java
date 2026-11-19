package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les gels et leurs levées, en ajout seul : la levée s'ajoute au gel, elle ne l'efface pas. */
public interface DepotGelsDeConservation {

    void poser(GelDeConservation gel);

    /** Inscrit la levée d'un gel ({@link GelDeConservation#lever}); refusée si une levée existe déjà. */
    void lever(GelDeConservation leve);

    /** Les gels de l'établissement, du plus récent au plus ancien. */
    List<GelDeConservation> de(IdentifiantEtablissement etablissement);

    /** Un gel, s'il relève de cet établissement. */
    Optional<GelDeConservation> gel(IdentifiantEtablissement etablissement, UUID identifiant);
}
