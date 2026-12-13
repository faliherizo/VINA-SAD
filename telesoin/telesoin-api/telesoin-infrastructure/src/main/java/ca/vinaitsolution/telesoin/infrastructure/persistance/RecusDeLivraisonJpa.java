package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reçus de livraison à relire (critère 6.5, ADR-0109, Liquibase 148; ADR-0229). La relecture s'ajoute au journal des
 * livraisons à la suite des tentatives de l'envoi — le journal reste en ajout seul —, et le reçu relu est marqué comme
 * tel dans la même transaction.
 *
 * <p>Un seul passage à la fois, sous le verrou des tâches planifiées (ADR-0049); la base tient pourtant d'elle-même si
 * deux passages se croisaient : la ligne de l'envoi, verrouillée d'abord, range les ajouts à son journal l'un après
 * l'autre (le rang max + 1 ne se dispute pas entre les reçus d'un même envoi), et un reçu ne se marque relu qu'une fois
 * — une seconde relecture du même reçu n'ajoute rien au journal.
 */
@Repository
public class RecusDeLivraisonJpa implements RecusDeLivraison {

    private final RecusARelireRepository recus;
    private final EnvoisDeNotificationRepository envois;
    private final LivraisonsDeNotificationRepository livraisons;

    public RecusDeLivraisonJpa(RecusARelireRepository recus, EnvoisDeNotificationRepository envois,
                               LivraisonsDeNotificationRepository livraisons) {
        this.recus = recus;
        this.envois = envois;
        this.livraisons = livraisons;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecuARelire> aRelire(Instant acceptesAuPlusTard, int limite) {
        return recus.aRelire(acceptesAuPlusTard, Limit.of(limite)).stream().map(RecuARelireJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void consigner(ReleveDuRecu releve) {
        envois.verrouiller(releve.recu().envoi());
        if (recus.marquerRelu(releve) == 1) {
            livraisons.saveAndFlush(LivraisonDeNotificationJpa.releve(releve,
                    livraisons.dernierNumero(releve.recu().envoi()) + 1));
        }
    }
}
