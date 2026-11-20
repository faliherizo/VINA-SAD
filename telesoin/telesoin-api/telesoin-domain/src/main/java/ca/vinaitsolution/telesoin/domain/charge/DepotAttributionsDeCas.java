package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des attributions de cas (ADR-0045), toujours lues dans l'établissement du contexte. Tout s'y ajoute :
 * l'attribution, puis sa fin; rien ne se réécrit.
 */
public interface DepotAttributionsDeCas {

    /** Enregistre une attribution nouvelle, encore active. */
    void attribuer(AttributionDeCas attribution);

    /** Ajoute la fin d'une attribution déjà enregistrée. */
    void terminer(AttributionDeCas terminee);

    Optional<AttributionDeCas> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Toutes les attributions de l'usager, terminées comprises, de la plus ancienne à la plus récente. */
    List<AttributionDeCas> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Les attributions qui comptent dans la charge de ce jour. */
    List<AttributionDeCas> activesLe(ContexteAutorisation contexte, LocalDate jour);
}
