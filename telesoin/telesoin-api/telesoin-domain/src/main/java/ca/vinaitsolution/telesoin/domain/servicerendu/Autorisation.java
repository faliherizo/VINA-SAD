package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;

/**
 * Ce qu'autorise, pour un jour, la demande ou le plan d'où découle une intervention (critère 7.4,
 * ADR-0043), lu par le port {@link AutorisationsDesServices}.
 *
 * @param accordee vrai si la source autorise un service ce jour-là : une demande ni refusée ni annulée, un
 *                 plan dont une version est en vigueur
 * @param service  le service autorisé, quand la source le nomme — une demande le nomme, un plan le tient
 *                 de sa demande s'il en a une
 */
public record Autorisation(boolean accordee, Optional<IdentifiantValeur> service) {

    public Autorisation {
        service = service == null ? Optional.empty() : service;
    }
}
