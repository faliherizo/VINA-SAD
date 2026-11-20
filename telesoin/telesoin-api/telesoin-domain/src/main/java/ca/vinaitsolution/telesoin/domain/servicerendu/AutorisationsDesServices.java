package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture du « service autorisé » (critère 7.4, ADR-0043) : ce qu'autorisent une demande de
 * services (lot C1) ou un plan d'intervention (lot D1), dans l'établissement du contexte. Le suivi ne lit
 * ni demande ni plan; une source introuvable n'autorise rien.
 */
public interface AutorisationsDesServices {

    Optional<Autorisation> parLaDemande(ContexteAutorisation contexte, UUID demande);

    Optional<Autorisation> parLePlan(ContexteAutorisation contexte, UUID plan, LocalDate jour);
}
