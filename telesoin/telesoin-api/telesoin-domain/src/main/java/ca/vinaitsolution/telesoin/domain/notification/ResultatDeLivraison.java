package ca.vinaitsolution.telesoin.domain.notification;

/**
 * Ce qu'un canal répond d'une livraison (ADR-0095). Le contrat est le même pour tous les canaux : une livraison
 * acceptée, un échec qui vaut d'être repris, ou un échec que reprendre ne changerait pas.
 */
public sealed interface ResultatDeLivraison {

    /** Ce qui se consigne au journal des livraisons. */
    String detail();

    /** Acceptée par le canal : remise à la voie temps réel, ou acceptée par la passerelle. */
    record Livree(String detail) implements ResultatDeLivraison {
    }

    /** Passerelle saturée ou indisponible, réseau coupé : à reprendre plus tard. */
    record EchecTemporaire(String detail) implements ResultatDeLivraison {
    }

    /** Aucun appareil, jeton périmé, canal absent de cet environnement : reprendre n'y changerait rien. */
    record EchecDefinitif(String detail) implements ResultatDeLivraison {
    }
}
