package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.UUID;

/**
 * Port d'un traitement de messages HL7 v2 entrants (ADR-0063) : le moteur d'interface consigne, déjoue les doublons et
 * accuse; un traitement dit ce qu'il prend en charge et ce que le message a produit. S'étendre à un nouveau type de
 * message, c'est ajouter un traitement, jamais modifier le moteur.
 */
public interface TraitementDeMessage {

    /** Le code du traitement, que nomme le flux qui lui confie ses messages (ADR-0065). */
    default String code() {
        return FluxHl7.SITUATIONS;
    }

    /** Prend-il en charge ce type et cet événement (MSH-9) ? */
    boolean prendEnCharge(EnTeteHl7 entete);

    /**
     * Traite le message et dit, en clair, ce qu'il a produit. Un contenu en défaut lève un {@link RefusHl7} : le
     * message reste au journal, en erreur, et se reprend.
     */
    String traiter(ContexteAutorisation contexte, Recu recu);

    /** Le message reçu, avec son identifiant au journal et le flux qui l'a apporté. */
    record Recu(UUID identifiant, FluxHl7 flux, MessageHl7 message, Instant recuLe) {
    }
}
