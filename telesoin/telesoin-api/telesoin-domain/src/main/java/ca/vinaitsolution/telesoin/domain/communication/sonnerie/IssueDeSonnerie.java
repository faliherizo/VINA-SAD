package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

/**
 * Ce que répond une voie de sonnerie (US-634, ADR-0251) — jamais une exception pour un refus attendu. Les essais de
 * contrat l'éprouvent contre chaque passerelle.
 */
public sealed interface IssueDeSonnerie {

    /** La voie a accepté la poussée. */
    record Remise() implements IssueDeSonnerie {
    }

    /** L'appareil n'existe plus pour la voie : son jeton se retire. */
    record JetonPerime(String motif) implements IssueDeSonnerie {
    }

    /** Refus ou panne; {@code temporaire} si la voie était saturée ou injoignable. */
    record Echec(String motif, boolean temporaire) implements IssueDeSonnerie {
    }
}
