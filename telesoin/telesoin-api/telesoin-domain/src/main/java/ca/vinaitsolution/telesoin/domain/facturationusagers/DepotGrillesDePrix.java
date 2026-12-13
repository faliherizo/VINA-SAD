package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Port des grilles de prix, versionnées en ajout seul (US-630, ADR-0250). */
public interface DepotGrillesDePrix {

    /** La version en vigueur : la plus récente. */
    Optional<GrilleDePrix> enVigueur(IdentifiantEtablissement etablissement);

    /** La version de ce numéro, celle qu'un relevé clos a appliquée. */
    Optional<GrilleDePrix> version(IdentifiantEtablissement etablissement, int version);

    /** Toutes les versions, de la plus récente à la plus ancienne. */
    List<GrilleDePrix> versions(IdentifiantEtablissement etablissement);

    /**
     * Ajoute une version.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si ce numéro existe déjà : deux saisies
     *         simultanées n'en gardent qu'une
     */
    void ajouter(GrilleDePrix grille);
}
