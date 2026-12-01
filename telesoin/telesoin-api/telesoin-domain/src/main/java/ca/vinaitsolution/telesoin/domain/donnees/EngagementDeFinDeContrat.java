package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Ce que l'engagement de la clôture fixe une fois pour toutes : qui l'a engagée, quand, la date
 * d'expiration retenue et l'échéance de l'extraction qui en découle (Contrat 10.06).
 *
 * @param expiration point de départ du délai : la date d'expiration du contrat
 * @param echeance   dernier jour pour remettre les données à l'organisme
 */
public record EngagementDeFinDeContrat(Instant engageeA, String engageePar, LocalDate expiration,
                                       LocalDate echeance) {

    public EngagementDeFinDeContrat {
        if (engageeA == null || expiration == null || echeance == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.engagement-fin-contrat-porte-date-expiration-echeance",
                    "Un engagement de fin de contrat porte sa date, l'expiration et l'échéance.");
        }
        if (engageePar == null || engageePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.engagement-fin-contrat-nomme-compte-qui-engage",
                    "Un engagement de fin de contrat nomme le compte qui l'a engagé.");
        }
        if (echeance.isBefore(expiration)) {
            throw new RegleMetierViolee("refus.domaine.donnees.echeance-extraction-peut-preceder-expiration-contrat",
                    "L'échéance de l'extraction ne peut pas précéder l'expiration du contrat.");
        }
    }
}
