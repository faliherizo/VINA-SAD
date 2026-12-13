package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import java.time.temporal.ChronoUnit;

/**
 * Où tombe un mois dans le contrat (US-630, ADR-0250) : l'année du contrat, dont le prix s'applique, et le rang du
 * mois dans cette année, de 1 à 12, qui sert au prorata du volume annuel.
 *
 * <p>Les années du contrat se comptent en <strong>mois entiers</strong> à partir du mois de son début : un relevé est
 * mensuel, et un mois ne se facture pas à deux prix. Un mois entièrement hors de la période (options exercées
 * comprises) n'a pas de relevé.
 */
public record PositionDansLeContrat(int annee, int rangDuMois) {

    public static PositionDansLeContrat de(ContratDeLicence contrat, MoisDeFacturation mois) {
        MoisDeFacturation premier = MoisDeFacturation.contenant(contrat.debut());
        if (premier.estApres(mois) || mois.premierJour().isAfter(contrat.finEffective())) {
            throw new MoisHorsContrat(mois);
        }
        long ecoules = ChronoUnit.MONTHS.between(premier.valeur(), mois.valeur());
        return new PositionDansLeContrat((int) (ecoules / 12) + 1, (int) (ecoules % 12) + 1);
    }

    /** Le premier mois de cette année du contrat : le cumul au volume part de lui. */
    public MoisDeFacturation premierMoisDeLAnnee(MoisDeFacturation mois) {
        return new MoisDeFacturation(mois.valeur().minusMonths(rangDuMois - 1L));
    }
}
