package ca.vinaitsolution.telesoin.application.notification;

import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Le relais de la boîte d'envoi (ADR-0095) : il livre chaque envoi dû par son canal, consigne l'issue au journal
 * des livraisons, et reprend les échecs temporaires à délai croissant. Un canal absent de l'environnement — aucune
 * passerelle mobile configurée, par exemple — abandonne l'envoi en le disant, plutôt que de le tenter sans fin.
 */
public class LivrerLesNotifications {

    static final String CANAL_ABSENT = "Canal %s non offert dans cet environnement.";

    private final BoiteDEnvoi boite;
    private final Map<Canal, CanalDeNotification> canaux = new EnumMap<>(Canal.class);
    private final PolitiqueDeReprise reprise;
    private final Clock horloge;

    public LivrerLesNotifications(BoiteDEnvoi boite, List<CanalDeNotification> offerts, PolitiqueDeReprise reprise,
                                  Clock horloge) {
        this.boite = boite;
        offerts.forEach(offert -> canaux.put(offert.canal(), offert));
        this.reprise = reprise;
        this.horloge = horloge;
    }

    /** Livre au plus ce nombre d'envois dus; rend le nombre de ceux qui ont été livrés. */
    public int livrerCeQuiEstDu(int limite) {
        int livrees = 0;
        for (EnvoiDeNotification envoi : boite.dus(horloge.instant(), limite)) {
            ResultatDeLivraison resultat = tenter(envoi);
            boite.consigner(envoi.consigner(resultat, horloge.instant(), reprise));
            livrees += resultat instanceof ResultatDeLivraison.Livree ? 1 : 0;
        }
        return livrees;
    }

    /*
     * Un adaptateur qui lève au lieu de répondre — défaut de programmation, dépendance tombée — ne doit pas bloquer
     * les envois suivants : l'échec est consigné comme temporaire, et repris.
     */
    @SuppressWarnings("java:S1181")
    private ResultatDeLivraison tenter(EnvoiDeNotification envoi) {
        CanalDeNotification canal = canaux.get(envoi.notification().canal());
        if (canal == null) {
            return new ResultatDeLivraison.EchecDefinitif(CANAL_ABSENT.formatted(envoi.notification().canal()));
        }
        try {
            return canal.livrer(envoi.notification());
        } catch (RuntimeException panne) {
            return new ResultatDeLivraison.EchecTemporaire("Canal en panne : " + panne.getClass().getSimpleName());
        }
    }
}
