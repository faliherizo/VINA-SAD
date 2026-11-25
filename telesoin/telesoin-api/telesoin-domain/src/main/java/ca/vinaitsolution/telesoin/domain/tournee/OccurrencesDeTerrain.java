package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture de l'état d'une occurrence planifiée que la tournée a besoin de connaître (ADR-0050) : son
 * usager et la version de son service rendu, lus par les ports de la planification et des services rendus.
 */
public interface OccurrencesDeTerrain {

    /**
     * L'usager visé par l'occurrence, s'il y en a un.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable si l'occurrence n'existe pas dans
     *                                                                         l'établissement de la personne
     */
    Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence);

    /** Nombre de versions du service rendu de l'occurrence : 0 tant que personne ne l'a confirmé. */
    int versionDuService(ContexteAutorisation contexte, UUID occurrence);

    /**
     * Les mécanismes de confirmation offerts à la personne sur cette occurrence (critère 7.6, ADR-0118), par leur
     * nom; vide si la composition ne les connaît pas — l'appareil n'offre alors que la confirmation simple.
     */
    default List<String> mecanismes(ContexteAutorisation contexte, UUID occurrence) {
        return List.of();
    }
}
