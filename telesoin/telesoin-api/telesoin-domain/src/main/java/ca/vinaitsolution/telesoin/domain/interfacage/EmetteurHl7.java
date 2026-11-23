package ca.vinaitsolution.telesoin.domain.interfacage;

/** Port d'émission d'un message HL7 v2 vers un système du réseau, qui rend son accusé (critère 19.10, ADR-0066). */
public interface EmetteurHl7 {

    /** @throws IllegalStateException si le destinataire est injoignable ou ne répond pas */
    String envoyer(String message);
}
