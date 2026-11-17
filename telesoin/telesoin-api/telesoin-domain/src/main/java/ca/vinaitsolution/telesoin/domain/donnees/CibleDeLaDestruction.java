package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;

/**
 * Portée d'une instruction, et l'usager visé quand elle n'en vise qu'un.
 *
 * <p>L'usager est présent si et seulement si la portée est {@link PorteeDeLaDestruction#USAGER} :
 * une destruction d'établissement qui nommerait un usager, ou l'inverse, serait ambiguë sur ce qui
 * doit disparaître — et l'ambiguïté, ici, ne se tranche pas après coup.
 */
public record CibleDeLaDestruction(PorteeDeLaDestruction portee, Optional<UUID> usager) {

    public CibleDeLaDestruction {
        if (portee == null || usager == null) {
            throw new RegleMetierViolee("Une instruction de destruction dit ce qu'elle vise.");
        }
        if ((portee == PorteeDeLaDestruction.USAGER) != usager.isPresent()) {
            throw new RegleMetierViolee(
                    "Une destruction ciblée nomme son usager; une destruction de l'établissement n'en nomme aucun.");
        }
    }

    public static CibleDeLaDestruction usager(UUID usager) {
        return new CibleDeLaDestruction(PorteeDeLaDestruction.USAGER, Optional.ofNullable(usager));
    }

    public static CibleDeLaDestruction etablissement() {
        return new CibleDeLaDestruction(PorteeDeLaDestruction.ETABLISSEMENT, Optional.empty());
    }

    public boolean toutLEtablissement() {
        return portee == PorteeDeLaDestruction.ETABLISSEMENT;
    }
}
