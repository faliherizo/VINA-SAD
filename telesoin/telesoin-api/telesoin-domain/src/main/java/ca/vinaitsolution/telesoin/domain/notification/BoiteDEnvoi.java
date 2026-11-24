package ca.vinaitsolution.telesoin.domain.notification;

import java.time.Instant;
import java.util.List;

/**
 * La boîte d'envoi transactionnelle (ADR-0095, Liquibase 136) : un dépôt s'écrit dans la transaction du changement
 * qui le fait naître; le relais livre ensuite ce qui est dû, de tous les établissements.
 */
public interface BoiteDEnvoi {

    /**
     * Dépose les envois; un envoi dont l'établissement, la clé d'idempotence et le canal sont déjà déposés est
     * ignoré.
     *
     * @return le nombre d'envois réellement ajoutés
     */
    int deposer(List<EnvoiDeNotification> envois);

    /** Les envois en attente dont la prochaine tentative est échue, les plus anciens d'abord. */
    List<EnvoiDeNotification> dus(Instant maintenant, int limite);

    /** Inscrit l'état de l'envoi après une tentative, et ajoute la tentative au journal des livraisons. */
    void consigner(EnvoiDeNotification.Consignation consignation);
}
