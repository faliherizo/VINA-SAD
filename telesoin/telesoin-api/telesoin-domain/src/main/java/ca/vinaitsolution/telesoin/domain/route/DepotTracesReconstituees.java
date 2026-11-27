package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Les tracés reconstitués des plans antérieurs au tracé et le journal de leur reprise (critère 6.3, ADR-0144,
 * Liquibase 196), en ajout seul : la version du plan reste telle qu'elle a été planifiée.
 */
public interface DepotTracesReconstituees {

    /**
     * Au plus {@code lot} routes de l'établissement sans tracé et encore jamais reprises, des plus anciennes aux plus
     * récentes : un passage interrompu reprend exactement où il s'est arrêté.
     */
    List<RouteSansTrace> sansTrace(ContexteAutorisation contexte, TailleDeLot lot);

    /**
     * Consigne l'issue d'une route; faux si une reprise concurrente l'a déjà consignée — la première fait foi, et
     * rien ne se consigne deux fois.
     */
    boolean consigner(ContexteAutorisation contexte, ReconstitutionDeTrace reconstitution);

    /** Inscrit le bilan d'un passage au journal de la reprise. */
    void journaliser(BilanDeReprise bilan);
}
