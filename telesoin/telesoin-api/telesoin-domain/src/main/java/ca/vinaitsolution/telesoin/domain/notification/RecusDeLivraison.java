package ca.vinaitsolution.telesoin.domain.notification;

import java.time.Instant;
import java.util.List;

/**
 * Les reçus de livraison à relire, de tous les établissements (critère 6.5, ADR-0109, Liquibase 148) : déposés avec
 * la consignation de l'envoi accepté, relus par le traitement planifié, puis consignés au journal des livraisons.
 */
public interface RecusDeLivraison {

    /** Les reçus pas encore relus dont l'acceptation date au plus tard de cet instant, les plus anciens d'abord. */
    List<RecuARelire> aRelire(Instant acceptesAuPlusTard, int limite);

    /** Ajoute la relecture au journal des livraisons, et retire le reçu de ceux à relire. */
    void consigner(ReleveDuRecu releve);
}
