package ca.vinaitsolution.telesoin.domain.notification;

import java.util.List;

/**
 * Ce qu'un canal répond d'une livraison (ADR-0095). Le contrat est le même pour tous les canaux : une livraison
 * acceptée, un échec qui vaut d'être repris, ou un échec que reprendre ne changerait pas.
 */
public sealed interface ResultatDeLivraison {

    /** Ce qui se consigne au journal des livraisons. */
    String detail();

    /**
     * Acceptée par le canal : remise à la voie temps réel, ou acceptée par la passerelle.
     *
     * @param recus les reçus que la passerelle laisse à relire, un par appareil accepté (ADR-0109); aucun pour un
     *              canal qui remet lui-même
     */
    record Livree(String detail, List<RecuAttendu> recus) implements ResultatDeLivraison {

        public Livree {
            recus = recus == null ? List.of() : List.copyOf(recus);
        }

        public Livree(String detail) {
            this(detail, List.of());
        }
    }

    /** Passerelle saturée ou indisponible, réseau coupé : à reprendre plus tard. */
    record EchecTemporaire(String detail) implements ResultatDeLivraison {
    }

    /** Aucun appareil, jeton périmé, canal absent de cet environnement : reprendre n'y changerait rien. */
    record EchecDefinitif(String detail) implements ResultatDeLivraison {
    }
}
