package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

/**
 * Une version publiée d'un gabarit de note et son retrait, s'il en a un (critère 4.10, US-615, ADR-0219) : ce
 * que l'écran d'administration montre de chaque version.
 */
public record VersionDeGabarit(GabaritDeNote gabarit, Optional<RetraitDeVersion> retrait) {

    /** Où en est une version publiée à un instant donné. */
    public enum Etat {
        /** Publiée, proposée aux intervenantes que son ciblage décrit. */
        PROPOSEE,
        /** Retrait consigné, daté à l'avenir : encore proposée jusqu'à son effet. */
        RETRAIT_PREVU,
        /** Retirée — par un retrait daté qui a pris effet, ou par une version inactive d'avant US-615. */
        RETIREE
    }

    public VersionDeGabarit {
        if (gabarit == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.gabarit-porte-son-identifiant-son-etablissement",
                    "Un gabarit porte son identifiant et son établissement.");
        }
        retrait = retrait == null ? Optional.empty() : retrait;
    }

    /** La version, avec son retrait pris parmi ceux de l'établissement. */
    public static VersionDeGabarit parmi(GabaritDeNote gabarit, Collection<RetraitDeVersion> retraits) {
        return new VersionDeGabarit(gabarit, gabarit.retraitParmi(retraits));
    }

    public Etat etatA(Instant instant) {
        if (!gabarit.actif() || retrait.filter(consigne -> consigne.estEffectifA(instant)).isPresent()) {
            return Etat.RETIREE;
        }
        return retrait.isPresent() ? Etat.RETRAIT_PREVU : Etat.PROPOSEE;
    }
}
