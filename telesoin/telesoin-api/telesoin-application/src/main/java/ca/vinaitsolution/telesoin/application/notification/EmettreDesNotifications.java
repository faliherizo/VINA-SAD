package ca.vinaitsolution.telesoin.application.notification;

import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PreferencesDeDiffusion;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Déposer dans la boîte d'envoi les notifications d'un changement (critères 6.5 et 6.7, ADR-0095) : une par
 * destinataire et par canal que l'établissement a retenu pour ce sujet. Appelé dans la transaction du changement :
 * le changement et ses notifications s'écrivent ensemble, ou pas du tout; la livraison vient ensuite.
 */
public class EmettreDesNotifications {

    private final BoiteDEnvoi boite;
    private final PreferencesDeDiffusion preferences;
    private final Supplier<UUID> identifiants;

    public EmettreDesNotifications(BoiteDEnvoi boite, PreferencesDeDiffusion preferences,
                                   Supplier<UUID> identifiants) {
        this.boite = boite;
        this.preferences = preferences;
        this.identifiants = identifiants;
    }

    /**
     * @param origine ce qui a fait naître les notifications (une version de plan, un lot d'avis) : la même origine
     *                émise deux fois ne part qu'une fois
     * @return le nombre d'envois déposés
     */
    public int emettre(IdentifiantEtablissement etablissement, SujetDeNotification sujet,
                       Collection<String> destinataires, String origine, Instant maintenant) {
        List<Canal> canaux = java.util.Arrays.stream(Canal.values())
                .filter(canal -> preferences.diffuse(etablissement, sujet, canal)).toList();
        List<EnvoiDeNotification> envois = new ArrayList<>();
        for (String destinataire : new TreeSet<>(destinataires)) {
            String cle = sujet.name() + ":" + origine + ":" + destinataire;
            canaux.forEach(canal -> envois.add(EnvoiDeNotification.deposer(new NotificationPoussee(
                    identifiants.get(), etablissement, destinataire, sujet, canal, cle, maintenant))));
        }
        return envois.isEmpty() ? 0 : boite.deposer(envois);
    }
}
