package ca.vinaitsolution.telesoin.domain.notification;

import java.time.Instant;
import java.util.UUID;

/**
 * Une ligne du journal des livraisons (ADR-0095) : chaque tentative, son issue et ce que le canal en a dit. Le
 * journal s'écrit en ajout seul.
 */
public record TentativeDeLivraison(UUID envoi, int numero, Instant le, Issue issue, String detail) {

    public enum Issue {
        LIVREE, ECHEC_TEMPORAIRE, ECHEC_DEFINITIF
    }

    static Issue issueDe(ResultatDeLivraison resultat) {
        return switch (resultat) {
            case ResultatDeLivraison.Livree livree -> Issue.LIVREE;
            case ResultatDeLivraison.EchecTemporaire temporaire -> Issue.ECHEC_TEMPORAIRE;
            case ResultatDeLivraison.EchecDefinitif definitif -> Issue.ECHEC_DEFINITIF;
        };
    }
}
