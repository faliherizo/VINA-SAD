package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Horloge, calendrier des établissements et générateur d'identifiants, injectés ensemble : les essais
 * fixent l'un et l'autre.
 *
 * <p>L'horloge date les faits (un instant n'a pas de fuseau); les délais de l'organisme, eux, sont
 * des jours civils de l'établissement concerné (DYN-05), et se lisent à l'horloge que donne
 * {@link #horlogeDe(IdentifiantEtablissement)}.
 */
public record Horodatage(Clock horloge, Supplier<UUID> identifiants, CalendrierDesEtablissements calendrier) {

    public Instant maintenant() {
        return horloge.instant();
    }

    public UUID nouvelIdentifiant() {
        return identifiants.get();
    }

    /** L'horloge au fuseau de l'établissement : ses échéances tombent à minuit chez lui. */
    public Clock horlogeDe(IdentifiantEtablissement etablissement) {
        return calendrier.horlogeDe(etablissement);
    }
}
