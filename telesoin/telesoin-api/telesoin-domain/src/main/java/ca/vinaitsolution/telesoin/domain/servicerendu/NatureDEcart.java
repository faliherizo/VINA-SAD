package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Les écarts que signale le rapprochement entre le service autorisé, planifié et rendu (critère 7.4,
 * ADR-0043). Énumération technique : chacune est un calcul du domaine, non une liste de l'établissement.
 *
 * <p>Le service facturé l'est par les lignes des factures de prestataires (critère 9.1, ADR-0067), lues par le port
 * {@link ServicesFactures} : une ligne qui ne concorde pas fait écart sur l'occurrence qu'elle facture (ADR-0071).
 */
public enum NatureDEcart {

    /** Une intervention auprès d'un usager ne découle d'aucune demande ni d'aucun plan qui l'autorise ce jour-là. */
    SANS_AUTORISATION,
    /** Le service planifié, ou rendu, n'est pas celui qu'autorise la demande. */
    HORS_AUTORISATION,
    /** L'occurrence est passée, et personne n'a confirmé ce qu'il en est advenu. */
    NON_CONFIRME,
    /** Le service n'a pas été entièrement réalisé : en partie, pas du tout, refusé, annulé, reporté ou remplacé. */
    NON_ENTIEREMENT_REALISE,
    /** Le service rendu n'est pas celui qui était planifié. */
    SERVICE_DIFFERENT_DU_PLANIFIE,
    /** La durée rendue s'écarte de la durée planifiée de plus que la tolérance de l'établissement. */
    DUREE_DIFFERENTE_DU_PLANIFIE,
    /** Une ligne de facture de prestataire qui facture ce service ne concorde pas avec l'autorisé et le réalisé. */
    FACTURE_EN_ECART
}
