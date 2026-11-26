package ca.vinaitsolution.telesoin.domain.signature;

import java.net.URI;
import java.time.Instant;
import java.util.Objects;

/**
 * La session intégrée qu'ouvre le fournisseur pour le signataire (ADR-0126) : l'enveloppe, l'adresse à afficher dans
 * l'iframe (éphémère, à usage unique) et son échéance.
 */
public record SessionDeSignaturePersonnelle(EnveloppeDeSignature enveloppe, URI adresse, Instant expireLe) {

    public SessionDeSignaturePersonnelle {
        Objects.requireNonNull(enveloppe, "enveloppe");
        Objects.requireNonNull(adresse, "adresse");
        Objects.requireNonNull(expireLe, "expireLe");
    }
}
