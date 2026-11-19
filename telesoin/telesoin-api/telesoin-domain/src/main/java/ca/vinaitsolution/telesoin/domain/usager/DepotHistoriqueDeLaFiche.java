package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Port de l'historique de la fiche (critère 3.4 du Devis), en ajout seul (ADR-0018) : on y ajoute,
 * on y lit, on n'y modifie ni n'y retire rien.
 */
public interface DepotHistoriqueDeLaFiche {

    /** Ajoute une modification; elle prend le rang suivant dans l'historique de l'usager. */
    void ajouter(ModificationDeLaFiche modification);

    /** L'historique de l'usager, de la version la plus récente à la plus ancienne. */
    List<VersionDeLaFiche> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);
}
