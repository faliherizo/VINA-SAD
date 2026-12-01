package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;

/**
 * Paramètres d'un rapport : la période et l'axe organisationnel retenus.
 *
 * <p>Les bornes sont <strong>obligatoires</strong>, pour la même raison qu'à l'extraction : un
 * rapport « depuis le début » change de sens à chaque exécution, et deux impressions du même rapport
 * à deux semaines d'intervalle ne se comparent plus.
 */
public record PortefeuilleRapport(Instant debut, Instant fin, String codeTerritoire,
                                  String codePointDeService) {

    private static final Duration ETENDUE_MAXIMALE = Duration.ofDays(460);

    public PortefeuilleRapport {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.bornes-periode-obligatoires-rapport-sans-bornes-compare",
                    "Les bornes de période sont obligatoires : un rapport sans bornes ne se compare "
                            + "pas d'une exécution à l'autre.");
        }
        if (!debut.isBefore(fin)) {
            throw new RegleMetierViolee("refus.domaine.rapport.borne-debut-doit-preceder-borne-fin",
                    "La borne de début doit précéder la borne de fin.");
        }
        if (Duration.between(debut, fin).compareTo(ETENDUE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.rapport.periode-rapport-peut-depasser-460-jours-soit",
                    "La période d'un rapport ne peut pas dépasser 460 jours — soit la durée du "
                            + "projet pilote, marge comprise.");
        }
        codeTerritoire = normaliser(codeTerritoire);
        codePointDeService = normaliser(codePointDeService);
    }

    private static String normaliser(String code) {
        return code == null || code.isBlank() ? null : code.trim().toUpperCase();
    }

    public static PortefeuilleRapport derniersJours(int jours, Instant maintenant) {
        return new PortefeuilleRapport(maintenant.minus(Duration.ofDays(jours)), maintenant, null, null);
    }
}
