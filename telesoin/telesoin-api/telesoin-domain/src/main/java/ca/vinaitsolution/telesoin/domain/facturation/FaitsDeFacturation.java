package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Port de lecture de ce qu'il faut pour rapprocher une facture (critère 9.1, ADR-0067) : ce que la plateforme sait du
 * prestataire et de ses usagers sur la période — sans emprunter les entités des autres modules.
 */
public interface FaitsDeFacturation {

    /** Les faits du prestataire sur la période, pour les usagers que nomment ces NAM. */
    FaitsDuPrestataire faits(ContexteAutorisation contexte, UUID partenaire, LocalDate du, LocalDate au,
                             java.util.Set<String> nams);
}
