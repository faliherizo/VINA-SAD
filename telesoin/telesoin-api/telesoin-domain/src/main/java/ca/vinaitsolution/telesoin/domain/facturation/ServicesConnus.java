package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Set;

/** Port de lecture des codes de service que l'établissement connaît, codes externes compris (ADR-0110). */
public interface ServicesConnus {

    Set<String> codes(ContexteAutorisation contexte);
}
