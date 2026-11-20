package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.UUID;

/**
 * Ce qu'une intervention planifiée peut citer de son usager (critère 5.2, ADR-0040) : une demande de
 * services (lot C1) ou un plan d'intervention (lot D1). Port de lecture étroit : la planification ne lit
 * ni demande ni plan, elle vérifie seulement que l'identifiant cité est bien celui de cet usager, dans
 * l'établissement du contexte — les modules des demandes et des plans restent facultatifs.
 */
public interface RattachementsDeLUsager {

    boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager);

    boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager);
}
