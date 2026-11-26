package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/** Les versions des grilles tarifaires et leurs tarifs, en ajout seul (critère 9.1, US-469). */
public interface DepotGrillesTarifaires {

    /** Consigne la version et ses tarifs ensemble; un numéro déjà pris est refusé. */
    void mettreEnVigueur(GrilleTarifaire grille, List<Tarif> tarifs);

    /** Les versions du prestataire, la plus récente d'abord. */
    List<GrilleTarifaire> duPartenaire(ContexteAutorisation contexte, UUID partenaire);
}
