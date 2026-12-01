package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Port des administrations de médicaments consignées (addenda 1, Q40; ADR-0176) : en ajout seul — une administration
 * s'inscrit, ne se réécrit ni ne s'efface.
 */
public interface DepotAdministrationsDeMedicament {

    /**
     * Inscrit une administration.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si une autre administration a déjà réalisé
     *                                                                      la même prise prévue ou corrigé la même
     *                                                                      administration
     */
    void consigner(AdministrationDeMedicament administration);

    /** Les administrations du dossier de l'usager, dans l'établissement du contexte, dans un ordre quelconque. */
    List<AdministrationDeMedicament> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager);
}
