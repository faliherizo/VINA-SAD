package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Boîte d'envoi des notifications et journal des livraisons (ADR-0095, Liquibase 136; ADR-0229); les reçus qu'une
 * passerelle laisse à relire s'inscrivent avec la consignation de l'envoi accepté (ADR-0109, Liquibase 148). Le dépôt
 * est idempotent par la contrainte d'unicité (établissement, clé, canal), même entre dépôts simultanés. Un seul relais
 * passe à la fois, sous le verrou des tâches planifiées (ADR-0049); deux consignations de la même tentative, si elles
 * se croisaient malgré lui, ne laisseraient qu'une ligne au journal : la seconde attend la première sur la ligne de
 * l'envoi, puis heurte la clé du journal et s'annule entière.
 */
@Repository
public class BoiteDEnvoiJpa implements BoiteDEnvoi, NotificationsRecues {

    private final EnvoisDeNotificationRepository envois;
    private final LivraisonsDeNotificationRepository livraisons;
    private final RecusARelireRepository recus;

    public BoiteDEnvoiJpa(EnvoisDeNotificationRepository envois, LivraisonsDeNotificationRepository livraisons,
                          RecusARelireRepository recus) {
        this.envois = envois;
        this.livraisons = livraisons;
        this.recus = recus;
    }

    @Override
    @Transactional
    public int deposer(List<EnvoiDeNotification> envoisDeposes) {
        return envoisDeposes.stream().mapToInt(envois::deposer).sum();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnvoiDeNotification> dus(Instant maintenant, int limite) {
        return envois.dus(maintenant, Limit.of(limite)).stream().map(EnvoiDeNotificationJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void consigner(EnvoiDeNotification.Consignation consignation) {
        EnvoiDeNotification envoi = consignation.envoi();
        envois.consigner(envoi);
        livraisons.saveAndFlush(LivraisonDeNotificationJpa.tentative(consignation.tentative(),
                envoi.notification().etablissement().code()));
        consignation.recus().forEach(recus::inscrire);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationPoussee> livrees(ContexteAutorisation contexte, String destinataire, Canal canal,
                                             Instant depuis) {
        return envois.livrees(contexte.etablissement().code(), destinataire, canal.name(), depuis).stream()
                .map(EnvoiDeNotificationJpa::versDomaine).map(EnvoiDeNotification::notification).toList();
    }
}
