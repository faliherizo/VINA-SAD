package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une notification adressée à une personne, par un canal (critères 6.5 et 6.7, ADR-0095). Son texte est celui du
 * sujet : elle ne porte que le sujet, le destinataire et l'établissement.
 *
 * @param cleDIdempotence ce qui la rend unique pour son canal : la même origine déposée deux fois ne part qu'une fois
 */
public record NotificationPoussee(UUID identifiant, IdentifiantEtablissement etablissement, String destinataire,
                                  SujetDeNotification sujet, Canal canal, String cleDIdempotence, Instant creeeLe) {

    static final int CLE_MAXIMALE = 200;

    public NotificationPoussee {
        if (identifiant == null || etablissement == null || sujet == null || canal == null || creeeLe == null) {
            throw new RegleMetierViolee("refus.domaine.notification.notification-nomme-etablissement-sujet-canal-date",
                    "Une notification nomme son établissement, son sujet, son canal et sa date.");
        }
        if (destinataire == null || destinataire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.notification.notification-nomme-destinataire",
                    "Une notification nomme son destinataire.");
        }
        if (cleDIdempotence == null || cleDIdempotence.isBlank() || cleDIdempotence.length() > CLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.notification.notification-porte-cle-idempotence-caracteres-plus",
                    "Une notification porte une clé d'idempotence de {{cleMaximale}} caractères au plus.",
                    ParametreDeRefus.texte("cleMaximale", String.valueOf(CLE_MAXIMALE)));
        }
    }

    public String titre() {
        return sujet.titre();
    }

    public String corps() {
        return sujet.corps();
    }

    public String lien() {
        return sujet.lien();
    }
}
