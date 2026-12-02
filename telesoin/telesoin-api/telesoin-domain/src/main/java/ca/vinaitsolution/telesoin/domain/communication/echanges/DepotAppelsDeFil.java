package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des appels lancés depuis les fils (ADR-0182). L'état d'un appel change tant qu'il vit : il se range en entier à
 * chaque geste. Les lectures se font dans l'établissement du contexte.
 */
public interface DepotAppelsDeFil {

    void enregistrer(AppelDeFil appel);

    Optional<AppelDeFil> appel(ContexteAutorisation contexte, UUID identifiant);

    /** Les appels des fils donnés qui ne sont pas finis. */
    List<AppelDeFil> appelsVivants(ContexteAutorisation contexte, List<UUID> fils);
}
