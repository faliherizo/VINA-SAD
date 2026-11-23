package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Le journal des messages d'interface (critères 19.4, 19.5 et 19.14, ADR-0063), en ajout seul : un message et son
 * contenu chiffré se consignent une fois, ses traitements s'y ajoutent. L'unicité de la provenance (flux, source,
 * identifiant de message) est tenue par la base : deux réceptions simultanées du même message n'en font qu'un.
 */
public interface DepotMessagesDInterface {

    /** Le message de cette provenance, s'il a déjà été reçu. */
    Optional<MessageDInterface> parProvenance(ContexteAutorisation contexte, String flux, String source,
                                              String identifiantDeMessage);

    Optional<MessageDInterface> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Consigne un message nouveau, son contenu chiffré et son premier traitement. Faux si un message de même
     * provenance l'a précédé : le perdant de la course devient un doublon.
     */
    boolean consigner(MessageDInterface message, byte[] contenuChiffre);

    /** Ajoute au message son dernier traitement. */
    void ajouter(MessageDInterface message);

    byte[] contenu(ContexteAutorisation contexte, UUID identifiant);

    /** Ce qu'on cherche au journal : un flux, un statut courant, une période de réception; le plus récent d'abord. */
    record Recherche(Optional<String> flux, Optional<StatutDeMessage> statut, Instant du, Instant au, int limite) {
    }

    List<MessageDInterface> rechercher(ContexteAutorisation contexte, Recherche recherche);

    /** Le bilan de chaque flux de l'établissement reçu dans la période. */
    List<BilanDeFlux> bilan(ContexteAutorisation contexte, Instant du, Instant au);
}
