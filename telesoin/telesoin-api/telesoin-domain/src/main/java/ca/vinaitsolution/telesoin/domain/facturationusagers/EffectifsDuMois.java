package ca.vinaitsolution.telesoin.domain.facturationusagers;

/**
 * Les effectifs d'un mois, par usager distinct (US-630, ADR-0250).
 *
 * @param actifsAuDebut          usagers dont un suivi est ouvert le premier jour du mois
 * @param nouveaux               usagers dont un suivi commence dans le mois, sans suivi ouvert le premier jour
 * @param termines               usagers dont un suivi se clôt dans le mois, sans suivi ouvert le dernier jour
 * @param actifsALaFin           usagers dont un suivi est ouvert le dernier jour du mois
 * @param facturablesCourtTerme  usagers facturables en court terme
 * @param facturablesLongTerme   usagers facturables en long terme, bascules comprises
 * @param basculesEnLongTerme    parmi eux, ceux dont un suivi court terme a dépassé trois mois
 */
public record EffectifsDuMois(int actifsAuDebut, int nouveaux, int termines, int actifsALaFin,
                              int facturablesCourtTerme, int facturablesLongTerme, int basculesEnLongTerme) {

    public int facturablesDe(TypeDeSuivi type) {
        return type == TypeDeSuivi.COURT_TERME ? facturablesCourtTerme : facturablesLongTerme;
    }
}
