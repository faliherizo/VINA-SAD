package ca.vinaitsolution.telesoin.domain.servicerendu;

import java.time.Instant;
import java.util.Objects;

/**
 * La session intégrée qu'ouvre le fournisseur pour signer sur place (ADR-0209) : l'enveloppe, l'adresse éphémère à
 * afficher dans l'iframe, l'origine de l'interface du fournisseur et l'échéance de la session.
 */
public record SessionDeSignatureSurPlace(String enveloppe, String adresse, String origine, Instant expireLe) {

    public SessionDeSignatureSurPlace {
        Objects.requireNonNull(enveloppe, "enveloppe");
        Objects.requireNonNull(adresse, "adresse");
        Objects.requireNonNull(origine, "origine");
        Objects.requireNonNull(expireLe, "expireLe");
    }
}
