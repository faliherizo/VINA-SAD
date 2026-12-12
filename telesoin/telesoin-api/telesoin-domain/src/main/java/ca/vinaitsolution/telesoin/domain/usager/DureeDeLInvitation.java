package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;

/**
 * La durée de vie d'une invitation au portail, paramètre de l'établissement (US-642, ADR-0244) : 72 heures par défaut,
 * de quoi couvrir une fin de semaine; d'une heure à sept jours (ASVS V2.3.1 : une expiration courte).
 */
public record DureeDeLInvitation(Duration duree) {

    public static final int HEURES_PAR_DEFAUT = 72;
    public static final int HEURES_MINIMUM = 1;
    public static final int HEURES_MAXIMUM = 168;

    public DureeDeLInvitation {
        if (duree == null || duree.compareTo(Duration.ofHours(HEURES_MINIMUM)) < 0
                || duree.compareTo(Duration.ofHours(HEURES_MAXIMUM)) > 0) {
            throw new RegleMetierViolee("refus.domaine.usager.duree-d-invitation-hors-bornes",
                    "La durée d'une invitation au portail va de {{minimum}} à {{maximum}} heures.",
                    ParametreDeRefus.nombre("minimum", HEURES_MINIMUM),
                    ParametreDeRefus.nombre("maximum", HEURES_MAXIMUM));
        }
    }

    public static DureeDeLInvitation enHeures(int heures) {
        return new DureeDeLInvitation(Duration.ofHours(heures));
    }

    public static DureeDeLInvitation parDefaut() {
        return enHeures(HEURES_PAR_DEFAUT);
    }
}
