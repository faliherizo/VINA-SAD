package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Devis 16.13 (US-474) : chaque notification que l'ordonnanceur remet — avis de l'application ou de la passerelle
 * mobile, rappel par courriel ou SMS — est une transmission, versée au journal d'utilisation de l'établissement
 * (`TRANSMETTRE_UNE_NOTIFICATION`, auteur « ordonnanceur »), en plus du journal des livraisons. Ni le texte ni
 * l'adresse n'y figurent : le canal, et l'usager quand la notification le concerne.
 *
 * <p>Deux enveloppes, posées à la construction des cas d'utilisation : autour de la boîte d'envoi (un envoi consigné
 * comme livré) et autour de la passerelle des rappels (un rappel remis). Le journal indisponible n'empêche pas la
 * remise : elle a eu lieu, et le journal des livraisons la garde.
 */
public final class TraceDesNotifications {

    static final String ORDONNANCEUR = "ordonnanceur";

    private final DepotJournal journal;
    private final Clock horloge;

    public TraceDesNotifications(DepotJournal journal, Clock horloge) {
        this.journal = journal;
        this.horloge = horloge;
    }

    /** La boîte d'envoi, dont chaque livraison consignée est versée au journal d'utilisation. */
    public BoiteDEnvoi autourDe(BoiteDEnvoi boite) {
        return new BoiteDEnvoi() {
            @Override
            public int deposer(List<EnvoiDeNotification> envois) {
                return boite.deposer(envois);
            }

            @Override
            public List<EnvoiDeNotification> dus(Instant maintenant, int limite) {
                return boite.dus(maintenant, limite);
            }

            @Override
            public void consigner(EnvoiDeNotification.Consignation consignation) {
                boite.consigner(consignation);
                EnvoiDeNotification envoi = consignation.envoi();
                if (envoi.etat() == EnvoiDeNotification.Etat.LIVREE) {
                    tracer(envoi.notification().etablissement(), null, envoi.notification().canal().name());
                }
            }
        };
    }

    /** La passerelle des rappels, dont chaque rappel remis est versé au journal d'utilisation. */
    public PasserelleDEnvoi autourDe(PasserelleDEnvoi passerelle) {
        return new PasserelleDEnvoi() {
            @Override
            public ca.vinaitsolution.telesoin.domain.communication.CanalCommunication canal() {
                return passerelle.canal();
            }

            @Override
            public ResultatEnvoi envoyer(EnvoiNotification envoi) {
                ResultatEnvoi resultat = passerelle.envoyer(envoi);
                if (resultat.remis()) {
                    tracer(envoi.etablissement(), envoi.usager(), envoi.canal().name());
                }
                return resultat;
            }

            @Override
            public boolean estDisponible() {
                return passerelle.estDisponible();
            }
        };
    }

    @SuppressWarnings("java:S1181")
    private void tracer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, String canal) {
        try {
            journal.consigner(new EntreeJournal(java.util.UUID.randomUUID(), etablissement, ORDONNANCEUR, Set.of(),
                    ActeJournalise.TRANSMETTRE_UNE_NOTIFICATION, usager, horloge.instant(), 0, true, null,
                    "Canal " + canal));
        } catch (RuntimeException indisponible) {
            // La remise a eu lieu et le journal des livraisons la garde; une panne du journal ne la défait pas.
        }
    }
}
