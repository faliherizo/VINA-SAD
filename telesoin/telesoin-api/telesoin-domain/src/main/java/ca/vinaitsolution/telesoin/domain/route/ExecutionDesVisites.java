package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Port de lecture de l'exécution des visites (critère 6.6, ADR-0070), offert par les services rendus : le début et
 * la fin réels de chaque visite dont le service rendu est confirmé. Les routes ne lisent pas les services rendus
 * eux-mêmes.
 */
public interface ExecutionDesVisites {

    /** Le début et la fin réels de ces visites; une visite sans réalisation confirmée est absente. */
    Map<UUID, Intervalle> de(ContexteAutorisation contexte, Collection<UUID> occurrences);
}
